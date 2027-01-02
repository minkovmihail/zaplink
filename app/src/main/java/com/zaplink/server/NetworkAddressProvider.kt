package com.zaplink.server

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketException

/**
 * Resolves this device's local IPv4 address for display and for
 * building LAN URLs.
 *
 * Uses only `java.net.NetworkInterface`, so it needs no Android
 * permission and runs identically in JVM unit tests. The address
 * is re-read on each call: Wi-Fi addresses can change while the
 * server is running.
 */
class NetworkAddressProvider {

    /** Local IPv4 address preferred for LAN access, or `null`. */
    fun localIPv4Address(): String? {
        return try {
            val candidates = NetworkInterface.getNetworkInterfaces()
                .toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
            selectPreferredIPv4Address(candidates)
        } catch (e: SocketException) {
            null
        }
    }

    companion object {

        /**
         * Picks the address other LAN devices should use from
         * [addresses]: a site-local (RFC 1918) IPv4 address first,
         * then any other non-loopback, non-link-local, non-multicast
         * IPv4 address. IPv6, loopback and link-local addresses
         * (e.g. `169.254.x.x`) are never selected. Returns `null`
         * when no usable address exists.
         */
        internal fun selectPreferredIPv4Address(
            addresses: Collection<InetAddress>,
        ): String? {
            val usable = addresses.filter { address ->
                address is Inet4Address &&
                    !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress &&
                    !address.isMulticastAddress
            }
            return usable
                .sortedBy { if ((it as Inet4Address).isSiteLocalAddress) 0 else 1 }
                .firstOrNull()
                ?.hostAddress
        }
    }
}
