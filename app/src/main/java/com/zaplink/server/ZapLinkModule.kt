package com.zaplink.server

import io.ktor.http.ContentType
import io.ktor.http.withCharset
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

/**
 * HTTP routes for milestone M1.
 *
 * [boundPort] must return the port actually bound by the engine
 * (which differs from [ServerConfig.port] when the configured
 * port is `0`); it is read per request so it stays correct
 * across restarts.
 */
fun Application.configureZapLinkServer(
    config: ServerConfig,
    addressProvider: NetworkAddressProvider,
    boundPort: suspend () -> Int,
) {
    install(ContentNegotiation) {
        json(
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
                explicitNulls = false
                // Include default-valued fields (name, status, ...)
                // so /api/v1/info is self-describing.
                encodeDefaults = true
            },
        )
    }

    routing {
        get("/") {
            val address = addressProvider.localIPv4Address()
            val port = boundPort()
            call.respondText(
                text = buildIndexHtml(localAddress = address, port = port, config = config),
                contentType = ContentType.Text.Html.withCharset(Charsets.UTF_8),
            )
        }

        get("/api/v1/info") {
            val address = addressProvider.localIPv4Address()
            val port = boundPort()
            call.respond(
                ServerInfo(
                    port = port,
                    localAddress = address,
                    url = config.lanUrl(address, port),
                ),
            )
        }
    }
}

/**
 * Minimal landing page confirming the server is reachable.
 * The address is a provider-validated IPv4 string and the port
 * an integer, but both are HTML-escaped defensively.
 */
internal fun buildIndexHtml(
    localAddress: String?,
    port: Int,
    config: ServerConfig,
): String {
    val url = config.lanUrl(localAddress, port)
    val addressLine = if (localAddress != null && url != null) {
        """<p>Address: <code>${escapeHtml(localAddress)}</code></p>
        <p>Open <a href="$url">${escapeHtml(url)}</a> from another device on the same Wi-Fi network.</p>"""
    } else {
        "<p>No local network address is available yet.</p>"
    }
    return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>ZapLink</title>
        </head>
        <body>
            <h1>ZapLink</h1>
            <p class="status">Server status: <strong>Running</strong></p>
            <p>You are connected to ZapLink. This server is reachable on your local network.</p>
            $addressLine
            <p><a href="/api/v1/info">Server info (JSON)</a></p>
        </body>
        </html>
    """.trimIndent()
}

private fun escapeHtml(value: String): String =
    value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
