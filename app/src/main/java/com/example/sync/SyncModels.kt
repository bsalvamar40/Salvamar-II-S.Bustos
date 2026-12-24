package com.example.sync

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RingRole(val label: String) {
    HOST("HOST"),
    JUDGE("JUDGE"),
    DISPLAY("DISPLAY"),
}

@Keep
@IgnoreExtraProperties
data class RingSession(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val memberUids: List<String> = emptyList(),
    val chungName: String = "CHUNG",
    val hongName: String = "HONG",
    val division: String = "Senior Sparring",
    val chungScore: Long = 0L,
    val hongScore: Long = 0L,
    val chungGamJeoms: Long = 0L,
    val hongGamJeoms: Long = 0L,
    val chungRoundWins: Long = 0L,
    val hongRoundWins: Long = 0L,
    val currentRound: Long = 1L,
    val remainingMillis: Long = 120_000L,
    val pointGap: Long = 15L,
    val spinningHeadPoints: Long = 6L,
    val consensusCount: Long = 2L,
    val phase: String = "READY",
    val status: String = "ACTIVE",
    val lastEventText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RingMember(
    @DocumentId val id: String = "",
    val memberUid: String = "",
    val hostUid: String = "",
    val displayLabel: String = "",
    val role: String = "JUDGE",
    val seatNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class JudgeVote(
    @DocumentId val id: String = "",
    val judgeUid: String = "",
    val hostUid: String = "",
    val judgeLabel: String = "",
    val corner: String = "CHUNG",
    val technique: String = "TRUNK_KICK",
    val roundNumber: Long = 1L,
    val clientEpochMs: Long = 0L,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class SyncTransport(val label: String) {
    CLOUD("CLOUD"),
    LAN("LAN"),
}

data class DiscoveredLanRing(
    val serviceName: String,
    val ringCode: String,
    val hostIp: String,
    val port: Int,
)

sealed interface SyncConnectionState {
    data object Idle : SyncConnectionState
    data object Connecting : SyncConnectionState
    data class Connected(
        val ringCode: String,
        val role: RingRole,
        val label: String,
        val seatNumber: Int,
        val hostUid: String,
        val transport: SyncTransport = SyncTransport.CLOUD,
        val endpointAddress: String? = null,
    ) : SyncConnectionState
    data class Error(val message: String) : SyncConnectionState
}

data class RingSyncUiState(
    val selectedTransport: SyncTransport = SyncTransport.LAN,
    val connection: SyncConnectionState = SyncConnectionState.Idle,
    val session: RingSession? = null,
    val members: List<RingMember> = emptyList(),
    val pendingVotes: List<JudgeVote> = emptyList(),
    val discoveredLanRings: List<DiscoveredLanRing> = emptyList(),
    val isDiscoveringLan: Boolean = false,
    val lanLocalIp: String? = null,
    val lanPort: Int = 49217,
    val lanDiscoveryStatus: String? = null,
    val lastJudgeTapSummary: String? = null,
    val lastConsensusBanner: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val busy: Boolean = false,
) {
    val activeRingCode: String?
        get() = (connection as? SyncConnectionState.Connected)?.ringCode

    val activeRole: RingRole?
        get() = (connection as? SyncConnectionState.Connected)?.role

    val activeTransport: SyncTransport?
        get() = (connection as? SyncConnectionState.Connected)?.transport

    val judgeCount: Int
        get() = members.count { it.role == RingRole.JUDGE.label }
}
