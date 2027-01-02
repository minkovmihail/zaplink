package com.zaplink.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zaplink.core.ServerStatus
import com.zaplink.server.EmbeddedServer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Immutable dashboard state derived from the [EmbeddedServer]. */
data class DashboardUiState(
    val serverStatus: ServerStatus = ServerStatus.Stopped,
    val localAddress: String? = null,
    val boundPort: Int? = null,
    val serverUrl: String? = null,
    val lastError: String? = null,
    val mediaAccessGranted: Boolean = false,
) {
    val isRunning: Boolean get() = serverStatus == ServerStatus.Running
}

/**
 * Bridges the [EmbeddedServer] to the dashboard. Start/stop are
 * explicit user actions; server state is observed reactively
 * through [uiState]. The server itself is owned by the
 * application (single instance), not by this ViewModel.
 *
 * [mediaAccessChecker] reports whether the media permissions
 * needed by the M2 file catalog are currently granted; it is
 * re-read after every permission request via
 * [refreshMediaAccess]. It defaults to `false` for tests.
 */
class DashboardViewModel(
    private val server: EmbeddedServer,
    private val mediaAccessChecker: () -> Boolean = { false },
) : ViewModel() {

    private val _mediaAccessGranted = kotlinx.coroutines.flow.MutableStateFlow(
        runCatching(mediaAccessChecker).getOrDefault(false),
    )

    val uiState: StateFlow<DashboardUiState> =
        combine(
            server.status,
            server.localAddress,
            server.boundPort,
            server.lastError,
            _mediaAccessGranted,
        ) { status, localAddress, boundPort, lastError, mediaAccessGranted ->
            DashboardUiState(
                serverStatus = status,
                localAddress = localAddress,
                boundPort = boundPort,
                serverUrl = if (status == ServerStatus.Running) {
                    server.config.lanUrl(localAddress, boundPort ?: server.config.port)
                } else {
                    null
                },
                lastError = lastError,
                mediaAccessGranted = mediaAccessGranted,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = DashboardUiState(),
        )

    /** Re-reads the media-permission grant state (call after a permission request returns). */
    fun refreshMediaAccess() {
        _mediaAccessGranted.value = runCatching(mediaAccessChecker).getOrDefault(false)
    }

    fun startSharing() {
        viewModelScope.launch { server.start() }
    }

    fun stopSharing() {
        viewModelScope.launch { server.stop() }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here, so stop the
        // server through the server's own shutdown scope instead.
        server.shutdown()
        super.onCleared()
    }

    companion object {
        fun factory(
            server: EmbeddedServer,
            mediaAccessChecker: () -> Boolean = { false },
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { DashboardViewModel(server, mediaAccessChecker) }
            }
    }
}
