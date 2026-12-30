package com.zaplink.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zaplink.server.EmbeddedServer
import com.zaplink.server.NetworkAddressProvider
import com.zaplink.server.ServerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * UI-facing snapshot of the dashboard's server information.
 */
data class DashboardUiState(
    val status: ServerStatus = ServerStatus.Stopped,
    val localAddress: String? = null,
)

/**
 * Connects the embedded server to the dashboard.
 *
 * The server itself stays UI-free; this ViewModel merely observes
 * [EmbeddedServer.status] and exposes commands for the buttons.
 */
class ServerViewModel(
    private val server: EmbeddedServer,
) : ViewModel() {

    private val _localAddress = MutableStateFlow<String?>(null)
    val localAddress: StateFlow<String?> = _localAddress.asStateFlow()

    val uiState: StateFlow<DashboardUiState> =
        combine(server.status, _localAddress) { status, localAddress ->
            DashboardUiState(status = status, localAddress = localAddress)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = DashboardUiState(),
        )

    init {
        // Network interface enumeration is a blocking system call;
        // keep it off the main thread.
        viewModelScope.launch {
            _localAddress.value = withContext(Dispatchers.IO) {
                NetworkAddressProvider.getLocalIpv4Address()
            }
        }
    }

    fun startSharing() {
        viewModelScope.launch {
            // start() performs blocking socket I/O (bind + probe);
            // Android forbids network I/O on the main thread.
            withContext(Dispatchers.IO) {
                server.start()
            }
        }
    }

    fun stopSharing() {
        viewModelScope.launch {
            // stop() blocks on the shutdown handshake; keep it off Main.
            withContext(Dispatchers.IO) {
                server.stop()
            }
        }
    }

    override fun onCleared() {
        // Make sure the server is always torn down when the owning
        // activity is finished. Runs on a background thread so the
        // main thread is never blocked by the shutdown handshake.
        CoroutineScope(Dispatchers.IO).launch {
            server.stop()
        }
        super.onCleared()
    }
}