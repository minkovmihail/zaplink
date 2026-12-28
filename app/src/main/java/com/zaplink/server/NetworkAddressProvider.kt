package com.zaplink.server

import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Resolves the phone's local IPv4 address on the LAN.
 *
 * Enumeration of network interfaces requires no runtime permissions
 * on Android, so this stays lightweight and privacy-friendly.
 */
object NetworkAddressProvider {

    /**
     * Returns the first site-local (private) IPv4 address found on an
     * up, non-loopback interface, or `null` when no such address
     * exists (for example, when no Wi-Fi network is connected).
     */
    fun getLocalIpv4Address(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull()
            ?: return null

        var fallback: String? = null
        for (networkInterface in interfaces) {
            val isUp = runCatching { networkInterface.isUp }.getOrDefault(false)
            if (!isUp || networkInterface.isLoopback) continue

            for (address in networkInterface.inetAddresses) {
                if (address !is Inet4Address || address.isLoopbackAddress) continue
                if (address.isSiteLocalAddress) {
                    return address.hostAddress
                }
                if (fallback == null) {
                    fallback = address.hostAddress
                }
            }
        }
        return fallback
    }
}