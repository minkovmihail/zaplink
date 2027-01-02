package com.zaplink.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerInfoTest {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun serializesExpectedFields() {
        val encoded = json.encodeToString(
            ServerInfo(port = 8080, localAddress = "192.168.1.42", url = "http://192.168.1.42:8080"),
        )
        val fields = Json.parseToJsonElement(encoded).jsonObject
        assertEquals("ZapLink", fields.getValue("name").jsonPrimitive.content)
        assertEquals("running", fields.getValue("status").jsonPrimitive.content)
        assertEquals("v1", fields.getValue("apiVersion").jsonPrimitive.content)
        assertEquals(8080, fields.getValue("port").jsonPrimitive.intOrNull)
        assertEquals("192.168.1.42", fields.getValue("localAddress").jsonPrimitive.content)
        assertEquals(
            "http://192.168.1.42:8080",
            fields.getValue("url").jsonPrimitive.content,
        )
    }

    @Test
    fun roundTripsThroughJson() {
        val info = ServerInfo(port = 8080, localAddress = "192.168.1.42", url = "http://192.168.1.42:8080")
        assertEquals(info, json.decodeFromString<ServerInfo>(json.encodeToString(info)))
    }

    @Test
    fun decodesInfoWithMissingNullableFields() {
        val decoded = json.decodeFromString<ServerInfo>(
            """{"port": 8080, "status": "running"}""",
        )
        assertEquals("ZapLink", decoded.name)
        assertEquals(8080, decoded.port)
        assertEquals(null, decoded.localAddress)
        assertEquals(null, decoded.url)
    }
}
