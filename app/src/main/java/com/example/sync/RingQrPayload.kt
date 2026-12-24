package com.example.sync

data class ParsedRingQr(
    val transport: SyncTransport?,
    val ringCode: String,
    val hostIp: String? = null,
    val port: Int? = null,
)

object RingQrPayload {
    private const val SCHEME_PREFIX = "tkdscore://"

    fun encodeLan(ringCode: String, hostIp: String?, port: Int): String {
        val code = ringCode.trim().uppercase()
        val ip = hostIp?.trim().orEmpty()
        return buildString {
            append(SCHEME_PREFIX)
            append("lan?code=")
            append(code)
            if (ip.isNotBlank()) {
                append("&ip=")
                append(ip)
            }
            if (port in 1..65535) {
                append("&port=")
                append(port)
            }
        }
    }

    fun encodeCloud(ringCode: String): String {
        val code = ringCode.trim().uppercase()
        return "${SCHEME_PREFIX}cloud?code=$code"
    }

    /**
     * Parses a scanned QR string from either:
     * - `tkdscore://lan?code=K7M2P9&ip=192.168.1.24&port=49217`
     * - `tkdscore://cloud?code=K7M2P9`
     * - Plain 6-character Ring Code `K7M2P9`
     */
    fun parse(raw: String): ParsedRingQr? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith(SCHEME_PREFIX, ignoreCase = true)) {
            val remainder = trimmed.substring(SCHEME_PREFIX.length)
            val hostPart = remainder.substringBefore('?').lowercase()
            val queryPart = remainder.substringAfter('?', missingDelimiterValue = "")
            val params = queryPart.split('&')
                .mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else pair.substring(0, idx).lowercase() to pair.substring(idx + 1).trim()
                }
                .toMap()

            val code = params["code"]?.uppercase().orEmpty()
            if (!LanSyncProtocol.isValidRingCode(code)) return null

            val transport = when (hostPart) {
                "lan" -> SyncTransport.LAN
                "cloud" -> SyncTransport.CLOUD
                else -> null
            }
            val ip = params["ip"]?.takeIf { it.isNotBlank() && isPlausibleIpv4(it) }
            val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..65535 }
            return ParsedRingQr(
                transport = transport,
                ringCode = code,
                hostIp = ip,
                port = port,
            )
        }

        val upperCode = trimmed.uppercase().filter { it.isLetterOrDigit() }
        if (upperCode.length == 6 && LanSyncProtocol.isValidRingCode(upperCode)) {
            return ParsedRingQr(
                transport = null,
                ringCode = upperCode,
            )
        }
        return null
    }

    private fun isPlausibleIpv4(value: String): Boolean {
        val parts = value.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val num = part.toIntOrNull()
            num != null && num in 0..255
        }
    }
}
