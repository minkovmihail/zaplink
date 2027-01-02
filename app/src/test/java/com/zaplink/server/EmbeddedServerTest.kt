package com.zaplink.server

import com.zaplink.core.ServerStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL

/**
 * Real CIO server integration tests on an ephemeral port
 * (port 0), exercising start/stop, duplicate starts, port
 * conflicts and the actual HTTP routes.
 */
class EmbeddedServerTest {

    private data class HttpResult(val statusCode: Int, val contentType: String?, val body: String)

    private fun httpGet(url: String): HttpResult {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        try {
            val body = if (connection.responseCode in 200..399) {
                connection.inputStream.bufferedReader().readText()
            } else {
                connection.errorStream?.bufferedReader()?.readText().orEmpty()
            }
            return HttpResult(connection.responseCode, connection.contentType, body)
        } finally {
            connection.disconnect()
        }
    }

    private fun ephemeralServer() = EmbeddedServer(ServerConfig(port = 0))

    @Test
    fun startThenStopUpdatesStatusAndBoundPort() = runBlocking {
        val server = ephemeralServer()
        try {
            assertEquals(ServerStatus.Stopped, server.status.value)
            assertTrue(server.start())
            assertEquals(ServerStatus.Running, server.status.value)
            assertNotNull(server.boundPort.value)
            assertTrue(server.boundPort.value!! != 0)

            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
            assertNull(server.boundPort.value)
            assertNull(server.localAddress.value)

            // Stopping a stopped server is a no-op.
            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
        } finally {
            server.stop()
        }
    }

    @Test
    fun duplicateStartDoesNotCreateSecondInstance() = runBlocking {
        val server = ephemeralServer()
        try {
            assertTrue(server.start())
            val firstPort = server.boundPort.value
            assertTrue(server.start())
            assertEquals(ServerStatus.Running, server.status.value)
            assertEquals(firstPort, server.boundPort.value)

            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
        } finally {
            server.stop()
        }
    }

    @Test
    fun canRestartAfterStop() = runBlocking {
        val server = ephemeralServer()
        try {
            assertTrue(server.start())
            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
            assertTrue(server.start())
            assertEquals(ServerStatus.Running, server.status.value)
        } finally {
            server.stop()
        }
    }

    @Test
    fun infoEndpointReturnsValidJson() = runBlocking {
        val server = ephemeralServer()
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            val result = httpGet("http://127.0.0.1:$port/api/v1/info")

            assertEquals(200, result.statusCode)
            assertTrue(result.contentType.orEmpty().contains("application/json"))
            val info = Json { ignoreUnknownKeys = true }
                .decodeFromString<ServerInfo>(result.body)
            assertEquals("ZapLink", info.name)
            assertEquals("v1", info.apiVersion)
            assertEquals("running", info.status)
            assertEquals(port, info.port)
        } finally {
            server.stop()
        }
    }

    @Test
    fun rootReturnsHtmlConfirmingReachability() = runBlocking {
        val server = ephemeralServer()
        try {
            assertTrue(server.start())
            val port = requireNotNull(server.boundPort.value)
            val result = httpGet("http://127.0.0.1:$port/")

            assertEquals(200, result.statusCode)
            assertTrue(result.contentType.orEmpty().contains("text/html"))
            assertTrue(result.body.contains("ZapLink"))
            assertTrue(result.body.contains("Running"))
            assertTrue(result.body.contains("reachable", ignoreCase = true))
        } finally {
            server.stop()
        }
    }

    @Test
    fun portConflictFailsGracefullyWithErrorStatus() = runBlocking {
        ServerSocket(0).use { blocker ->
            val server = EmbeddedServer(ServerConfig(port = blocker.localPort))
            assertFalse(server.start())
            assertEquals(ServerStatus.Error, server.status.value)
            assertNotNull(server.lastError.value)
            assertNull(server.boundPort.value)
            // Recovery: stopping after a failed start is a no-op.
            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
        }
    }

    @Test
    fun concurrentStartsProduceSingleRunningInstance() = runBlocking {
        val server = ephemeralServer()
        try {
            val first = async { server.start() }
            val second = async { server.start() }
            assertTrue(first.await())
            assertTrue(second.await())
            assertEquals(ServerStatus.Running, server.status.value)
            server.stop()
            assertEquals(ServerStatus.Stopped, server.status.value)
        } finally {
            server.stop()
        }
    }
}
