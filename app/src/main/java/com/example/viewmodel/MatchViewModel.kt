package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchHistoryEntity
import com.example.data.MatchHistoryRepository
import com.example.data.TkdDatabase
import com.example.domain.TkdRulesEngine
import com.example.feedback.MatchFeedbackManager
import com.example.model.AppTab
import com.example.model.Corner
import com.example.model.CornerRoundState
import com.example.model.GamJeomReason
import com.example.model.LastTenSecondsPenaltyMode
import com.example.model.MatchPhase
import com.example.model.MatchRules
import com.example.model.MatchSnapshot
import com.example.model.MatchUiState
import com.example.model.WinMethod
import com.example.model.TechniqueType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MatchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MatchHistoryRepository(
        TkdDatabase.getInstance(application).matchHistoryDao(),
    )
    private val feedback = MatchFeedbackManager(application)

    private val _uiState = MutableStateFlow(MatchUiState())
    val uiState: StateFlow<MatchUiState> = _uiState.asStateFlow()

    val matchHistory: StateFlow<List<MatchHistoryEntity>> = repository.allMatches
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val undoStack = ArrayDeque<MatchSnapshot>()
    private var timerJob: Job? = null
    private var restTimerJob: Job? = null
    private var lastWholeSecondNotified: Int = -1
    private var enteredFinalTenNotified: Boolean = false

    fun setActiveTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleTimer() {
        val current = _uiState.value
        when (current.phase) {
            MatchPhase.Running -> pauseMatch()
            MatchPhase.Ready, MatchPhase.Paused -> startOrResumeMatch()
            is MatchPhase.Resting -> skipRestAndStartNextRound()
            else -> Unit
        }
    }

    private fun startOrResumeMatch() {
        val current = _uiState.value
        if (current.remainingMillis <= 0L) return
        if (timerJob?.isActive == true) return

        val isFreshStart = current.phase is MatchPhase.Ready
        val alertType = if (isFreshStart) "ROUND_START" else null
        val alertTitle = if (isFreshStart) "SI-JAK! · ROUND ${current.currentRound}" else null
        val alertSubtitle = if (isFreshStart) {
            "${current.chungName} vs ${current.hongName}"
        } else {
            null
        }

        _uiState.update {
            it.copy(
                phase = MatchPhase.Running,
                statusBanner = if (it.isUnderTenSeconds) {
                    finalTenBannerText(it.rules)
                } else {
                    null
                },
                activeAlertId = if (isFreshStart) it.activeAlertId + 1L else it.activeAlertId,
                activeAlertType = alertType ?: it.activeAlertType,
                activeAlertTitle = alertTitle ?: it.activeAlertTitle,
                activeAlertSubtitle = alertSubtitle ?: it.activeAlertSubtitle,
            )
        }

        if (isFreshStart) {
            feedback.onRoundStart(current.rules.soundEnabled, current.rules.hapticsEnabled)
        } else {
            feedback.onResume(current.rules.soundEnabled, current.rules.hapticsEnabled)
        }

        if (current.remainingMillis > TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS) {
            enteredFinalTenNotified = false
            lastWholeSecondNotified = -1
        }

        timerJob = viewModelScope.launch {
            var lastTickMs = System.nanoTime() / 1_000_000L
            while (isActive) {
                delay(50L)
                val nowMs = System.nanoTime() / 1_000_000L
                val delta = (nowMs - lastTickMs).coerceAtLeast(0L)
                lastTickMs = nowMs

                var expired = false
                var crossedTen = false
                var tickSecond = -1
                var sound = true
                var haptics = true

                _uiState.update { state ->
                    if (state.phase !is MatchPhase.Running) {
                        return@update state
                    }
                    sound = state.rules.soundEnabled
                    haptics = state.rules.hapticsEnabled
                    val prev = state.remainingMillis
                    val next = (prev - delta).coerceAtLeast(0L)

                    if (prev > TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS &&
                        next in 1L..TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS &&
                        !enteredFinalTenNotified
                    ) {
                        enteredFinalTenNotified = true
                        crossedTen = true
                    }

                    if (next in 1L..5_000L) {
                        val wholeSec = ((next + 999L) / 1000L).toInt()
                        if (wholeSec != lastWholeSecondNotified) {
                            lastWholeSecondNotified = wholeSec
                            tickSecond = wholeSec
                        }
                    }

                    if (next == 0L) {
                        expired = true
                        TkdRulesEngine.resolveRoundTimeExpired(state).copy(
                            activeAlertId = state.activeAlertId + 1L,
                            activeAlertType = "ROUND_END",
                            activeAlertTitle = "ROUND ${state.currentRound} OVER",
                            activeAlertSubtitle = "Final horn · Stop contest",
                        )
                    } else if (crossedTen) {
                        state.copy(
                            remainingMillis = next,
                            activeAlertId = state.activeAlertId + 1L,
                            activeAlertType = "TEN_SECOND_WARNING",
                            activeAlertTitle = "FINAL 10 SECONDS!",
                            activeAlertSubtitle = if (state.rules.lastTenSecondsMode != LastTenSecondsPenaltyMode.OFF) {
                                "Gam-jeom penalty now awards +2 PTS"
                            } else {
                                "Countdown to end of round"
                            },
                        )
                    } else {
                        state.copy(remainingMillis = next)
                    }
                }

                if (crossedTen) {
                    feedback.onFinalTenSecondEntry(sound, haptics)
                } else if (tickSecond in 1..5) {
                    feedback.onSecondTickWarning(sound, haptics)
                }

                if (expired) {
                    feedback.onRoundEndHorn(sound, haptics)
                    cancelTimer()
                    break
                }
            }
        }
    }

    private fun pauseMatch() {
        cancelTimer()
        val current = _uiState.value
        if (current.phase is MatchPhase.Running) {
            feedback.onPause(current.rules.soundEnabled, current.rules.hapticsEnabled)
        }
        _uiState.update { state ->
            if (state.phase is MatchPhase.Running) {
                state.copy(phase = MatchPhase.Paused)
            } else {
                state
            }
        }
    }

    fun adjustClockMillis(deltaMillis: Long) {
        val current = _uiState.value
        if (current.phase is MatchPhase.RoundEnded ||
            current.phase is MatchPhase.MatchFinished ||
            current.phase is MatchPhase.TiebreakerRequired
        ) {
            return
        }
        val maxMillis = current.rules.roundDurationSeconds * 1000L
        _uiState.update { state ->
            val updated = (state.remainingMillis + deltaMillis).coerceIn(0L, maxMillis)
            if (updated > TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS) {
                enteredFinalTenNotified = false
                lastWholeSecondNotified = -1
            }
            if (updated == 0L && state.phase is MatchPhase.Running) {
                cancelTimer()
                TkdRulesEngine.resolveRoundTimeExpired(state)
            } else {
                state.copy(
                    remainingMillis = updated,
                    isAlertWarningActive = updated in 1L..TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS &&
                        state.rules.lastTenSecondsMode != LastTenSecondsPenaltyMode.OFF,
                )
            }
        }
    }

    fun setClockSeconds(seconds: Int) {
        val current = _uiState.value
        if (current.phase is MatchPhase.RoundEnded ||
            current.phase is MatchPhase.MatchFinished ||
            current.phase is MatchPhase.TiebreakerRequired
        ) {
            return
        }
        val clampedMs = (seconds.coerceAtLeast(1) * 1000L)
            .coerceAtMost(current.rules.roundDurationSeconds * 1000L)
        enteredFinalTenNotified = clampedMs <= TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS
        _uiState.update { state ->
            state.copy(
                remainingMillis = clampedMs,
                isAlertWarningActive = false,
            )
        }
    }

    fun resetRoundClock() {
        cancelTimer()
        enteredFinalTenNotified = false
        lastWholeSecondNotified = -1
        _uiState.update { state ->
            if (state.phase is MatchPhase.Ready || state.phase is MatchPhase.Paused || state.phase is MatchPhase.Running) {
                state.copy(
                    remainingMillis = state.rules.roundDurationSeconds * 1000L,
                    phase = MatchPhase.Ready,
                    statusBanner = null,
                    isAlertWarningActive = false,
                )
            } else {
                state
            }
        }
    }

    fun scoreTechnique(corner: Corner, technique: TechniqueType) {
        val prev = _uiState.value
        val next = TkdRulesEngine.applyTechnique(prev, corner, technique)
        if (next === prev) return

        pushUndoSnapshot(prev)
        val roundStopped = next.phase is MatchPhase.RoundEnded
        if (roundStopped) cancelTimer()

        _uiState.value = next.copy(undoStackSize = undoStack.size)

        if (roundStopped) {
            feedback.onRoundEndHorn(next.rules.soundEnabled, next.rules.hapticsEnabled)
        } else {
            feedback.onScore(next.rules.soundEnabled, next.rules.hapticsEnabled)
        }
    }

    fun addGamJeom(offender: Corner, reason: GamJeomReason = GamJeomReason.UNSPECIFIED) {
        val prev = _uiState.value
        val next = TkdRulesEngine.applyGamJeom(prev, offender, reason)
        if (next === prev) return

        pushUndoSnapshot(prev)
        val roundStopped = next.phase is MatchPhase.RoundEnded
        if (roundStopped) cancelTimer()

        val lastGjEvent = next.events.lastOrNull { it.isGamJeom }
        val wasTwoPt = lastGjEvent?.isTwoPointPenalty == true
        val recipient = offender.opponent()
        val alertType = if (roundStopped) "ROUND_END" else if (wasTwoPt) "GAM_JEOM_TWO_PT" else "GAM_JEOM_ONE_PT"
        val alertTitle = when {
            roundStopped -> "5 GAM-JEOMS · ROUND OVER"
            wasTwoPt -> "FINAL 10s PENALTY: +2 PTS!"
            else -> "GAM-JEOM · +1 PT"
        }
        val alertSubtitle = "${next.athleteName(offender)} penalized → ${next.athleteName(recipient)} ${if (wasTwoPt) "+2" else "+1"}"

        _uiState.value = next.copy(
            undoStackSize = undoStack.size,
            activeAlertId = prev.activeAlertId + 1L,
            activeAlertType = alertType,
            activeAlertTitle = alertTitle,
            activeAlertSubtitle = alertSubtitle,
        )

        if (roundStopped) {
            feedback.onRoundEndHorn(next.rules.soundEnabled, next.rules.hapticsEnabled)
        } else {
            feedback.onGamJeom(wasTwoPt, next.rules.soundEnabled, next.rules.hapticsEnabled)
        }
    }

    fun tagLastGamJeomReason(reason: GamJeomReason) {
        val prev = _uiState.value
        val next = TkdRulesEngine.tagLastGamJeomReason(prev, reason)
        if (next === prev) return
        val roundStopped = next.phase is MatchPhase.RoundEnded
        if (roundStopped) cancelTimer()
        _uiState.value = next
    }

    fun manualAdjustScore(corner: Corner, delta: Int) {
        val prev = _uiState.value
        val next = TkdRulesEngine.applyManualAdjust(prev, corner, delta)
        if (next === prev) return
        pushUndoSnapshot(prev)
        _uiState.value = next.copy(undoStackSize = undoStack.size)
        feedback.onScore(next.rules.soundEnabled, next.rules.hapticsEnabled)
    }

    fun undo() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        cancelTimer()
        cancelRestTimer()
        _uiState.update { current ->
            TkdRulesEngine.restoreSnapshot(current, snapshot)
                .copy(undoStackSize = undoStack.size)
        }
    }

    fun selectTiebreakerWinner(winner: Corner) {
        val current = _uiState.value
        if (current.phase !is MatchPhase.TiebreakerRequired) return
        pushUndoSnapshot(current)
        val next = TkdRulesEngine.finalizeRound(
            state = current,
            winner = winner,
            method = WinMethod.SUP,
            detail = "Referee superiority decision (Woo-se-gi-rok)",
        )
        _uiState.value = next.copy(undoStackSize = undoStack.size)
        feedback.onRoundEndHorn(next.rules.soundEnabled, next.rules.hapticsEnabled)
    }

    fun declareRscWinner(winner: Corner) {
        val current = _uiState.value
        if (current.phase is MatchPhase.RoundEnded || current.phase is MatchPhase.MatchFinished) return
        cancelTimer()
        pushUndoSnapshot(current)
        val next = TkdRulesEngine.finalizeRound(
            state = current,
            winner = winner,
            method = WinMethod.RSC,
            detail = "Referee stops contest (RSC)",
        )
        _uiState.value = next.copy(undoStackSize = undoStack.size)
        feedback.onRoundEndHorn(next.rules.soundEnabled, next.rules.hapticsEnabled)
    }

    fun proceedFromRoundEnd() {
        val current = _uiState.value
        val ended = current.phase as? MatchPhase.RoundEnded ?: return

        if (ended.isMatchDecided) {
            val matchWinner = when {
                current.chungRoundWins > current.hongRoundWins -> Corner.CHUNG
                current.hongRoundWins > current.chungRoundWins -> Corner.HONG
                else -> ended.record.winner
            }
            val finalMethod = ended.record.method
            val summary = "${current.athleteName(matchWinner)} wins ${current.chungRoundWins}–${current.hongRoundWins} (${finalMethod.code})"
            val finishedState = current.copy(
                phase = MatchPhase.MatchFinished(
                    winner = matchWinner,
                    finalMethod = finalMethod,
                    summaryText = summary,
                ),
                statusBanner = summary,
            )
            _uiState.value = finishedState
            saveMatchToHistory(finishedState, matchWinner, finalMethod)
        } else {
            val nextRound = current.currentRound + 1
            val restMs = current.rules.restDurationSeconds * 1000L
            _uiState.update {
                it.copy(
                    phase = MatchPhase.Resting(nextRound = nextRound, restRemainingMillis = restMs),
                    statusBanner = "REST BEFORE ROUND $nextRound",
                )
            }
            startRestCountdown()
        }
    }

    private fun startRestCountdown() {
        cancelRestTimer()
        restTimerJob = viewModelScope.launch {
            var lastTickMs = System.nanoTime() / 1_000_000L
            while (isActive) {
                delay(100L)
                val nowMs = System.nanoTime() / 1_000_000L
                val delta = (nowMs - lastTickMs).coerceAtLeast(0L)
                lastTickMs = nowMs

                var readyNextRound = false
                var sound = true
                var haptics = true

                _uiState.update { state ->
                    val resting = state.phase as? MatchPhase.Resting ?: return@update state
                    sound = state.rules.soundEnabled
                    haptics = state.rules.hapticsEnabled
                    val nextMs = (resting.restRemainingMillis - delta).coerceAtLeast(0L)
                    if (nextMs == 0L) {
                        readyNextRound = true
                        state
                    } else {
                        state.copy(phase = resting.copy(restRemainingMillis = nextMs))
                    }
                }
                if (readyNextRound) {
                    feedback.onFinalTenSecondEntry(sound, haptics)
                    skipRestAndStartNextRound()
                    break
                }
            }
        }
    }

    fun skipRestAndStartNextRound() {
        cancelRestTimer()
        val current = _uiState.value
        val nextRound = when (val p = current.phase) {
            is MatchPhase.Resting -> p.nextRound
            is MatchPhase.RoundEnded -> current.currentRound + 1
            else -> return
        }
        enteredFinalTenNotified = false
        lastWholeSecondNotified = -1
        _uiState.value = current.copy(
            currentRound = nextRound,
            remainingMillis = current.rules.roundDurationSeconds * 1000L,
            chung = CornerRoundState(),
            hong = CornerRoundState(),
            phase = MatchPhase.Ready,
            statusBanner = null,
            isAlertWarningActive = false,
            lastBurstCorner = null,
            lastBurstLabel = null,
        )
    }

    fun startFreshMatch(keepNames: Boolean = true) {
        cancelTimer()
        cancelRestTimer()
        undoStack.clear()
        enteredFinalTenNotified = false
        lastWholeSecondNotified = -1
        val current = _uiState.value
        _uiState.value = MatchUiState(
            chungName = if (keepNames) current.chungName else "CHUNG",
            hongName = if (keepNames) current.hongName else "HONG",
            division = if (keepNames) current.division else "Senior Sparring",
            rules = current.rules,
            remainingMillis = current.rules.roundDurationSeconds * 1000L,
            activeTab = AppTab.MATCH,
        )
    }

    fun swapCorners() {
        cancelTimer()
        val current = _uiState.value
        _uiState.value = current.copy(
            chungName = current.hongName,
            hongName = current.chungName,
            chung = current.hong,
            hong = current.chung,
            chungRoundWins = current.hongRoundWins,
            hongRoundWins = current.chungRoundWins,
            statusBanner = "Corners swapped",
        )
    }

    fun updateFighters(chungName: String, hongName: String, division: String) {
        _uiState.update {
            it.copy(
                chungName = chungName.trim().ifBlank { "CHUNG" }.uppercase(),
                hongName = hongName.trim().ifBlank { "HONG" }.uppercase(),
                division = division.trim().ifBlank { "Senior Sparring" },
            )
        }
    }

    fun updateRules(newRules: MatchRules) {
        val current = _uiState.value
        val shouldResetClock = current.phase is MatchPhase.Ready &&
            current.remainingMillis == current.rules.roundDurationSeconds * 1000L
        _uiState.value = current.copy(
            rules = newRules,
            remainingMillis = if (shouldResetClock) {
                newRules.roundDurationSeconds * 1000L
            } else {
                current.remainingMillis.coerceAtMost(newRules.roundDurationSeconds * 1000L)
            },
        )
    }

    fun toggleSound() {
        _uiState.update { it.copy(rules = it.rules.copy(soundEnabled = !it.rules.soundEnabled)) }
    }

    fun toggleHaptics() {
        _uiState.update { it.copy(rules = it.rules.copy(hapticsEnabled = !it.rules.hapticsEnabled)) }
    }

    fun previewSoundEffect(cue: String) {
        val rules = _uiState.value.rules
        when (cue) {
            "ROUND_START" -> feedback.onRoundStart(rules.soundEnabled, rules.hapticsEnabled)
            "TEN_SECOND" -> feedback.onFinalTenSecondEntry(rules.soundEnabled, rules.hapticsEnabled)
            "GAM_JEOM_1" -> feedback.onGamJeom(false, rules.soundEnabled, rules.hapticsEnabled)
            "GAM_JEOM_2" -> feedback.onGamJeom(true, rules.soundEnabled, rules.hapticsEnabled)
            "ROUND_END" -> feedback.onRoundEndHorn(rules.soundEnabled, rules.hapticsEnabled)
        }
    }

    private fun saveMatchToHistory(
        state: MatchUiState,
        winner: Corner,
        finalMethod: WinMethod,
    ) {
        if (state.matchSaved) return
        _uiState.update { it.copy(matchSaved = true) }

        val roundSummaries = state.completedRounds.joinToString("  ·  ") { r ->
            "R${r.roundNumber}: ${r.chungScore}-${r.hongScore} (${r.method.code})"
        }
        val eventLines = state.events.joinToString("\n") { ev ->
            "R${ev.roundNumber} ${TkdRulesEngine.formatEventClock(ev.remainingMillis)} | ${ev.description}"
        }
        val gapText = if (state.rules.pointGap > 0) "${state.rules.pointGap}-pt gap" else "No gap"
        val tenRuleText = when (state.rules.lastTenSecondsMode) {
            LastTenSecondsPenaltyMode.ALL_GAM_JEOMS -> "10s GJ=+2 (All)"
            LastTenSecondsPenaltyMode.PASSIVITY_ONLY -> "10s GJ=+2 (Passivity)"
            LastTenSecondsPenaltyMode.OFF -> "10s GJ=+1"
        }
        val ruleSummary = "Bo${state.rules.totalRounds} · ${state.rules.roundDurationSeconds}s · $gapText · $tenRuleText"

        val totalChungPts = state.completedRounds.sumOf { it.chungScore }
        val totalHongPts = state.completedRounds.sumOf { it.hongScore }
        val twoPointCount = state.events.count { it.isGamJeom && it.isTwoPointPenalty }

        val entity = MatchHistoryEntity(
            timestampMillis = System.currentTimeMillis(),
            division = state.division,
            chungName = state.chungName,
            hongName = state.hongName,
            winnerCorner = winner.name,
            winnerName = state.athleteName(winner),
            winMethodCode = finalMethod.code,
            chungRoundWins = state.chungRoundWins,
            hongRoundWins = state.hongRoundWins,
            totalChungPoints = totalChungPts,
            totalHongPoints = totalHongPts,
            roundSummaries = roundSummaries,
            totalChungGamJeoms = state.totalChungGamJeoms,
            totalHongGamJeoms = state.totalHongGamJeoms,
            totalTwoPointPenalties = twoPointCount,
            eventLogSerialized = eventLines,
            ruleSummary = ruleSummary,
        )

        viewModelScope.launch {
            repository.saveMatch(entity)
        }
    }

    fun deleteHistoryMatch(id: Long) {
        viewModelScope.launch {
            repository.deleteMatch(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    private fun pushUndoSnapshot(state: MatchUiState) {
        if (undoStack.size >= 40) {
            undoStack.removeFirst()
        }
        undoStack.addLast(TkdRulesEngine.createSnapshot(state))
    }

    private fun finalTenBannerText(rules: MatchRules): String = when (rules.lastTenSecondsMode) {
        LastTenSecondsPenaltyMode.ALL_GAM_JEOMS -> "FINAL 10s · GAM-JEOM = +2 PTS"
        LastTenSecondsPenaltyMode.PASSIVITY_ONLY -> "FINAL 10s · PASSIVITY = +2 PTS"
        LastTenSecondsPenaltyMode.OFF -> "FINAL 10 SECONDS"
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun cancelRestTimer() {
        restTimerJob?.cancel()
        restTimerJob = null
    }

    override fun onCleared() {
        cancelTimer()
        cancelRestTimer()
        feedback.release()
        super.onCleared()
    }
}
