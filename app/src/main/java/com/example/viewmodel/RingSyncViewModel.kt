package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Corner
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.example.sync.JudgeVote
import com.example.sync.RingRole
import com.example.sync.RingSyncRepository
import com.example.sync.RingSyncUiState
import com.example.sync.SyncConnectionState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RingSyncViewModel(
    private val currentUserId: String,
    private val repository: RingSyncRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RingSyncUiState())
    val uiState: StateFlow<RingSyncUiState> = _uiState.asStateFlow()

    private var ringObserverJob: Job? = null
    private var membersObserverJob: Job? = null
    private var votesObserverJob: Job? = null

    private var consensusRequired: Int = 2
    private var lastSyncedSignature: String = ""
    private val handledVoteIds = mutableSetOf<String>()
    private val voteFirstSeenHostMs = mutableMapOf<String, Long>()

    /** Callback wired by Root UI to apply confirmed judge consensus points onto MatchViewModel. */
    var onConsensusConfirmed: ((Corner, TechniqueType, String) -> Unit)? = null

    fun createAndHostRing(matchState: MatchUiState, requiredConsensus: Int = 2) {
        consensusRequired = requiredConsensus
        _uiState.update { it.copy(busy = true, errorMessage = null, statusMessage = "Opening ring...") }
        viewModelScope.launch {
            val result = repository.createRingSession(matchState, requiredConsensus)
            result.onSuccess { ringCode ->
                handledVoteIds.clear()
                _uiState.update {
                    it.copy(
                        busy = false,
                        connection = SyncConnectionState.Connected(
                            ringCode = ringCode,
                            role = RingRole.HOST,
                            label = "Center Host",
                            seatNumber = 0,
                            hostUid = currentUserId,
                        ),
                        statusMessage = "Ring $ringCode live · Share code with judges",
                    )
                }
                startObservingRing(ringCode, isHost = true, hostUid = currentUserId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        errorMessage = err.localizedMessage ?: "Failed to create ring.",
                    )
                }
            }
        }
    }

    fun joinRing(
        ringCode: String,
        role: RingRole,
        seatNumber: Int,
        label: String,
    ) {
        val normalized = ringCode.trim().uppercase()
        _uiState.update { it.copy(busy = true, errorMessage = null, statusMessage = "Joining $normalized...") }
        viewModelScope.launch {
            val result = repository.joinRingSession(normalized, role, seatNumber, label)
            result.onSuccess { session ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        connection = SyncConnectionState.Connected(
                            ringCode = normalized,
                            role = role,
                            label = label.ifBlank { if (role == RingRole.JUDGE) "Judge $seatNumber" else "Display" },
                            seatNumber = seatNumber,
                            hostUid = session.hostUid,
                        ),
                        session = session,
                        statusMessage = "Synced to Ring $normalized",
                    )
                }
                startObservingRing(normalized, isHost = false, hostUid = session.hostUid)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busy = false,
                        errorMessage = err.localizedMessage ?: "Failed to join ring.",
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
        if (conn?.role == RingRole.HOST && currentMatchState != null) {
            lastSyncedSignature = ""
            syncMatchStateFromHost(currentMatchState)
        }
    }

    fun syncMatchStateFromHost(matchState: MatchUiState) {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected ?: return
        if (conn.role != RingRole.HOST) return

        // Throttle high-frequency clock ticks to whole seconds (or tenths when <= 10s!)
        val bucketedClock = if (matchState.remainingMillis in 1L..10_000L) {
            (matchState.remainingMillis / 500L)
        } else {
            (matchState.remainingMillis / 1_000L)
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

        viewModelScope.launch {
            repository.pushMatchState(conn.ringCode, matchState, consensusRequired)
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = "Sync update failed: ${err.localizedMessage}") }
                }
        }
    }

    fun submitJudgeTap(corner: Corner, technique: TechniqueType) {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected ?: return
        if (conn.role != RingRole.JUDGE) return
        val session = _uiState.value.session ?: return

        val shortBadge = "SENT: ${corner.label} +${ptsForSession(technique, session.spinningHeadPoints)} ${technique.shortLabel.uppercase()}"
        _uiState.update { it.copy(lastJudgeTapSummary = shortBadge, errorMessage = null) }

        viewModelScope.launch {
            repository.submitJudgeVote(
                ringCode = conn.ringCode,
                hostUid = conn.hostUid,
                judgeLabel = "J${conn.seatNumber}",
                corner = corner,
                technique = technique,
                roundNumber = session.currentRound.toInt(),
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Vote failed to send.") }
            }
        }
    }

    fun disconnectRing() {
        val conn = _uiState.value.connection as? SyncConnectionState.Connected
        stopObservers()
        if (conn != null) {
            viewModelScope.launch {
                if (conn.role == RingRole.HOST) {
                    repository.closeRing(conn.ringCode)
                } else {
                    repository.leaveRing(conn.ringCode)
                }
            }
        }
        handledVoteIds.clear()
        lastSyncedSignature = ""
        _uiState.value = RingSyncUiState(statusMessage = "Disconnected from ring")
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun startObservingRing(ringCode: String, isHost: Boolean, hostUid: String) {
        stopObservers()

        ringObserverJob = viewModelScope.launch {
            repository.observeRing(ringCode)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(errorMessage = (fsError ?: error).localizedMessage ?: "Lost ring connection.")
                    }
                }
                .collect { session ->
                    if (session == null) {
                        _uiState.update { it.copy(statusMessage = "Ring session ended.") }
                    } else {
                        _uiState.update { it.copy(session = session) }
                    }
                }
        }

        if (isHost) {
            membersObserverJob = viewModelScope.launch {
                repository.observeMembersAsHost(ringCode, hostUid)
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        _uiState.update {
                            it.copy(errorMessage = "Members sync error: ${(fsError ?: error).localizedMessage}")
                        }
                    }
                    .collect { members ->
                        _uiState.update { it.copy(members = members) }
                    }
            }

            votesObserverJob = viewModelScope.launch {
                repository.observeVotesAsHost(ringCode, hostUid)
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        _uiState.update {
                            it.copy(errorMessage = "Judge vote listener error: ${(fsError ?: error).localizedMessage}")
                        }
                    }
                    .collect { votes ->
                        _uiState.update { it.copy(pendingVotes = votes) }
                        evaluateJudgeConsensus(ringCode, votes)
                    }
            }
        }
    }

    private fun evaluateJudgeConsensus(ringCode: String, votes: List<JudgeVote>) {
        val nowMs = System.currentTimeMillis()
        val windowMs = 2_000L // WT consensus window measured on HOST arrival clock

        votes.forEach { v ->
            if (v.id.isNotBlank() && v.id !in voteFirstSeenHostMs) {
                voteFirstSeenHostMs[v.id] = nowMs
            }
        }
        val activeIds = votes.map { it.id }.toSet()
        voteFirstSeenHostMs.keys.retainAll { it in activeIds || it in handledVoteIds }

        val freshVotes = votes.filter {
            val seenAt = voteFirstSeenHostMs[it.id] ?: nowMs
            it.id.isNotBlank() &&
                it.id !in handledVoteIds &&
                (nowMs - seenAt) <= 10_000L
        }
        if (freshVotes.isEmpty()) return

        // Group by (corner, technique, roundNumber)
        val grouped = freshVotes.groupBy { Triple(it.corner, it.technique, it.roundNumber) }
        for ((key, group) in grouped) {
            val (cornerName, techName, _) = key
            val distinctJudges = group.distinctBy { it.judgeUid }
            val minTime = distinctJudges.minOf { voteFirstSeenHostMs[it.id] ?: nowMs }
            val maxTime = distinctJudges.maxOf { voteFirstSeenHostMs[it.id] ?: nowMs }
            val withinWindow = (maxTime - minTime) <= windowMs

            if (distinctJudges.size >= consensusRequired && withinWindow) {
                val corner = enumValues<Corner>().firstOrNull { it.name == cornerName } ?: continue
                val tech = enumValues<TechniqueType>().firstOrNull { it.name == techName } ?: continue

                val matchingVotes = distinctJudges.take(consensusRequired)
                val currentPhase = _uiState.value.session?.phase ?: "READY"
                val phaseAcceptsScore = currentPhase !in setOf("ROUND_ENDED", "MATCH_FINISHED", "RESTING", "TIEBREAKER")

                matchingVotes.forEach { handledVoteIds.add(it.id) }
                val judgesLabel = matchingVotes.joinToString("+") { it.judgeLabel }

                if (phaseAcceptsScore) {
                    val summary = "CONFIRMED ($judgesLabel): ${corner.label} ${tech.shortLabel.uppercase()}"
                    _uiState.update { it.copy(lastConsensusBanner = summary, errorMessage = null) }
                    onConsensusConfirmed?.invoke(corner, tech, summary)
                } else {
                    _uiState.update {
                        it.copy(errorMessage = "Vote received ($judgesLabel), but round is not active ($currentPhase). Start next round to score.")
                    }
                }

                matchingVotes.forEach { vote ->
                    viewModelScope.launch {
                        repository.updateVoteStatus(
                            ringCode,
                            vote.id,
                            if (phaseAcceptsScore) "ACCEPTED" else "EXPIRED",
                        )
                    }
                }
            }
        }
    }

    private fun ptsForSession(tech: TechniqueType, spinHeadPts: Long): Int = when (tech) {
        TechniqueType.PUNCH -> 1
        TechniqueType.TRUNK_KICK -> 2
        TechniqueType.HEAD_KICK -> 3
        TechniqueType.SPIN_TRUNK -> 4
        TechniqueType.SPIN_HEAD -> spinHeadPts.toInt()
    }

    fun stopObservers() {
        ringObserverJob?.cancel()
        membersObserverJob?.cancel()
        votesObserverJob?.cancel()
        ringObserverJob = null
        membersObserverJob = null
        votesObserverJob = null
    }

    override fun onCleared() {
        stopObservers()
        super.onCleared()
    }
}
