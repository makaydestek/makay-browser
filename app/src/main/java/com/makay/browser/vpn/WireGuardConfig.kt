package com.makay.browser.vpn

/**
 * WireGuard .conf ayrıştırıcı.
 * GoodbyeDPI (Windows/WinDivert) Android'de çalışmaz; Android'de standart yöntem WireGuard'tır.
 * @see https://github.com/cagritaskn/GoodbyeDPI-Turkey/tree/release-0.2.3rc3-turkey
 */
data class WireGuardConfig(
    val interfaceAddress: String = "",
    val privateKey: String = "",
    val dns: String = "1.1.1.1",
    val mtu: Int = 1420,
    val peerPublicKey: String = "",
    val endpoint: String = "",
    val allowedIps: String = "0.0.0.0/0",
    val persistentKeepalive: Int = 25,
    val raw: String = ""
) {
    val isValid: Boolean
        get() = privateKey.isNotBlank() && peerPublicKey.isNotBlank() && endpoint.isNotBlank()

    fun toConf(): String = buildString {
        appendLine("[Interface]")
        if (privateKey.isNotBlank()) appendLine("PrivateKey = $privateKey")
        if (interfaceAddress.isNotBlank()) appendLine("Address = $interfaceAddress")
        if (dns.isNotBlank()) appendLine("DNS = $dns")
        appendLine("MTU = $mtu")
        appendLine()
        appendLine("[Peer]")
        if (peerPublicKey.isNotBlank()) appendLine("PublicKey = $peerPublicKey")
        if (allowedIps.isNotBlank()) appendLine("AllowedIPs = $allowedIps")
        if (endpoint.isNotBlank()) appendLine("Endpoint = $endpoint")
        if (persistentKeepalive > 0) appendLine("PersistentKeepalive = $persistentKeepalive")
    }

    companion object {
        fun parse(text: String): WireGuardConfig {
            var address = ""
            var privateKey = ""
            var dns = "1.1.1.1"
            var mtu = 1420
            var pub = ""
            var endpoint = ""
            var allowed = "0.0.0.0/0"
            var keepalive = 25
            var section = ""
            text.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) return@forEach
                when {
                    line.equals("[Interface]", true) -> section = "interface"
                    line.equals("[Peer]", true) -> section = "peer"
                    "=" in line -> {
                        val key = line.substringBefore("=").trim()
                        val value = line.substringAfter("=").trim()
                        when (section) {
                            "interface" -> when (key.lowercase()) {
                                "privatekey" -> privateKey = value
                                "address" -> address = value
                                "dns" -> dns = value
                                "mtu" -> mtu = value.toIntOrNull() ?: 1420
                            }
                            "peer" -> when (key.lowercase()) {
                                "publickey" -> pub = value
                                "endpoint" -> endpoint = value
                                "allowedips" -> allowed = value
                                "persistentkeepalive" -> keepalive = value.toIntOrNull() ?: 25
                            }
                        }
                    }
                }
            }
            return WireGuardConfig(
                interfaceAddress = address,
                privateKey = privateKey,
                dns = dns,
                mtu = mtu,
                peerPublicKey = pub,
                endpoint = endpoint,
                allowedIps = allowed,
                persistentKeepalive = keepalive,
                raw = text.trim()
            )
        }
    }
}
