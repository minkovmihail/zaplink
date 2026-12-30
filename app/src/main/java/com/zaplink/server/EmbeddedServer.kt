package com.zaplink.server

import com.zaplink.transfer.FileRepository
import com.zaplink.transfer.SharedFile
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.net.BindException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * The embedded Ktor CIO HTTP server.
 *
 * Deliberately free of any Compose or Android UI dependencies: the
 * UI observes [status] and calls [start]/[stop]. The instance owns
 * its own server job, so lifecycle cleanup happens inside [stop].
 *
 * @param config Bind host/port; the default binds to all interfaces
 *   on port 8080 so LAN devices can reach the server.
 * @param localAddressResolver Supplies the phone's LAN IPv4 address
 *   (used by the info endpoint). Injectable for testing.
 * @param fileRepository Source of shareable files exposed by the
 *   M2 file API and the browser home page.
 */
class EmbeddedServer(
    private val config: ServerConfig = ServerConfig(),
    private val localAddressResolver: () -> String? = { NetworkAddressProvider.getLocalIpv4Address() },
    private val fileRepository: FileRepository,
) {

    private val mutex = Any()
    private var engine: EmbeddedServer<*, *>? = null

    private val _status = MutableStateFlow(ServerStatus.Stopped)

    /** Reactive server state for the dashboard. */
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    /**
     * Starts the server. Safe to call more than once: a second call
     * while the server is already running fails with
     * [ServerAlreadyRunningException] instead of spawning a duplicate.
     *
     * @return [Result.success] once the server is accepting
     *   connections, or [Result.failure] with [ServerAlreadyRunningException]
     *   or [PortInUseException] when the port cannot be bound.
     */
    fun start(): Result<Unit> = synchronized(mutex) {
        if (engine != null) {
            return Result.failure(ServerAlreadyRunningException(config.port))
        }

        val candidate = embeddedServer(CIO, port = config.port, host = config.host) {
            zapLinkModule(config, localAddressResolver, fileRepository)
        }

        try {
            candidate.start(wait = false)
            isListening().onFailure { probeFailure ->
                throw ServerStartFailedException(
                    "Server did not begin listening on port ${config.port}",
                    probeFailure,
                )
            }
        } catch (e: Exception) {
            runCatching {
                candidate.stop(GracefulShutdownPeriodMs, ForcedShutdownTimeoutMs)
            }
            _status.value = _status.value.copy(
                state = ServerStatus.State.STOPPED,
                errorMessage = describeFailure(e),
            )
            return Result.failure(
                when (e) {
                    is BindException -> PortInUseException(config.port, e)
                    is ServerStartFailedException -> e
                    else -> ServerStartFailedException(
                        "Failed to start server: ${e.message ?: e::class.java.simpleName}",
                        e,
                    )
                },
            )
        }

        engine = candidate
        _status.value = ServerStatus(
            state = ServerStatus.State.RUNNING,
            localAddress = localAddressResolver(),
            port = config.port,
        )
        Result.success(Unit)
    }

    /**
     * Stops the server and releases the port. Idempotent: stopping an
     * already-stopped server is a no-op.
     */
    fun stop() {
        synchronized(mutex) {
            val current = engine ?: return
            engine = null
            runCatching {
                current.stop(GracefulShutdownPeriodMs, ForcedShutdownTimeoutMs)
            }
            _status.value = _status.value.copy(
                state = ServerStatus.State.STOPPED,
                errorMessage = null,
            )
        }
    }

    /**
     * Probes localhost to confirm the engine is actually accepting
     * connections. Ktor's CIO engine can defer bind failures, so a
     * successful [start] alone does not guarantee the port is live.
     *
     * Returns [Result.failure] with the probe's cause when the port
     * is unreachable, so the failure stays diagnosable instead of
     * being silently swallowed.
     */
    private fun isListening(): Result<Unit> = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", config.port), ProbeTimeoutMs)
        }
    }

    /**
     * Builds the user-facing error message. Includes the exception
     * cause when present so low-level failures (e.g. a refused probe
     * connection) remain visible in the UI instead of being hidden
     * behind a generic message.
     */
    private fun describeFailure(e: Exception): String {
        val base = when (e) {
            is BindException -> "Port ${config.port} is already in use."
            else -> "Failed to start server: ${e.message ?: e::class.java.simpleName}"
        }
        val cause = e.cause ?: return base
        val causeText = cause.message?.let { "${cause::class.java.simpleName}: $it" }
            ?: cause::class.java.simpleName
        return "$base (caused by $causeText)"
    }

    private companion object {
        const val GracefulShutdownPeriodMs = 500L
        const val ForcedShutdownTimeoutMs = 1_000L
        const val ProbeTimeoutMs = 2_000
    }
}

