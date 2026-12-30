package com.zaplink.server

import com.zaplink.transfer.FileSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO as ClientCIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

/**
 * M2 file API tests over the real embedded Ktor CIO server:
 * listing, missing files, permission errors, full and ranged
 * downloads, invalid ranges, and large-file streaming.
 */
class FileApiTest {

    private var server: EmbeddedServer? = null
    private val repository = FakeFileRepository()

    @After
    fun tearDown() {
        server?.stop()
        server = null
        repository.deleteAll()
    }

    // --- Listing -------------------------------------------------------

    @Test
    fun `listing returns registered files sorted by name`() = runBlocking {
        repository.add("zebra.txt", "z".toByteArray(), mime = "text/plain")
        repository.add("apple.mp4", "a".toByteArray(), mime = "video/mp4", source = FileSource.MEDIA)
        repository.add("Mango.apk", "m".toByteArray(), mime = "application/vnd.android.package-archive")

        val port = startServer()
        val json = fetchJson(port, "/api/v1/files")

        val files = json["files"]!!.jsonArray
        assertEquals(3, files.size)
        val names = files.map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(listOf("apple.mp4", "Mango.apk", "zebra.txt"), names)

        val first = files[0].jsonObject
        assertEquals("video/mp4", first["mimeType"]!!.jsonPrimitive.content)
        assertEquals(1L, first["sizeBytes"]!!.jsonPrimitive.content.toLong())
        assertEquals("MEDIA", first["source"]!!.jsonPrimitive.content)
    }

    @Test
    fun `listing an empty repository returns an empty list`() = runBlocking {
        val port = startServer()
        val json = fetchJson(port, "/api/v1/files")
        assertEquals(0, json["files"]!!.jsonArray.size)
    }

    // --- Missing files --------------------------------------------------

    @Test
    fun `unknown id returns 404`() = runBlocking {
        repository.add("real.txt", "data".toByteArray())
        val port = startServer()

        assertEquals(404, statusCode(port, "/api/v1/files/does-not-exist"))
        // Media-scheme ids the fake repository does not know must also 404.
        assertEquals(404, statusCode(port, "/api/v1/files/img:5"))
        // Client-supplied ids are never treated as paths.
        assertEquals(404, statusCode(port, "/api/v1/files/.."))
    }

    @Test
    fun `missing file with range header still returns 404`() = runBlocking {
        val port = startServer()
        val response = request(port, "/api/v1/files/nope") {
            header("Range", "bytes=0-10")
        }
        assertEquals(404, response.status.value)
    }

    @Test
    fun `revoked permission returns 403`() = runBlocking {
        repository.add("locked.bin", "secret".toByteArray(), denyPermission = true)
        val port = startServer()
        val id = repository.listFiles().first { it.name == "locked.bin" }.id

        assertEquals(403, statusCode(port, "/api/v1/files/$id"))
    }

    // --- Full download --------------------------------------------------

    @Test
    fun `full download returns 200 with exact bytes and headers`() = runBlocking {
        val content = "hello zaplink".toByteArray()
        repository.add("photo.jpg", content, mime = "image/jpeg")
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id")
        assertEquals(200, response.status.value)
        assertArrayEquals(content, response.readRawBytes())
        assertEquals("${content.size}", response.headers[HttpHeaders.ContentLength])
        assertEquals("bytes", response.headers[HttpHeaders.AcceptRanges])
        assertEquals("image/jpeg", response.headers[HttpHeaders.ContentType])
        val disposition = response.headers[HttpHeaders.ContentDisposition]!!
        assertTrue(disposition, disposition.startsWith("attachment;"))
        assertTrue(disposition, disposition.contains("filename=\"photo.jpg\""))
        assertTrue(disposition, disposition.contains("filename*=UTF-8''photo.jpg"))
        assertNull(response.headers[HttpHeaders.ContentRange])
    }

    // --- Range downloads -------------------------------------------------

