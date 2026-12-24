package com.example.sync

import com.example.model.Corner
import com.example.model.MatchPhase
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.SecureRandom

object LanSyncProtocol {
    const val DEFAULT_PORT = 49217
    const val DEFAULT_BEACON_PORT = 49218
    const val BEACON_INTERVAL_MS = 1500L
    const val BEACON_STALE_MS = 6500L
    const val NSD_SERVICE_TYPE = "_tkdscore._tcp."
    const val NSD_NAME_PREFIX = "TKDRING-"
    const val MAX_CLIENTS = 10
    const val MAX_LINE_BYTES = 4096
    const val CONNECT_TIMEOUT_MS = 5000

    private val EXCLUDED_INTERFACE_PREFIXES = listOf(
        "rmnet", "ccmni", "pdp", "tun", "ppp", "dummy",
        "v4-", "ipsec", "lo", "clat", "sit", "ip6", "bond",
    )

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateRingCode(): String = buildString(6) {
        repeat(6) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) }
    }

    fun isValidRingCode(code: String): Boolean =
        code.length == 6 && code.matches(Regex("^[A-Z0-9]{6}$"))

    fun phaseCode(phase: MatchPhase): String = when (phase) {
        MatchPhase.Ready -> "READY"
        MatchPhase.Running -> "RUNNING"
        MatchPhase.Paused -> "PAUSED"
        is MatchPhase.Resting -> "RESTING"
        is MatchPhase.RoundEnded -> "ROUND_ENDED"
        is MatchPhase.TiebreakerRequired -> "TIEBREAKER"
        is MatchPhase.MatchFinished -> "MATCH_FINISHED"
    }

    fun sanitizeText(raw: String?, fallback: String, maxLen: Int): String =
        raw?.trim()?.ifBlank { fallback }?.take(maxLen) ?: fallback

    fun buildSessionFromMatch(
        ringCode: String,
        hostId: String,
        matchState: MatchUiState,
        consensusCount: Int,
        memberIds: List<String>,
        eventTextOverride: String? = null,
    ): RingSession = RingSession(
        id = ringCode,
        hostUid = hostId,
        memberUids = memberIds.take(MAX_CLIENTS),
        chungName = sanitizeText(matchState.chungName, "CHUNG", 40),
        hongName = sanitizeText(matchState.hongName, "HONG", 40),
        division = sanitizeText(matchState.division, "Senior Sparring", 60),
        chungScore = matchState.chung.score.toLong().coerceIn(0L, 200L),
        hongScore = matchState.hong.score.toLong().coerceIn(0L, 200L),
        chungGamJeoms = matchState.chung.gamJeoms.toLong().coerceIn(0L, 20L),
        hongGamJeoms = matchState.hong.gamJeoms.toLong().coerceIn(0L, 20L),
        chungRoundWins = matchState.chungRoundWins.toLong().coerceIn(0L, 5L),
        hongRoundWins = matchState.hongRoundWins.toLong().coerceIn(0L, 5L),
        currentRound = matchState.currentRound.toLong().coerceIn(1L, 5L),
        remainingMillis = matchState.remainingMillis.coerceIn(0L, 600_000L),
        pointGap = matchState.rules.pointGap.toLong().coerceIn(0L, 50L),
        spinningHeadPoints = if (matchState.rules.spinningHeadPoints == 5) 5L else 6L,
        consensusCount = if (consensusCount == 1) 1L else 2L,
        phase = phaseCode(matchState.phase),
        status = "ACTIVE",
        lastEventText = sanitizeText(
            eventTextOverride ?: matchState.currentEventLog?.description ?: matchState.statusBanner ?: "LAN Live",
            "LAN Live",
            160,
        ),
    )

    fun sessionToJson(session: RingSession): JSONObject = JSONObject().apply {
        put("id", session.id)
        put("hostUid", session.hostUid)
        put("chungName", session.chungName)
        put("hongName", session.hongName)
        put("division", session.division)
        put("chungScore", session.chungScore)
        put("hongScore", session.hongScore)
        put("chungGamJeoms", session.chungGamJeoms)
        put("hongGamJeoms", session.hongGamJeoms)
        put("chungRoundWins", session.chungRoundWins)
        put("hongRoundWins", session.hongRoundWins)
        put("currentRound", session.currentRound)
        put("remainingMillis", session.remainingMillis)
        put("pointGap", session.pointGap)
        put("spinningHeadPoints", session.spinningHeadPoints)
        put("consensusCount", session.consensusCount)
        put("phase", session.phase)
        put("status", session.status)
        put("lastEventText", session.lastEventText)
        put("memberCount", session.memberUids.size)
    }

    fun sessionFromJson(json: JSONObject): RingSession = RingSession(
        id = json.optString("id", ""),
        hostUid = json.optString("hostUid", "lan_host"),
        chungName = sanitizeText(json.optString("chungName"), "CHUNG", 40),
        hongName = sanitizeText(json.optString("hongName"), "HONG", 40),
        division = sanitizeText(json.optString("division"), "Senior Sparring", 60),
        chungScore = json.optLong("chungScore", 0L).coerceIn(0L, 200L),
        hongScore = json.optLong("hongScore", 0L).coerceIn(0L, 200L),
        chungGamJeoms = json.optLong("chungGamJeoms", 0L).coerceIn(0L, 20L),
        hongGamJeoms = json.optLong("hongGamJeoms", 0L).coerceIn(0L, 20L),
        chungRoundWins = json.optLong("chungRoundWins", 0L).coerceIn(0L, 5L),
        hongRoundWins = json.optLong("hongRoundWins", 0L).coerceIn(0L, 5L),
        currentRound = json.optLong("currentRound", 1L).coerceIn(1L, 5L),
        remainingMillis = json.optLong("remainingMillis", 120_000L).coerceIn(0L, 600_000L),
        pointGap = json.optLong("pointGap", 15L).coerceIn(0L, 50L),
        spinningHeadPoints = if (json.optLong("spinningHeadPoints", 6L) == 5L) 5L else 6L,
        consensusCount = if (json.optLong("consensusCount", 2L) == 1L) 1L else 2L,
        phase = sanitizeText(json.optString("phase"), "READY", 24),
        status = sanitizeText(json.optString("status"), "ACTIVE", 16),
        lastEventText = sanitizeText(json.optString("lastEventText"), "", 160),
    )

    fun encodeHello(
        ringCode: String,
        clientId: String,
        role: RingRole,
        seatNumber: Int,
        label: String,
    ): String = JSONObject().apply {
        put("type", "HELLO")
        put("ringCode", ringCode.trim().uppercase())
        put("clientId", sanitizeText(clientId, "client", 64))
        put("role", if (role == RingRole.JUDGE) RingRole.JUDGE.label else RingRole.DISPLAY.label)
        put("seatNumber", seatNumber.coerceIn(0, 4))
        put("label", sanitizeText(label, if (role == RingRole.JUDGE) "Judge $seatNumber" else "Coach Display", 40))
    }.toString()

    fun encodeVote(
        voteId: String,
        judgeLabel: String,
        corner: Corner,
        technique: TechniqueType,
        roundNumber: Int,
        clientEpochMs: Long,
    ): String = JSONObject().apply {
        put("type", "VOTE")
        put("voteId", voteId)
        put("judgeLabel", sanitizeText(judgeLabel, "J1", 30))
        put("corner", corner.name)
        put("technique", technique.name)
        put("roundNumber", roundNumber.coerceIn(1, 5))
        put("clientEpochMs", clientEpochMs)
    }.toString()

    fun encodeWelcome(session: RingSession): String = JSONObject().apply {
        put("type", "WELCOME")
        put("session", sessionToJson(session))
    }.toString()

    fun encodeState(session: RingSession): String = JSONObject().apply {
        put("type", "STATE")
        put("session", sessionToJson(session))
    }.toString()

    fun encodeVoteAck(voteId: String, status: String): String = JSONObject().apply {
        put("type", "VOTE_ACK")
        put("voteId", voteId)
        put("status", status)
    }.toString()

    fun encodeError(message: String): String = JSONObject().apply {
        put("type", "ERROR")
        put("message", sanitizeText(message, "Connection error", 160))
    }.toString()

    fun encodeClosed(): String = JSONObject().apply {
        put("type", "CLOSED")
    }.toString()

    fun encodeBye(): String = JSONObject().apply {
        put("type", "BYE")
    }.toString()

    fun encodeBeacon(ringCode: String, port: Int, hostIp: String? = null): String = JSONObject().apply {
        put("type", "TKDRING_BEACON")
        put("ringCode", ringCode.trim().uppercase())
        put("port", port)
        if (!hostIp.isNullOrBlank()) {
            put("ip", hostIp.trim())
        }
    }.toString()

    fun parseBeacon(raw: String, senderIp: String?): DiscoveredLanRing? {
        return try {
            val json = JSONObject(raw.trim())
            if (json.optString("type") != "TKDRING_BEACON") return null
            val ringCode = json.optString("ringCode").trim().uppercase()
            if (!isValidRingCode(ringCode)) return null
            val port = json.optInt("port", -1)
            if (port !in 1..65535) return null
            val advertisedIp = json.optString("ip").trim().takeIf { isValidIpv4(it) }
            val fallbackSenderIp = senderIp?.trim()?.takeIf { isValidIpv4(it) }
            val resolvedIp = advertisedIp ?: fallbackSenderIp ?: return null
            DiscoveredLanRing(
                serviceName = "$NSD_NAME_PREFIX$ringCode",
                ringCode = ringCode,
                hostIp = resolvedIp,
                port = port,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.all(Char::isDigit) && (part.toIntOrNull() ?: -1) in 0..255
        }
    }

    fun isMatchingServiceType(serviceType: String?): Boolean {
        return serviceType?.contains("_tkdscore._tcp", ignoreCase = true) == true
    }

    fun extractRingCodeFromServiceName(serviceName: String): String? {
        val upper = serviceName.uppercase()
        if (!upper.startsWith(NSD_NAME_PREFIX)) return null
        val rest = upper.removePrefix(NSD_NAME_PREFIX)
        val candidate = rest.take(6)
        return candidate.takeIf { isValidRingCode(it) }
    }

    fun isExcludedInterfaceName(ifaceName: String): Boolean {
        val lower = ifaceName.lowercase()
        return EXCLUDED_INTERFACE_PREFIXES.any { lower.startsWith(it) }
    }

    private fun interfacePriority(ifaceName: String, addr: Inet4Address): Int {
        val lower = ifaceName.lowercase()
        return when {
            lower.startsWith("ap") || lower.startsWith("swlan") || lower.startsWith("softap") -> 1
            lower.startsWith("wlan") -> 2
            lower.startsWith("eth") || lower.startsWith("rndis") || lower.startsWith("tether") -> 3
            addr.isSiteLocalAddress -> 4
            else -> 5
        }
    }

    /**
     * Returns all reachable local LAN / Hotspot IPv4 addresses sorted by priority,
     * filtering out cellular data, VPN tunnels, loopback, and link-local addresses.
     */
    fun getAllLocalIpv4Addresses(): List<String> {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            val candidates = mutableListOf<Pair<Int, String>>()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isPointToPoint) continue
                val ifaceName = iface.name ?: continue
                if (isExcludedInterfaceName(ifaceName)) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (isValidIpv4(ip)) {
                            candidates.add(interfacePriority(ifaceName, addr) to ip)
                        }
                    }
                }
            }
            candidates.sortedBy { it.first }.map { it.second }.distinct()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Reads the best local LAN / Hotspot IPv4 address (e.g., 192.168.x.x, 10.x.x.x, 172.16-31.x.x)
     * without requiring location permissions or external internet access.
     */
    fun getLocalIpv4Address(): String? = getAllLocalIpv4Addresses().firstOrNull()

    /**
     * Computes subnet broadcast destinations (plus global 255.255.255.255) for UDP discovery beacons.
     */
    fun getSubnetBroadcastAddresses(): List<InetAddress> {
        val result = linkedSetOf<InetAddress>()
        runCatching { result.add(InetAddress.getByName("255.255.255.255")) }
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return result.toList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isPointToPoint) continue
                val ifaceName = iface.name ?: continue
                if (isExcludedInterfaceName(ifaceName)) continue
                iface.interfaceAddresses.forEach { ifAddr ->
                    val broadcast = ifAddr.broadcast
                    if (broadcast is Inet4Address && !broadcast.isLoopbackAddress) {
                        result.add(broadcast)
                    }
                }
            }
        } catch (_: Exception) {
            // Fall back to global broadcast address already added
        }
        return result.toList()
    }
}