/** Thrown (as a [Result.failure]) when a server is already running. */
class ServerAlreadyRunningException(port: Int) :
    Exception("A ZapLink server instance is already running on port $port.")

/** Thrown (as a [Result.failure]) when the requested port cannot be bound. */
class PortInUseException(port: Int, cause: Throwable? = null) :
    Exception("Port $port is already in use; try again later.", cause)

/** Internal: server started but never began listening. */
private class ServerStartFailedException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

/**
 * JSON payload returned by `GET /api/v1/info`.
 */
@Serializable
data class ServerInfo(
    val app: String,
    val version: String,
    val status: String,
    val port: Int,
    val localAddress: String?,
)

private const val APP_NAME = "ZapLink"
private const val APP_VERSION = "0.1.0"

/**
 * Wires the ZapLink routes and content negotiation into a Ktor
 * [Application]. Kept as a top-level extension so it is reusable and
 * testable independently of the lifecycle wrapper.
 */
internal fun Application.zapLinkModule(
    config: ServerConfig,
    localAddressResolver: () -> String?,
    fileRepository: FileRepository,
) {
    install(ContentNegotiation) {
        json()
    }

    routing {
        get("/api/v1/info") {
            call.respond(
                ServerInfo(
                    app = APP_NAME,
                    version = APP_VERSION,
                    status = "running",
                    port = config.port,
                    localAddress = localAddressResolver(),
                ),
            )
        }

        get("/") {
            val files = fileRepository.listFiles()
            call.respondText(
                text = buildHomePage(files),
                contentType = ContentType.Text.Html,
                status = HttpStatusCode.OK,
            )
        }

        fileRoutes(fileRepository)
    }
}

/**
 * Minimal self-contained HTML page serving as the LAN browser
 * interface: server status plus the list of shareable files with
 * download links. No external assets, no scripts: works offline on
 * any device that can reach the LAN.
 */
private fun buildHomePage(files: List<SharedFile>): String {
    val fileList = if (files.isEmpty()) {
        "<p class=\"empty\">No files available yet. Add files from the ZapLink app on your phone.</p>"
    } else {
        val items = files.joinToString(separator = "\n                ") { file ->
            """
                <li>
                    <a class="download" href="/api/v1/files/${file.id}" download>${escapeHtml(file.name)}</a>
                    <span class="meta">${escapeHtml(file.mimeType)} &middot; ${humanReadableSize(file.sizeBytes)} &middot; ${escapeHtml(file.source.label)}</span>
                </li>
            """.trimIndent()
        }
        "<ul class=\"files\">\n                $items\n            </ul>"
    }

    return """
    <!DOCTYPE html>
    <html lang="en">
    <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>$APP_NAME</title>
        <style>
            body {
                font-family: system-ui, sans-serif;
                margin: 0;
                padding: 2rem;
                background: #101418;
                color: #e6e9ec;
                display: flex;
                justify-content: center;
            }
            main {
                max-width: 40rem;
                width: 100%;
            }
            h1 { color: #7fd0ff; }
            h2 { color: #b8c4cc; font-size: 1.1rem; margin-top: 2rem; }
            .status {
                padding: 1rem;
                border-radius: 8px;
                background: #17321f;
                border: 1px solid #2e7d46;
            }
            ul.files { list-style: none; padding: 0; margin: 1rem 0; }
            ul.files li {
                display: flex;
                flex-wrap: wrap;
                align-items: baseline;
                gap: 0.5rem;
                padding: 0.6rem 0.25rem;
                border-bottom: 1px solid #232a31;
            }
            a.download {
                color: #7fd0ff;
                font-weight: 600;
                text-decoration: none;
                word-break: break-all;
            }
            a.download:hover { text-decoration: underline; }
            .meta { color: #8b98a1; font-size: 0.85rem; }
            .empty { color: #8b98a1; }
            .refresh { color: #7fd0ff; font-size: 0.9rem; }
        </style>
    </head>
    <body>
        <main>
            <h1>$APP_NAME</h1>
            <div class="status">
                <strong>Server status: running</strong>
                <p>This server is reachable. You can share files from your phone to this device.</p>
            </div>
            <h2>Files (${files.size})</h2>
            $fileList
            <p><a class="refresh" href="/">Refresh</a></p>
        </main>
    </body>
    </html>
""".trimIndent()
}

/** Escapes text for safe inclusion in HTML. */
private fun escapeHtml(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")

/** Human-readable byte size, e.g. `1.5 MB`. */
private fun humanReadableSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (index == 0) "${bytes} B" else "%.1f %s".format(value, units[index])
}

/** Short human label for a file's origin, shown in the browser UI. */
private val com.zaplink.transfer.FileSource.label: String
    get() = when (this) {
        com.zaplink.transfer.FileSource.MEDIA -> "device media"
        com.zaplink.transfer.FileSource.USER_ADDED -> "user added"
    }