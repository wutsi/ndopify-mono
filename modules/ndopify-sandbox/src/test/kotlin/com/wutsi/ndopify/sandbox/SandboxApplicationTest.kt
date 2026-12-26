package com.wutsi.ndopify.sandbox

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.springframework.beans.factory.annotation.Value
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SandboxApplicationTest : SandboxTest() {
    @Value("\${server.address}")
    private lateinit var address: String

    @Test
    fun `AC6 - listens on the loopback interface only`() {
        assertEquals("127.0.0.1", address)
        Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 1000) }

        // A LAN address: a point-to-point (VPN) interface may route the connect back through a local proxy.
        val external = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint && !it.isVirtual }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address }
        assumeTrue(external != null, "No non-loopback interface on this machine")
        assertFailsWith<ConnectException> {
            Socket().use { it.connect(InetSocketAddress(external, port), 1000) }
        }
    }
}
