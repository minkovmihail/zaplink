package com.zaplink.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO as ClientCIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.ServerSocket

/**
 * Integration-style tests that exercise the real embedded Ktor CIO
 * server over HTTP on localhost. Ports are chosen dynamically to
 * avoid clashes with other tests or a running dev server.
 */
class EmbeddedServerTest {

    private var server: EmbeddedServer? = null

    @After
    fun tearDown() {
        server?.stop()
        server = null
    }

    @Test
    fun `info endpoint returns valid json`() = runBlocking {
        val port = freePort()
        server = startServer(port)

        val json = Json.parseToJsonElement(fetch("http://127.0.0.1:$port/api/v1/info")).jsonObject
        assertEquals("ZapLink", json["app"]!!.jsonPrimitive.content)
        assertEquals("running", json["status"]!!.jsonPrimitive.content)
        assertEquals(port.toString(), json["port"]!!.jsonPrimitive.content)
        assertTrue("version should be non-blank", json["version"]!!.jsonPrimitive.content.isNotBlank())
    }

    @Test
    fun `home page returns html`() = runBlocking {
        val port = freePort()
        server = startServer(port)

        val html = fetch("http://127.0.0.1:$port/")
        assertTrue(html.contains("ZapLink"))
        assertTrue(html.contains("Server status: running"))
        assertTrue(html.contains("reachable"))
    }

    @Test
    fun `unknown route returns not found`() = runBlocking {
        val port = freePort()
        server = startServer(port)

        val statusCode = withClient { client -> client.get("http://127.0.0.1:$port/nope").status.value }
        assertEquals(404, statusCode)
    }

    @Test
    fun `server starts and stops`() {
        val port = freePort()
        server = EmbeddedServer(
            config = ServerConfig(port = port),
            localAddressResolver = { "10.0.0.5" },
            fileRepository = FakeFileRepository(),
        )

        assertTrue("start should succeed", server!!.start().isSuccess)
        assertEquals(ServerStatus.State.RUNNING, server!!.status.value.state)
        assertEquals("10.0.0.5", server!!.status.value.localAddress)
        assertEquals("http://10.0.0.5:$port", server!!.status.value.shareUrl)

        server!!.stop()
        assertEquals(ServerStatus.State.STOPPED, server!!.status.value.state)

        // Port is released and can be reused.
        ServerSocket(port).use { /* rebind succeeded */ }
    }

    @Test
    fun `duplicate start is rejected`() {
        val port = freePort()
        server = EmbeddedServer(
            config = ServerConfig(port = port),
            localAddressResolver = { null },
            fileRepository = FakeFileRepository(),
        )

        assertTrue(server!!.start().isSuccess)

        val second = server!!.start()
        assertTrue("second start must fail", second.isFailure)
        assertTrue(
            "failure should be ServerAlreadyRunningException",
            second.exceptionOrNull() is ServerAlreadyRunningException,
        )
        assertEquals(ServerStatus.State.RUNNING, server!!.status.value.state)
    }

    @Test
    fun `port conflict is handled gracefully`() {
        val port = freePort()
        // Occupy the port so the embedded server cannot bind it.
        ServerSocket(port).use { blocked ->
            val candidate = EmbeddedServer(
                config = ServerConfig(port = blocked.localPort),
                localAddressResolver = { null },
                fileRepository = FakeFileRepository(),
            )

            val result = candidate.start()
            assertTrue("start should fail on occupied port", result.isFailure)
            assertTrue(
                "failure should be PortInUseException",
                result.exceptionOrNull() is PortInUseException,
            )
            assertEquals(ServerStatus.State.STOPPED, candidate.status.value.state)
            assertNotNull(candidate.status.value.errorMessage)
        }
    }

    @Test
    fun `probe failure keeps the underlying cause diagnosable`() {
        // Bind to a loopback alias the localhost probe never targets,
        // so the probe is guaranteed to be refused. The failure must
        // carry the probe's cause instead of swallowing it.
        val port = freePort()
        val candidate = EmbeddedServer(
            config = ServerConfig(host = "127.0.0.2", port = port),
            localAddressResolver = { null },
            fileRepository = FakeFileRepository(),
        )

        val result = candidate.start()
        assertTrue("start should fail when the probe cannot connect", result.isFailure)
        assertTrue(
            "failure should carry the probe cause",
            result.exceptionOrNull()?.cause is ConnectException,
        )
        assertEquals(ServerStatus.State.STOPPED, candidate.status.value.state)
        val errorMessage = candidate.status.value.errorMessage
        assertNotNull("error message should be set", errorMessage)
        assertTrue(
            "error message should surface the cause",
            errorMessage!!.contains("ConnectException"),
        )
    }

    @Test
    fun `stop without start is a no-op`() {
        val candidate = EmbeddedServer(
            config = ServerConfig(port = freePort()),
            fileRepository = FakeFileRepository(),
        )
        candidate.stop()
        assertEquals(ServerStatus.State.STOPPED, candidate.status.value.state)
    }

    @Test
    fun `local address resolver result surfaces in info`() {
        val port = freePort()
        server = EmbeddedServer(
            config = ServerConfig(port = port),
            localAddressResolver = { "192.168.4.9" },
            fileRepository = FakeFileRepository(),
        )
        server!!.start()
        val info = runBlocking {
            Json.parseToJsonElement(fetch("http://127.0.0.1:$port/api/v1/info")).jsonObject
        }
        assertEquals("192.168.4.9", info["localAddress"]!!.jsonPrimitive.content)
    }

    private fun startServer(port: Int): EmbeddedServer {
        val candidate = EmbeddedServer(
            config = ServerConfig(port = port),
            localAddressResolver = { "127.0.0.1" },
            fileRepository = FakeFileRepository(),
        )
        assertTrue("start should succeed", candidate.start().isSuccess)
        return candidate
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun <T> withClient(block: suspend (HttpClient) -> T): T =
        HttpClient(ClientCIO).use { client -> runBlocking { block(client) } }

    private fun fetch(url: String): String = withClient { client ->
        client.get(url).bodyAsText()
    }
}

/**
 * Pure-JVM sanity checks for the address resolver. NetworkInterface
 * enumeration is plain Java, so it works without Android.
 */
class NetworkAddressProviderTest {

    @Test
    fun `returns null or a valid ipv4 string`() {
        val address = NetworkAddressProvider.getLocalIpv4Address()
        if (address != null) {
            val parts = address.split(".")
            assertEquals(4, parts.size)
            assertTrue(parts.all { it.toIntOrNull() in 0..255 })
        }
    }
}