    @Test
    fun `explicit range returns 206 with the requested slice`() = runBlocking {
        val content = "0123456789".toByteArray()
        repository.add("range.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=2-5")
        }
        assertEquals(206, response.status.value)
        assertArrayEquals("2345".toByteArray(), response.readRawBytes())
        assertEquals("bytes 2-5/10", response.headers[HttpHeaders.ContentRange])
        assertEquals("4", response.headers[HttpHeaders.ContentLength])
    }

    @Test
    fun `open ended range serves the remainder`() = runBlocking {
        val content = "abcdefghij".toByteArray()
        repository.add("tail.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=7-")
        }
        assertEquals(206, response.status.value)
        assertArrayEquals("hij".toByteArray(), response.readRawBytes())
        assertEquals("bytes 7-9/10", response.headers[HttpHeaders.ContentRange])
    }

    @Test
    fun `suffix range serves the last bytes`() = runBlocking {
        val content = "abcdefghij".toByteArray()
        repository.add("suffix.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=-3")
        }
        assertEquals(206, response.status.value)
        assertArrayEquals("hij".toByteArray(), response.readRawBytes())
        assertEquals("bytes 7-9/10", response.headers[HttpHeaders.ContentRange])
    }

    @Test
    fun `end beyond file size is clamped`() = runBlocking {
        val content = "abcd".toByteArray()
        repository.add("clamp.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=1-9999")
        }
        assertEquals(206, response.status.value)
        assertArrayEquals("bcd".toByteArray(), response.readRawBytes())
        assertEquals("bytes 1-3/4", response.headers[HttpHeaders.ContentRange])
    }

    @Test
    fun `unsatisfiable range returns 416 with total size`() = runBlocking {
        val content = "abcd".toByteArray()
        repository.add("small.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        val response = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=100-200")
        }
        assertEquals(416, response.status.value)
        assertEquals("bytes */4", response.headers[HttpHeaders.ContentRange])
    }

    @Test
    fun `malformed and multi ranges are ignored and served in full`() = runBlocking {
        val content = "abcdefgh".toByteArray()
        repository.add("tolerant.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        for (header in listOf("bytes=abc", "bytes=0-1,4-5", "words=0-1", "bytes=")) {
            val response = request(port, "/api/v1/files/$id") {
                header("Range", header)
            }
            assertEquals("range '$header' should fall back to 200", 200, response.status.value)
            assertArrayEquals(content, response.readRawBytes())
        }
    }

    // --- Large file streaming -------------------------------------------------

    @Test
    fun `large file streams byte-exact for full and ranged downloads`() = runBlocking {
        // 8 MiB of deterministic pseudo-random bytes.
        val size = 8 * 1024 * 1024
        val content = ByteArray(size) { i -> ((i * 31 + (i ushr 8)) and 0xFF).toByte() }
        repository.add("large.bin", content)
        val port = startServer()
        val id = repository.listFiles().single().id

        // Full download: exact bytes and correct Content-Length.
        val full = request(port, "/api/v1/files/$id")
        assertEquals(200, full.status.value)
        assertEquals("$size", full.headers[HttpHeaders.ContentLength])
        assertArrayEquals(content, full.readRawBytes())

        // Mid-file range spanning many 64 KiB buffer boundaries.
        val start = 1024 * 1024
        val end = 3 * 1024 * 1024 - 1
        val ranged = request(port, "/api/v1/files/$id") {
            header("Range", "bytes=$start-$end")
        }
        assertEquals(206, ranged.status.value)
        val expected = content.copyOfRange(start, end + 1)
        assertArrayEquals(expected, ranged.readRawBytes())
    }

    // --- Browser home page -------------------------------------------------

    @Test
    fun `home page lists files with download links and escapes names`() = runBlocking {
        repository.add("safe name.txt", "x".toByteArray(), mime = "text/plain")
        repository.add("<script>alert(1)</script>.txt", "x".toByteArray())
        val port = startServer()
        val id = repository.listFiles().first { it.name == "safe name.txt" }.id

        val html = fetchText(port, "/")
        assertTrue(html, html.contains("Files (2)"))
        assertTrue(html, html.contains("/api/v1/files/$id"))
        assertTrue(html, html.contains("safe name.txt"))
        // Hostile names must be escaped, never emitted raw.
        assertTrue(html, !html.contains("<script>alert(1)</script>"))
        assertTrue(html, html.contains("&lt;script&gt;"))
    }

    @Test
    fun `home page shows empty state without files`() = runBlocking {
        val port = startServer()
        val html = fetchText(port, "/")
        assertTrue(html, html.contains("No files available yet"))
    }

    // --- Content-Disposition safety ------------------------------------------

    @Test
    fun `content disposition strips injection characters`() {
        val header = contentDispositionHeader("evil\r\nX-Injected: yes\"\u0000.txt")
        assertTrue(header, !header.contains("\r"))
        assertTrue(header, !header.contains("\n"))
        assertTrue(header, !header.contains("\".txt"))
        // The UTF-8 fallback still carries the real name, percent-encoded.
        assertTrue(header, header.contains("filename*=UTF-8''"))
    }

    @Test
    fun `content disposition encodes non-ascii names`() {
        val header = contentDispositionHeader("日本語 ファイル.bin")
        assertTrue(header, header.contains("filename*=UTF-8''%E6%97%A5%E6%9C%AC%E8%AA%9E"))
    }

    // --- Helpers ----------------------------------------------------------------

    private fun startServer(): Int {
        val port = ServerSocket(0).use { it.localPort }
        val candidate = EmbeddedServer(
            config = ServerConfig(port = port),
            localAddressResolver = { "127.0.0.1" },
            fileRepository = repository,
        )
        assertTrue("start should succeed", candidate.start().isSuccess)
        server = candidate
        return port
    }

    private fun <T> withClient(block: suspend (HttpClient) -> T): T =
        HttpClient(ClientCIO).use { client -> runBlocking { block(client) } }

    private fun fetchJson(port: Int, path: String) = withClient { client ->
        Json.parseToJsonElement(
            client.get("http://127.0.0.1:$port$path").bodyAsText(),
        ).jsonObject
    }

    private fun fetchText(port: Int, path: String) = withClient { client ->
        client.get("http://127.0.0.1:$port$path").bodyAsText()
    }

    private fun statusCode(port: Int, path: String) = withClient { client ->
        client.get("http://127.0.0.1:$port$path").status.value
    }

    private suspend fun request(port: Int, path: String, block: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {}): HttpResponse =
        HttpClient(ClientCIO).use { client ->
            client.get("http://127.0.0.1:$port$path", block)
        }
}