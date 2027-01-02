package com.zaplink.server

import com.zaplink.transfer.FileCatalog
import com.zaplink.transfer.FileIds
import com.zaplink.transfer.FileOpenResult
import com.zaplink.transfer.SharedFile
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** In-memory catalog backed by byte arrays, standing in for MediaStore/SAF. */
private class FakeFileCatalog(
    private val files: Map<String, Pair<SharedFile, ByteArray>>,
) : FileCatalog {
    override suspend fun list(): List<SharedFile> = files.values.map { it.first }
    override suspend fun open(id: String): FileOpenResult {
        val entry = files[id] ?: return FileOpenResult.NotFound
        return FileOpenResult.Success(entry.first, ByteArrayInputStream(entry.second))
    }
}

class FileRoutesTest {

    private data class HttpResult(
        val statusCode: Int,
        val headers: Map<String, String>,
        val body: ByteArray,
    )

    private fun httpGet(port: Int, path: String, range: String? = null): HttpResult {
        val connection = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5_000
        connection.readTimeout = 10_000
        if (range != null) connection.setRequestProperty("Range", range)
        try {
            val stream: InputStream = if (connection.responseCode in 200..399) {
                connection.inputStream
            } else {
                connection.errorStream ?: error("no body for ${connection.responseCode}")
            }
            val body = stream.readBytes()
            val headers = buildMap {
                for ((key, values) in connection.headerFields) {
                    if (key != null) put(key, values.last())
                }
            }
            return HttpResult(connection.responseCode, headers, body)
        } finally {
            connection.disconnect()
        }
    }

    private val photoBytes = "jpeg-data-".repeat(100).toByteArray() // 1_000 bytes
    private val videoBytes = ByteArray(5_000) { (it % 256).toByte() }

    private fun catalog(): FileCatalog = FakeFileCatalog(
        mapOf(
            FileIds.mediaId("images", 1) to (SharedFile(
                id = FileIds.mediaId("images", 1),
                name = "photo.jpg",
                size = photoBytes.size.toLong(),
                mimeType = "image/jpeg",
            ) to photoBytes),
            FileIds.mediaId("videos", 7) to (SharedFile(
                id = FileIds.mediaId("videos", 7),
                name = "clip.mp4",
                size = videoBytes.size.toLong(),
                mimeType = "video/mp4",
            ) to videoBytes),
        ),
    )

    private fun largeBytes(size: Int): ByteArray = ByteArray(size) { ((it * 17 + 3) % 251).toByte() }

    @Test
    fun fileListingReturnsMetadataWithoutPaths() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            val result = httpGet(port, "/api/v1/files")

