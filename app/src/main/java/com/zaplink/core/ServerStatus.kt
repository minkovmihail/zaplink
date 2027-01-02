package com.zaplink.core

/**
 * Whether the local sharing server is accepting connections.
 *
 * [Starting] is the transient state while the socket is being
 * bound; [Error] means a start attempt failed (for example a
 * port conflict) and [Stopped] means no server is running.
 */
enum class ServerStatus(val label: String) {
    Stopped("Stopped"),
    Starting("Starting"),
    Running("Running"),
    Error("Error"),
}
