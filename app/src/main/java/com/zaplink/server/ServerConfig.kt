package com.zaplink.server

/**
 * Bind configuration for the embedded server.
 *
 * [host] defaults to [DEFAULT_HOST] (`0.0.0.0`), which binds all
 * local network interfaces so other devices on the same Wi-Fi can
 * reach the server. Binding only `127.0.0.1` would restrict it to
 * this device.
 *
 * Port `0` asks the OS for an ephemeral port. It is supported so
 * tests can start a real server without colliding with a fixed
 * port; production code uses [DEFAULT] (port 8080).
 */
data class ServerConfig(
    val host: String = DEFAULT_HOST,
    val port: Int = DEFAULT_PORT,
) {
    init {
        require(port in 0..MAX_PORT) { "Port must be in 0..$MAX_PORT, was $port" }
        require(host.isNotBlank()) { "Host must not be blank" }
    }

    /**
     * LAN URL for [address] (a local IPv4 address), or `null` when
     * no address is known yet. [port] defaults to the configured
     * port but callers should pass the actually bound port when
     * the configured port is `0` (ephemeral).
     */
    fun lanUrl(address: String?, port: Int = this.port): String? =
        address?.takeIf { it.isNotBlank() }?.let { "http://$it:$port" }

    companion object {
        const val DEFAULT_PORT: Int = 8080
        const val DEFAULT_HOST: String = "0.0.0.0"
        const val MAX_PORT: Int = 65535

        val DEFAULT: ServerConfig = ServerConfig()
    }
}