            assertEquals(200, result.statusCode)
            assertTrue(result.headers["Content-Type"].orEmpty().contains("application/json"))
            val json = Json.parseToJsonElement(result.body.decodeToString()).jsonObject
            assertEquals(2, json["count"]!!.jsonPrimitive.content.toInt())
            val files = json["files"]!!.jsonArray
            assertEquals(2, files.size)
            // The route sorts by name, so look the entry up by name.
            val byName = files.associateBy {
                it.jsonObject["name"]!!.jsonPrimitive.content
            }.mapValues { (_, element) -> element.jsonObject }
            val photo = byName.getValue("photo.jpg")
            assertEquals("media:images:1", photo["id"]!!.jsonPrimitive.content)
            assertEquals(1_000, photo["size"]!!.jsonPrimitive.content.toInt())
            assertEquals("image/jpeg", photo["mimeType"]!!.jsonPrimitive.content)
            assertTrue(byName.containsKey("clip.mp4"))
            // No filesystem paths are exposed in the payload.
            assertFalse(result.body.decodeToString().contains("/storage"))
            assertFalse(result.body.decodeToString().contains("content://"))
        } finally {
            server.stop()
        }
    }

    @Test
    fun emptyCatalogListsNoFiles() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0))
        try {
            assertTrue(server.start())
            val result = httpGet(requireNotNull(server.boundPort.value), "/api/v1/files")
            assertEquals(200, result.statusCode)
            assertEquals(0, Json.parseToJsonElement(result.body.decodeToString())
                .jsonObject["count"]!!.jsonPrimitive.content.toInt())
        } finally {
            server.stop()
        }
    }

    @Test
    fun missingFileReturns404JsonWithoutLeakingPath() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            for (path in listOf(
                "/api/v1/files/media:images:999",
                "/api/v1/files/saf:deadbeef",
                "/api/v1/files/unknown",
            )) {
                val result = httpGet(port, path)
                assertEquals("expected 404 for $path", 404, result.statusCode)
                assertTrue(
                    result.body.decodeToString(),
                    result.body.decodeToString().contains("\"not_found\""),
                )
                assertTrue(result.body.decodeToString().none { it == '/' })
            }
            // Encoded path traversal never resolves to a file.
            val traversal = httpGet(port, "/api/v1/files/..%2F..%2Fetc%2Fpasswd")
            assertEquals(404, traversal.statusCode)
        } finally {
            server.stop()
        }
    }

    @Test
    fun normalDownloadStreamsFullFileWithHeaders() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val result = httpGet(
                requireNotNull(server.boundPort.value),
                "/api/v1/files/${FileIds.mediaId("images", 1)}",
            )
            assertEquals(200, result.statusCode)
            assertArrayEquals(photoBytes, result.body)
            assertEquals("1000", result.headers["Content-Length"])
            assertTrue(result.headers["Content-Type"].orEmpty().startsWith("image/jpeg"))
            assertEquals("bytes", result.headers["Accept-Ranges"])
            val disposition = result.headers["Content-Disposition"].orEmpty()
            assertTrue(disposition.contains("""filename="photo.jpg""""))
            assertTrue(result.headers["Content-Range"] == null)
        } finally {
            server.stop()
        }
    }

    @Test
    fun partialRangeDownloadReturns206Slice() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val result = httpGet(
                requireNotNull(server.boundPort.value),
                "/api/v1/files/${FileIds.mediaId("videos", 7)}",
                range = "bytes=100-199",
            )
            assertEquals(206, result.statusCode)
            assertArrayEquals(videoBytes.copyOfRange(100, 200), result.body)
            assertEquals("100", result.headers["Content-Length"])
            assertEquals("bytes 100-199/5000", result.headers["Content-Range"])
        } finally {
            server.stop()
        }
    }

    @Test
    fun openEndedAndSuffixRangesReturn206() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            val id = FileIds.mediaId("videos", 7)

            val openEnded = httpGet(port, "/api/v1/files/$id", range = "bytes=4990-")
            assertEquals(206, openEnded.statusCode)
            assertArrayEquals(videoBytes.copyOfRange(4990, 5000), openEnded.body)
            assertEquals("bytes 4990-4999/5000", openEnded.headers["Content-Range"])

            val suffix = httpGet(port, "/api/v1/files/$id", range = "bytes=-10")
            assertEquals(206, suffix.statusCode)
            assertArrayEquals(videoBytes.copyOfRange(4990, 5000), suffix.body)
            assertEquals("bytes 4990-4999/5000", suffix.headers["Content-Range"])
        } finally {
            server.stop()
        }
    }

    @Test
    fun invalidRangeReturns416WithUnsatisfiableContentRange() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            val id = FileIds.mediaId("images", 1)
            for (range in listOf("bytes=1000-", "bytes=20-10", "bytes=abc-def", "bytes=0-10,20-30", "items=0-10")) {
                val result = httpGet(port, "/api/v1/files/$id", range = range)
                assertEquals("expected 416 for Range: $range", 416, result.statusCode)
                assertEquals("bytes */1000", result.headers["Content-Range"])
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun largeFileDownloadIsByteExact() = runBlocking {
        val size = 2 * 1024 * 1024 + 123 // > 2 MiB, spans many 64 KiB chunks
        val data = largeBytes(size)
        val id = FileIds.mediaId("downloads", 99)
        val bigCatalog = FakeFileCatalog(
            mapOf(
                id to (SharedFile(id = id, name = "large.bin", size = size.toLong(),
                    mimeType = "application/octet-stream") to data),
            ),
        )
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = bigCatalog)
        try {
            assertTrue(server.start())
            val result = httpGet(requireNotNull(server.boundPort.value), "/api/v1/files/$id")
            assertEquals(200, result.statusCode)
            assertEquals(size.toString(), result.headers["Content-Length"])
            assertArrayEquals(data, result.body)
            val expectedDigest = MessageDigest.getInstance("SHA-256").digest(data)
            val actualDigest = MessageDigest.getInstance("SHA-256").digest(result.body)
            assertArrayEquals(expectedDigest, actualDigest)
        } finally {
            server.stop()
        }
    }

    @Test
    fun landingPageListsFilesWithDownloadLinks() = runBlocking {
        val server = EmbeddedServer(ServerConfig(port = 0), fileCatalog = catalog())
        try {
            assertTrue(server.start())
            val result = httpGet(requireNotNull(server.boundPort.value), "/")
            assertEquals(200, result.statusCode)
            val html = result.body.decodeToString()
            assertTrue(html.contains("photo.jpg"))
            assertTrue(html.contains("clip.mp4"))
            assertTrue(html.contains("/api/v1/files/media%3Aimages%3A1"))
            assertTrue(html.contains("download"))
        } finally {
            server.stop()
        }
    }
}
