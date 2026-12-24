package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Corner
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.example.sync.JudgeVote
import com.example.sync.LanRingSyncEngine
import com.example.sync.LanSyncProtocol
import com.example.sync.RingRole
import com.example.sync.RingSyncUiState
import com.example.sync.SyncConnectionState
import com.example.sync.SyncTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LanSyncViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        RingSyncUiState(
            selectedTransport = SyncTransport.LAN,
            lanLocalIp = LanSyncProtocol.getLocalIpv4Address(),
        ),
    )
    val uiState: StateFlow<RingSyncUiState> = _uiState.asStateFlow()

    private var consensusRequired: Int = 2
    private var lastSyncedSignature: String = ""
    private val handledVoteIds = mutableSetOf<String>()
    private val pendingVotesBuffer = mutableListOf<JudgeVote>()
    private val votesLock = Any()

    /** Callback wired by Root UI to apply confirmed judge consensus points onto MatchViewModel. */
    var onConsensusConfirmed: ((Corner, TechniqueType, String) -> Unit)? = null

    private val engine = LanRingSyncEngine(
        context = application,
        onHostMembersChanged = { members ->
            _uiState.update { it.copy(members = members) }
        },
        onHostVoteReceived = { incomingVote ->
            // Stamp with HOST arrival clock so phone clock skew never drops valid votes
            val hostVote = incomingVote.copy(clientEpochMs = System.currentTimeMillis())
            val snapshot = synchronized(votesLock) {
                pendingVotesBuffer.removeAll { (System.currentTimeMillis() - it.clientEpochMs) > 10_000L }
                pendingVotesBuffer.add(0, hostVote)
                pendingVotesBuffer.toList()
            }
            _uiState.update { it.copy(pendingVotes = snapshot) }
            evaluateJudgeConsensus(snapshot, triggerVoteId = hostVote.id)
        },
        onClientSessionUpdated = { session ->
            _uiState.update { it.copy(session = session, errorMessage = null) }
        },
        onClientVoteAck = { _, status ->
            _uiState.update { current ->
                val badge = when (status) {
                    "ACCEPTED" -> "SCORED ON HOST!"
                    "ROUND_NOT_ACTIVE" -> "NOT SCORED · Start or resume round on host"
                    "PENDING" -> {
                        val needed = (current.session?.consensusCount ?: 2L).toInt()
                        if (needed > 1) {
                            "RECEIVED BY HOST · Waiting for 2nd judge"
                        } else {
                            "RECEIVED BY HOST"
                        }
                    }
                    else -> current.lastJudgeTapSummary
                }
                current.copy(lastJudgeTapSummary = badge)
            }
        },
        onClientDisconnected = { reason ->
            _uiState.update {
                it.copy(
                    connection = SyncConnectionState.Idle,
                    session = null,
                    members = emptyList(),
                    pendingVotes = emptyList(),
                    errorMessage = reason,
                    statusMessage = null,
                )
            }
        },
        onDiscoveredRingsChanged = { rings ->
            _uiState.update { it.copy(discoveredLanRings = rings) }
        },
        onDiscoveryStatusChanged = { msg ->
            _uiState.update { it.copy(lanDiscoveryStatus = msg) }
        },
        onHostError = { msg ->
            _uiState.update { it.copy(errorMessage = msg) }
        },
    )

    fun refreshLocalIp() {
        val freshIp = LanSyncProtocol.getLocalIpv4Address()
        _uiState.update { current ->
            val conn = current.connection as? SyncConnectionState.Connected
            if (conn != null && conn.role == RingRole.HOST && conn.transport == SyncTransport.LAN) {
                val updatedEndpoint = if (!freshIp.isNullOrBlank()) {
                    "$freshIp:${current.lanPort}"
                } else {
                    "Port ${current.lanPort}"
                }
                current.copy(
                    lanLocalIp = freshIp,
                    connection = conn.copy(endpointAddress = updatedEndpoint),
                    statusMessage = if (!freshIp.isNullOrBlank()) {
                        "LAN Ring ${conn.ringCode} live at $updatedEndpoint"
                    } else {
                        "No Wi-Fi/Hotspot IP detected. Turn on Wi-Fi or Mobile Hotspot and tap Refresh IP."
                    },
                )
            } else {
                current.copy(lanLocalIp = freshIp)
            }
        }
    }

    fun startDiscovery() {
        refreshLocalIp()
        _uiState.update { it.copy(isDiscoveringLan = true, errorMessage = null) }
        engine.startDiscovery()
    }

    fun stopDiscovery() {
        engine.stopDiscovery()
        _uiState.update { it.copy(isDiscoveringLan = false) }
    }

    fun hostLanRing(matchState: MatchUiState, requiredConsensus: Int = 2) {
        stopDiscovery()
        consensusRequired = if (requiredConsensus == 1) 1 else 2
        val ringCode = LanSyncProtocol.generateRingCode()
        _uiState.update {
            it.copy(
                busy = true,
                errorMessage = null,
                statusMessage = "Starting LAN ring server...",
            )
        }
        viewModelScope.launch {
            val result = engine.startHost(ringCode) { hostId, memberIds ->
                LanSyncProtocol.buildSessionFromMatch(
                    ringCode = ringCode,
                    hostId = hostId,
                    matchState = matchState,
                    consensusCount = consensusRequired,
                    memberIds = memberIds,
                    eventTextOverride = "LAN Ring $ringCode opened",
                )
            }
            result.onSuccess { info ->
                handledVoteIds.clear()
                synchronized(votesLock) { pendingVotesBuffer.clear() }
                lastSyncedSignature = ""
                val initialSession = LanSyncProtocol.buildSessionFromMatch(
                    ringCode = info.ringCode,
                    hostId = info.hostId,
                    matchState = matchState,
                    consensusCount = consensusRequired,
                    memberIds = listOf(info.hostId),
                    eventTextOverride = "LAN Ring ${info.ringCode} opened",
                )
                val endpoint = if (!info.localIp.isNullOrBlank()) "${info.localIp}:${info.port}" else "Port ${info.port}"
                _uiState.update {
                    it.copy(
                        busy = false,
                        lanLocalIp = info.localIp,
                        lanPort = info.port,
                        session = initialSession,
                        pendingVotes = emptyList(),
                        lastConsensusBanner = null,
                        connection = SyncConnectionState.Connected(
                            ringCode = info.ringCode,
                            role = RingRole.HOST,
                            label = "Center Host (LAN)",
                            seatNumber = 0,
                            hostUid = info.hostId,
                            transport = SyncTransport.LAN,
                            endpointAddress = endpoint,
                        ),
                        statusMessage = if (!info.localIp.isNullOrBlank()) {
                            "LAN Ring ${info.ringCode} live at $endpoint"
                        } else {
                            "No Wi-Fi/Hotspot IP detected yet. Turn on Wi-Fi or Mobile Hotspot, then tap Refresh IP."
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        errorMessage = err.localizedMessage ?: "Failed to start LAN host.",
                    )
                }
            }
        }
    }

    fun joinLanRing(
        hostIp: String,
        port: Int,
        ringCode: String,
        role: RingRole,
        seatNumber: Int,
        label: String,
    ) {
        stopDiscovery()
        val cleanCode = ringCode.trim().uppercase()
        val cleanIp = hostIp.trim()
        val safeLabel = label.ifBlank {
            if (role == RingRole.JUDGE) "Judge $seatNumber" else "Coach Display"
        }
        _uiState.update {
            it.copy(
                busy = true,
                errorMessage = null,
                statusMessage = "Connecting to $cleanIp:$port...",
            )
        }
        viewModelScope.launch {
            val result = engine.connectAsClient(
                hostIp = cleanIp,
                port = port,
                ringCode = cleanCode,
                role = role,
                seatNumber = seatNumber,
                label = safeLabel,
            )
            result.onSuccess { session ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        session = session,
                        lastJudgeTapSummary = null,
                        connection = SyncConnectionState.Connected(
                            ringCode = cleanCode,
                            role = role,
                            label = safeLabel,
                            seatNumber = seatNumber,
                            hostUid = session.hostUid,
                            transport = SyncTransport.LAN,
                            endpointAddress = "$cleanIp:$port",
                        ),
                        statusMessage = "Synced to LAN Ring $cleanCode",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        errorMessage = err.localizedMessage ?: "Failed to connect over LAN.",
                    )
                }
            }
        }
    }

    fun setConsensusMode(required: Int, currentMatchState: MatchUiState? = null) {
        consensusRequired = if (required == 1) 1 else 2
        val conn = _uiState.value.connection as? SyncConnectionState.Connected
        val updatedSession = _uiState.value.session?.copy(consensusCount = consensusRequired.toLong())
        _uiState.update {
            it.copy(
                session = updatedSession ?: it.session,
                statusMessage = if (consensusRequired == 1) {
                    "Direct mode: 1 judge tap awards points"
                } else {
                    "Official WT mode: 2-of-3 judges confirm points"
                },
            )
        }
        if (conn?.role == RingRole.HOST) {
            lastSyncedSignature = ""
            if (currentMatchState != null) {
                syncMatchStateFromHost(currentMatchState)
            } else if (updatedSession != null) {
                engine.broadcastHostState(updatedSession)
            }
        }
    }

    fun syncMatchStateFromHost(matchState: MatchUiState) {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected ?: return
        if (conn.role != RingRole.HOST) return

        // Over LAN we can broadcast smoothly (every 200ms in final 10s, every 500ms normally)
        val bucketedClock = if (matchState.remainingMillis in 1L..10_000L) {
            matchState.remainingMillis / 200L
        } else {
            matchState.remainingMillis / 500L
        }
        val signature = listOf(
            matchState.chungName,
            matchState.hongName,
            matchState.division,
            matchState.chung.score,
            matchState.hong.score,
            matchState.chung.gamJeoms,
            matchState.hong.gamJeoms,
            matchState.chungRoundWins,
            matchState.hongRoundWins,
            matchState.currentRound,
            bucketedClock,
            matchState.phase::class.simpleName,
            matchState.currentEventLog?.id ?: 0L,
            consensusRequired,
        ).joinToString("|")

        if (signature == lastSyncedSignature) return
        lastSyncedSignature = signature

        val session = LanSyncProtocol.buildSessionFromMatch(
            ringCode = conn.ringCode,
            hostId = conn.hostUid,
            matchState = matchState,
            consensusCount = consensusRequired,
            memberIds = _uiState.value.members.map { it.memberUid },
        )
        _uiState.update { it.copy(session = session) }
        engine.broadcastHostState(session)
    }

    fun submitJudgeTap(corner: Corner, technique: TechniqueType) {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected ?: return
        if (conn.role != RingRole.JUDGE) return
        val session = _uiState.value.session ?: return

        val shortBadge = "SENT (LAN): ${corner.label} +${ptsForSession(technique, session.spinningHeadPoints)} ${technique.shortLabel.uppercase()}"
        _uiState.update { it.copy(lastJudgeTapSummary = shortBadge, errorMessage = null) }

        viewModelScope.launch {
            engine.sendClientVote(
                judgeLabel = "J${conn.seatNumber}",
                corner = corner,
                technique = technique,
                roundNumber = session.currentRound.toInt(),
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "LAN vote failed.") }
            }
        }
    }

    fun disconnectLanRing() {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected
        if (conn?.role == RingRole.HOST) {
            engine.stopHost()
        } else {
            engine.disconnectClient(notifyListener = false)
        }
        handledVoteIds.clear()
        synchronized(votesLock) { pendingVotesBuffer.clear() }
        lastSyncedSignature = ""
        _uiState.update {
            RingSyncUiState(
                selectedTransport = SyncTransport.LAN,
                lanLocalIp = LanSyncProtocol.getLocalIpv4Address(),
                statusMessage = "Disconnected from LAN ring",
            )
        }
    }

    private fun evaluateJudgeConsensus(votes: List<JudgeVote>, triggerVoteId: String): String {
        val nowMs = System.currentTimeMillis()
        val windowMs = 2_000L
        var triggerStatus = "PENDING"

        val freshVotes = votes.filter {
            it.id.isNotBlank() &&
                it.id !in handledVoteIds &&
                (nowMs - it.clientEpochMs) <= 8_000L
        }
        if (freshVotes.isEmpty()) return triggerStatus

        val grouped = freshVotes.groupBy { Triple(it.corner, it.technique, it.roundNumber) }
        for ((key, group) in grouped) {
            val (cornerName, techName, _) = key
            val distinctJudges = group.distinctBy { it.judgeUid }
            val minTime = distinctJudges.minOf { it.clientEpochMs }
            val maxTime = distinctJudges.maxOf { it.clientEpochMs }
            val withinWindow = (maxTime - minTime) <= windowMs

            if (distinctJudges.size >= consensusRequired && withinWindow) {
                val corner = enumValues<Corner>().firstOrNull { it.name == cornerName } ?: continue
                val tech = enumValues<TechniqueType>().firstOrNull { it.name == techName } ?: continue

                val matchingVotes = distinctJudges.take(consensusRequired)
                val currentPhase = _uiState.value.session?.phase ?: "READY"
                val phaseAcceptsScore = currentPhase !in setOf("ROUND_ENDED", "MATCH_FINISHED", "RESTING", "TIEBREAKER")
                val ackStatus = if (phaseAcceptsScore) "ACCEPTED" else "ROUND_NOT_ACTIVE"

                matchingVotes.forEach { vote ->
                    handledVoteIds.add(vote.id)
                    if (vote.id == triggerVoteId) {
                        triggerStatus = ackStatus
                    } else {
                        engine.sendVoteStatusToClient(vote.judgeUid, vote.id, ackStatus)
                    }
                }

                val remaining = synchronized(votesLock) {
                    val acceptedIds = matchingVotes.map { it.id }.toSet()
                    pendingVotesBuffer.removeAll { it.id in acceptedIds }
                    pendingVotesBuffer.toList()
                }

                val judgesLabel = matchingVotes.joinToString("+") { it.judgeLabel }
                if (phaseAcceptsScore) {
                    val summary = "CONFIRMED ($judgesLabel): ${corner.label} ${tech.shortLabel.uppercase()}"
                    _uiState.update {
                        it.copy(
                            pendingVotes = remaining,
                            lastConsensusBanner = summary,
                            errorMessage = null,
                        )
                    }
                    // Dispatch scoring onto the main thread so MatchViewModel/feedback stay thread-safe
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        onConsensusConfirmed?.invoke(corner, tech, summary)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            pendingVotes = remaining,
                            errorMessage = "Judge vote received ($judgesLabel), but round is not active ($currentPhase). Start next round to score.",
                        )
                    }
                }
            }
        }
        return triggerStatus
    }

    private fun ptsForSession(tech: TechniqueType, spinHeadPts: Long): Int = when (tech) {
        TechniqueType.PUNCH -> 1
        TechniqueType.TRUNK_KICK -> 2
        TechniqueType.HEAD_KICK -> 3
        TechniqueType.SPIN_TRUNK -> 4
        TechniqueType.SPIN_HEAD -> spinHeadPts.toInt()
    }

    override fun onCleared() {
        engine.shutdown()
        super.onCleared()
    }
}
