package com.zaplink.server

import com.zaplink.transfer.EmptyFileCatalog
import com.zaplink.transfer.FileCatalog
import com.zaplink.transfer.SharedFile
import com.zaplink.transfer.formatFileSize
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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * HTTP routes for milestones M1–M2.
 *
 * [boundPort] must return the port actually bound by the engine
 * (which differs from [ServerConfig.port] when the configured
 * port is `0`); it is read per request so it stays correct
 * across restarts.
 *
 * [fileCatalog] backs the file endpoints in [filesRoutes] and
 * the landing-page file list. It defaults to [EmptyFileCatalog]
 * so tests and pre-permission starts keep working without a
 * storage source wired in.
 */
fun Application.configureZapLinkServer(
    config: ServerConfig,
    addressProvider: NetworkAddressProvider,
    boundPort: suspend () -> Int,
    fileCatalog: FileCatalog = EmptyFileCatalog,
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
            // A failing catalog must not take the landing page down
            // with it; show the empty state instead.
            val files = runCatching { fileCatalog.list() }.getOrDefault(emptyList())
            call.respondText(
                text = buildIndexHtml(
                    localAddress = address,
                    port = port,
                    config = config,
                    files = files,
                ),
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

        filesRoutes(fileCatalog)
    }
}

/**
 * Landing page confirming the server is reachable and listing
 * the files currently available for download. The address is a
 * provider-validated IPv4 string and the port an integer, but
 * all interpolated values (including file names, which come from
 * MediaStore / user-picked files) are HTML-escaped defensively.
 */
internal fun buildIndexHtml(
    localAddress: String?,
    port: Int,
    config: ServerConfig,
    files: List<SharedFile> = emptyList(),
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
            <style>
                body { font-family: system-ui, sans-serif; margin: 2rem; }
                li { margin: 0.5rem 0; }
                .meta { color: #555; }
                a.download { padding: 0.25rem 0.75rem; border: 1px solid #555; border-radius: 4px; text-decoration: none; }
            </style>
        </head>
        <body>
            <h1>ZapLink</h1>
            <p class="status">Server status: <strong>Running</strong></p>
            <p>You are connected to ZapLink. This server is reachable on your local network.</p>
            $addressLine
            <h2>Files</h2>
            ${filesSection(files)}
            <p><a href="/api/v1/info">Server info (JSON)</a> &middot;
            <a href="/api/v1/files">Files (JSON)</a></p>
        </body>
        </html>
    """.trimIndent()
}

private fun filesSection(files: List<SharedFile>): String {
    if (files.isEmpty()) {
        return "<p>No files are available yet. Grant media access in the app, " +
            "or add files with &ldquo;Add Files&rdquo;.</p>"
    }
    val items = files.joinToString(separator = "\n") { file ->
        val href = "/api/v1/files/${urlEncodePathSegment(file.id)}"
        """<li><span class="file-name">${escapeHtml(file.name)}</span> <span class="meta">${escapeHtml(formatFileSize(file.size))} &middot; ${escapeHtml(file.mimeType)}</span> <a class="download" href="$href" download="${escapeHtml(file.name)}">Download</a> <a href="$href">View</a></li>"""
    }
    return "<ul>\n$items\n</ul>"
}

/** Percent-encodes one URL path segment (file IDs are opaque tokens, not paths). */
private fun urlEncodePathSegment(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")

private fun escapeHtml(value: String): String =
    value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
