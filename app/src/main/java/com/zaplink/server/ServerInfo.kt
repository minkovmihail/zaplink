package com.zaplink.server

import kotlinx.serialization.Serializable

/**
 * JSON payload returned by `GET /api/v1/info`.
 *
 * [port] is the port actually bound, which may differ from the
 * configured port when the server was started with port `0`.
 * [localAddress] and [url] are `null` when no LAN IPv4 address
 * could be determined.
 */
@Serializable
data class ServerInfo(
    val name: String = APP_NAME,
    val version: String = APP_VERSION,
    val apiVersion: String = API_VERSION,
    val status: String = "running",
    val port: Int,
    val localAddress: String? = null,
    val url: String? = null,
) {
    companion object {
        const val APP_NAME: String = "ZapLink"
        const val APP_VERSION: String = "0.1.0"
        const val API_VERSION: String = "v1"
    }
}
