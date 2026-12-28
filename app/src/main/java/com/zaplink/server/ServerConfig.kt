package com.zaplink.server

/**
 * Configuration for the embedded HTTP server.
 *
 * @property host Interface to bind to. The default binds to all
 *   available interfaces so other devices on the LAN can reach the
 *   server; binding to localhost only would make sharing impossible.
 * @property port TCP port the server listens on.
 */
data class ServerConfig(
    val host: String = DEFAULT_HOST,
    val port: Int = DEFAULT_PORT,
) {
    companion object {
        const val DEFAULT_HOST = "0.0.0.0"
        const val DEFAULT_PORT = 8080
    }
}