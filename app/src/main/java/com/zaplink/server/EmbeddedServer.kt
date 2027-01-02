package com.zaplink.server

import com.zaplink.core.ServerStatus
import com.zaplink.transfer.EmptyFileCatalog
import com.zaplink.transfer.FileCatalog
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.BindException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns the single embedded Ktor CIO server for the app.
 *
 * Independent of Compose: the UI observes [status],
 * [localAddress], [boundPort] and [lastError] as [StateFlow]s
 * and calls the suspend [start]/[stop]. All start/stop work
 * happens off the main thread; no `GlobalScope` is used.
 *
 * At most one engine exists at a time. [start] is idempotent:
 * calling it while running is a no-op returning `true`, and
 * concurrent start/stop calls are serialized with a [Mutex].
 * A failed bind (for example a port conflict) leaves no engine
 * behind and reports [ServerStatus.Error] plus [lastError].
 */
class EmbeddedServer(
    val config: ServerConfig = ServerConfig.DEFAULT,
    private val addressProvider: NetworkAddressProvider = NetworkAddressProvider(),
    private val fileCatalog: FileCatalog = EmptyFileCatalog,
) {

    private val mutex = Mutex()
    private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    private val _status = MutableStateFlow(ServerStatus.Stopped)
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    private val _localAddress = MutableStateFlow<String?>(null)
    val localAddress: StateFlow<String?> = _localAddress.asStateFlow()

    /** Port actually bound, or `null` when not running. */
    private val _boundPort = MutableStateFlow<Int?>(null)
    val boundPort: StateFlow<Int?> = _boundPort.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isRunning: Boolean
        get() = engine != null

    /** Scope owned solely by [shutdown]; never `GlobalScope`. */
    private val shutdownScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val shutdownStarted = AtomicBoolean(false)

    /**
     * Starts the server on [config.host]:[config.port].
     *
     * Returns `true` when the server is running afterwards
     * (including when it was already running), `false` when the
     * bind failed, in which case [status] is [ServerStatus.Error]
     * and [lastError] describes the failure.
     */
    suspend fun start(): Boolean = mutex.withLock {
        if (engine != null) return@withLock true

        _status.value = ServerStatus.Starting
        _lastError.value = null

        val server = try {
            embeddedServer(
                factory = CIO,
                host = config.host,
                port = config.port,
            ) {
                configureZapLinkServer(
                    config = config,
                    addressProvider = addressProvider,
                    boundPort = { resolvedPort() },
                    fileCatalog = fileCatalog,
                )
            }
        } catch (e: Exception) {
            return@withLock failStart(e)
        }

        try {
            withContext(Dispatchers.IO) { server.start(wait = false) }
        } catch (e: Exception) {
            runCatching { server.stop(0, 0, TimeUnit.MILLISECONDS) } // grace, timeout
            return@withLock failStart(e)
        }

        engine = server
        _boundPort.value = resolvedPort()
        _localAddress.value = withContext(Dispatchers.IO) {
            addressProvider.localIPv4Address()
        }
        _status.value = ServerStatus.Running
        true
    }

    /**
     * Stops the server and releases its port. Idempotent: stopping
     * a stopped server is a no-op. Safe to call after a failed
     * [start].
     */
    suspend fun stop() {
        mutex.withLock {
            val current = engine ?: run {
                _status.value = ServerStatus.Stopped
                _boundPort.value = null
                _localAddress.value = null
                return@withLock
            }
            engine = null
            try {
                withContext(Dispatchers.IO) {
                    // Positional args: shutdownGracePeriod, shutdownTimeout, unit.
                    current.stop(0, 1000, TimeUnit.MILLISECONDS)
                }
            } catch (e: Exception) {
                // The engine reference is already cleared; the
                // port is released by the engine's own shutdown.
            } finally {
                _boundPort.value = null
                _localAddress.value = null
                _status.value = ServerStatus.Stopped
            }
        }
    }

    /**
     * Stops the server asynchronously from a non-suspend context
     * (for example `ViewModel.onCleared`, where `viewModelScope`
     * is already cancelled). Runs at most once.
     */
    fun shutdown() {
        if (!shutdownStarted.compareAndSet(false, true)) return
        shutdownScope.launch {
            try {
                stop()
            } finally {
                shutdownScope.cancel()
            }
        }
    }

    private fun failStart(error: Exception): Boolean {
        _boundPort.value = null
        _localAddress.value = null
        _lastError.value = when (error) {
            is BindException -> "Could not bind ${config.host}:${config.port}: " +
                (error.message ?: "address already in use")
            is IOException -> error.message ?: "I/O error starting the server"
            else -> error.message ?: "Failed to start the server"
        }
        _status.value = ServerStatus.Error
        return false
    }

    private suspend fun resolvedPort(): Int =
        engine?.engine?.resolvedConnectors()?.firstOrNull()?.port
            ?: config.port
}
