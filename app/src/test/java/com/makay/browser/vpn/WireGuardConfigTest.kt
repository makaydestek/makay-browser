package com.makay.browser.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WireGuardConfigTest {

    private val sample = """
        [Interface]
        PrivateKey = AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAEE=
        Address = 10.0.0.2/32
        DNS = 1.1.1.1

        [Peer]
        PublicKey = BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBE=
        Endpoint = vpn.example.com:51820
        AllowedIPs = 0.0.0.0/0
        PersistentKeepalive = 25
    """.trimIndent()

    @Test
    fun parse_validConfig() {
        val cfg = WireGuardConfig.parse(sample)
        assertTrue(cfg.isValid)
        assertEquals("10.0.0.2/32", cfg.interfaceAddress)
        assertEquals("vpn.example.com:51820", cfg.endpoint)
        assertTrue(cfg.toConf().contains("PrivateKey ="))
        assertTrue(cfg.toConf().contains("Endpoint = vpn.example.com:51820"))
    }

    @Test
    fun parse_invalidWithoutKeys() {
        val cfg = WireGuardConfig.parse("[Interface]\nAddress = 10.0.0.2/32\n")
        assertFalse(cfg.isValid)
    }
}
