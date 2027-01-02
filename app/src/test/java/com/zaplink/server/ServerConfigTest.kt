package com.zaplink.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ServerConfigTest {

    @Test
    fun defaultUsesPort8080OnAllInterfaces() {
        assertEquals(8080, ServerConfig.DEFAULT.port)
        assertEquals("0.0.0.0", ServerConfig.DEFAULT.host)
        assertEquals(ServerConfig.DEFAULT, ServerConfig())
    }

    @Test
    fun lanUrlBuildsHttpUrlForAddress() {
        assertEquals(
            "http://192.168.1.42:8080",
            ServerConfig.DEFAULT.lanUrl("192.168.1.42"),
        )
    }

    @Test
    fun lanUrlUsesExplicitPort() {
        assertEquals(
            "http://10.0.0.2:9000",
            ServerConfig.DEFAULT.lanUrl("10.0.0.2", port = 9000),
        )
    }

    @Test
    fun lanUrlIsNullWithoutAddress() {
        assertNull(ServerConfig.DEFAULT.lanUrl(null))
        assertNull(ServerConfig.DEFAULT.lanUrl(""))
    }

    @Test
    fun rejectsOutOfRangePorts() {
        assertThrows(IllegalArgumentException::class.java) { ServerConfig(port = -1) }
        assertThrows(IllegalArgumentException::class.java) { ServerConfig(port = 65536) }
    }

    @Test
    fun allowsEphemeralPortZero() {
        assertEquals(0, ServerConfig(port = 0).port)
    }

    @Test
    fun rejectsBlankHost() {
        assertThrows(IllegalArgumentException::class.java) { ServerConfig(host = " ") }
    }
}
