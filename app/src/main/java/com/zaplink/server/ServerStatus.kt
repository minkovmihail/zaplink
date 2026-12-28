package com.zaplink.server

/**
 * Snapshot of the embedded server's state, observed by the UI.
 */
data class ServerStatus(
    val state: State,
    val localAddress: String?,
    val port: Int,
    val errorMessage: String? = null,
) {
    val isRunning: Boolean get() = state == State.RUNNING

    /** e.g. `http://192.168.1.42:8080`, or null when no LAN address is known. */
    val shareUrl: String?
        get() = localAddress?.let { "http://$it:$port" }

    enum class State {
        STOPPED,
        RUNNING,
    }

    companion object {
        val Stopped = ServerStatus(State.STOPPED, localAddress = null, port = ServerConfig.DEFAULT_PORT)
    }
}