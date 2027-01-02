package com.zaplink.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress

class NetworkAddressProviderTest {

    private fun ipv4(dotted: String): InetAddress =
        InetAddress.getByAddress(
            dotted,
            dotted.split('.').map { it.toInt().toByte() }.toByteArray(),
        )

    private fun ipv6(hex: String): InetAddress =
        // IP literals are parsed locally, without DNS lookups.
        InetAddress.getByName(hex)

    @Test
    fun prefersSiteLocalOverLoopbackAndLinkLocal() {
        val addresses = listOf(
            ipv4("127.0.0.1"),
            ipv4("169.254.1.2"),
            ipv4("192.168.1.42"),
        )
        assertEquals(
            "192.168.1.42",
            NetworkAddressProvider.selectPreferredIPv4Address(addresses),
        )
    }

    @Test
    fun prefersSiteLocalOverPublicAddress() {
        assertEquals(
            "10.0.2.15",
            NetworkAddressProvider.selectPreferredIPv4Address(
                listOf(ipv4("8.8.8.8"), ipv4("10.0.2.15")),
            ),
        )
    }

    @Test
    fun ignoresIpv6Addresses() {
        assertNull(
            NetworkAddressProvider.selectPreferredIPv4Address(
                listOf(ipv6("0:0:0:0:0:0:0:1"), ipv6("2606:4700:4700::1111")),
            ),
        )
    }

    @Test
    fun returnsNullWhenOnlyLoopbackOrEmpty() {
        assertNull(
            NetworkAddressProvider.selectPreferredIPv4Address(listOf(ipv4("127.0.0.1"))),
        )
        assertNull(NetworkAddressProvider.selectPreferredIPv4Address(emptyList()))
    }

    @Test
    fun fallsBackToNonSiteLocalUsableAddress() {
        assertEquals(
            "8.8.8.8",
            NetworkAddressProvider.selectPreferredIPv4Address(listOf(ipv4("8.8.8.8"))),
        )
    }
}
