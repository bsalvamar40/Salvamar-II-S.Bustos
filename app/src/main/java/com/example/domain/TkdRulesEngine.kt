package com.example.domain

import com.example.model.Corner
import com.example.model.CornerRoundState
import com.example.model.GamJeomReason
import com.example.model.LastTenSecondsPenaltyMode
import com.example.model.MatchPhase
import com.example.model.MatchRules
import com.example.model.MatchSnapshot
import com.example.model.MatchUiState
import com.example.model.RoundRecord
import com.example.model.ScoreEvent
import com.example.model.TechniqueType
import com.example.model.TiebreakerSummary
import com.example.model.WinMethod
import kotlin.math.abs

object TkdRulesEngine {

    const val FINAL_TEN_SECONDS_MILLIS: Long = 10_000L

    fun shouldAwardTwoPointPenalty(
        remainingMillis: Long,
        reason: GamJeomReason,
        mode: LastTenSecondsPenaltyMode,
    ): Boolean {
        if (remainingMillis > FINAL_TEN_SECONDS_MILLIS) return false
        return when (mode) {
            LastTenSecondsPenaltyMode.ALL_GAM_JEOMS -> true
            LastTenSecondsPenaltyMode.PASSIVITY_ONLY -> reason.isPassivity
            LastTenSecondsPenaltyMode.OFF -> false
        }
    }

    fun calculateGamJeomPoints(
        remainingMillis: Long,
        reason: GamJeomReason,
        rules: MatchRules,
    ): Int = if (shouldAwardTwoPointPenalty(remainingMillis, reason, rules.lastTenSecondsMode)) 2 else 1

    fun applyTechnique(
        state: MatchUiState,
        corner: Corner,
        technique: TechniqueType,
        nowMillis: Long = System.currentTimeMillis(),
    ): MatchUiState {
        if (state.phase is MatchPhase.RoundEnded ||
            state.phase is MatchPhase.MatchFinished ||
            state.phase is MatchPhase.Resting ||
            state.phase is MatchPhase.TiebreakerRequired
        ) {
            return state
        }

        val pts = state.rules.pointsFor(technique)
        val updatedChung = if (corner == Corner.CHUNG) {
            state.chung.copy(
                score = state.chung.score + pts,
                tally = state.chung.tally.increment(technique),
            )
        } else {
            state.chung
        }
        val updatedHong = if (corner == Corner.HONG) {
            state.hong.copy(
                score = state.hong.score + pts,
                tally = state.hong.tally.increment(technique),
            )
        } else {
            state.hong
        }

        val event = ScoreEvent(
            id = state.nextEventId,
            roundNumber = state.currentRound,
            remainingMillis = state.remainingMillis,
            corner = corner,
            targetCorner = corner,
            description = "${state.athleteName(corner)} · ${technique.shortLabel}",
            deltaLabel = "+$pts",
            pointsAwarded = pts,
            isGamJeom = false,
            isTwoPointPenalty = false,
        )

        val next = state.copy(
            chung = updatedChung,
            hong = updatedHong,
            events = state.events + event,
            nextEventId = state.nextEventId + 1,
            lastBurstCorner = corner,
            lastBurstLabel = "+$pts ${technique.shortLabel.uppercase()}",
            lastBurstTimestamp = nowMillis,
            statusBanner = null,
            isAlertWarningActive = false,
        )

        return evaluateAutomaticRoundStoppage(next)
    }

    /**
     * Applies a Gam-jeom penalty to [offenderCorner].
     * Automatically awards 1 point normally, or 2 points when under/at 10.0s remaining
     * (according to rules.lastTenSecondsMode). Records only 1 Gam-jeom on the offender.
     * Automatically stops the round if the offender reaches gamJeomLimit (default 5)
     * or if the opponent reaches the Point Gap threshold (default 15).
     */
    fun applyGamJeom(
        state: MatchUiState,
        offenderCorner: Corner,
        reason: GamJeomReason = GamJeomReason.UNSPECIFIED,
        nowMillis: Long = System.currentTimeMillis(),
    ): MatchUiState {
        if (state.phase is MatchPhase.RoundEnded ||
            state.phase is MatchPhase.MatchFinished ||
            state.phase is MatchPhase.Resting ||
            state.phase is MatchPhase.TiebreakerRequired
        ) {
            return state
        }

        val recipientCorner = offenderCorner.opponent()
        val awardedPoints = calculateGamJeomPoints(
            remainingMillis = state.remainingMillis,
            reason = reason,
            rules = state.rules,
        )
        val isTwoPoint = awardedPoints == 2

        val updatedChung = when (offenderCorner) {
            Corner.CHUNG -> state.chung.copy(gamJeoms = state.chung.gamJeoms + 1)
            Corner.HONG -> state.chung.copy(score = state.chung.score + awardedPoints)
        }
        val updatedHong = when (offenderCorner) {
            Corner.HONG -> state.hong.copy(gamJeoms = state.hong.gamJeoms + 1)
            Corner.CHUNG -> state.hong.copy(score = state.hong.score + awardedPoints)
        }

        val reasonText = if (reason == GamJeomReason.UNSPECIFIED) "Gam-jeom" else reason.shortLabel
        val ruleTag = if (isTwoPoint) " (10s Rule)" else ""
        val event = ScoreEvent(
            id = state.nextEventId,
            roundNumber = state.currentRound,
            remainingMillis = state.remainingMillis,
            corner = offenderCorner,
            targetCorner = recipientCorner,
            description = "${state.athleteName(offenderCorner)} $reasonText → ${state.athleteName(recipientCorner)} +$awardedPoints$ruleTag",
            deltaLabel = "GJ +$awardedPoints",
            pointsAwarded = awardedPoints,
            isGamJeom = true,
            isTwoPointPenalty = isTwoPoint,
            gamJeomReason = reason,
        )

        val banner = if (isTwoPoint) {
            "FINAL 10s PENALTY: +2 PTS TO ${state.athleteName(recipientCorner)}"
        } else {
            "GAM-JEOM: +1 PT TO ${state.athleteName(recipientCorner)}"
        }

        val next = state.copy(
            chung = updatedChung,
            hong = updatedHong,
            events = state.events + event,
            nextEventId = state.nextEventId + 1,
            lastBurstCorner = recipientCorner,
            lastBurstLabel = if (isTwoPoint) "GJ +2 PTS!" else "GJ +1 PT",
            lastBurstTimestamp = nowMillis,
            statusBanner = banner,
            isAlertWarningActive = isTwoPoint,
        )

        return evaluateAutomaticRoundStoppage(next)
    }

    fun tagLastGamJeomReason(
        state: MatchUiState,
        reason: GamJeomReason,
    ): MatchUiState {
        val lastIdx = state.events.indexOfLast { it.isGamJeom && it.roundNumber == state.currentRound }
        if (lastIdx < 0) return state
        val target = state.events[lastIdx]
        val recipientCorner = target.corner.opponent()
        val recalculatedPts = calculateGamJeomPoints(
            remainingMillis = target.remainingMillis,
            reason = reason,
            rules = state.rules,
        )
        val deltaDiff = recalculatedPts - target.pointsAwarded

        val updatedChung = if (recipientCorner == Corner.CHUNG) {
            state.chung.copy(score = (state.chung.score + deltaDiff).coerceAtLeast(0))
        } else {
            state.chung
        }
        val updatedHong = if (recipientCorner == Corner.HONG) {
            state.hong.copy(score = (state.hong.score + deltaDiff).coerceAtLeast(0))
        } else {
            state.hong
        }

        val isTwoPoint = recalculatedPts == 2
        val ruleTag = if (isTwoPoint) " (10s Rule)" else ""
        val updatedEvent = target.copy(
            description = "${state.athleteName(target.corner)} ${reason.shortLabel} → ${state.athleteName(recipientCorner)} +$recalculatedPts$ruleTag",
            deltaLabel = "GJ +$recalculatedPts",
            pointsAwarded = recalculatedPts,
            isTwoPointPenalty = isTwoPoint,
            gamJeomReason = reason,
        )

        val mutableEvents = state.events.toMutableList()
        mutableEvents[lastIdx] = updatedEvent

        val banner = if (isTwoPoint) {
            "FINAL 10s PENALTY (${reason.shortLabel}): +2 PTS TO ${state.athleteName(recipientCorner)}"
        } else {
            "GAM-JEOM (${reason.shortLabel}): +1 PT TO ${state.athleteName(recipientCorner)}"
        }

        return evaluateAutomaticRoundStoppage(
            state.copy(
                chung = updatedChung,
                hong = updatedHong,
                events = mutableEvents,
                statusBanner = banner,
                isAlertWarningActive = isTwoPoint,
            ),
        )
    }

    fun applyManualAdjust(
        state: MatchUiState,
        corner: Corner,
        delta: Int,
    ): MatchUiState {
        if (state.phase is MatchPhase.RoundEnded ||
            state.phase is MatchPhase.MatchFinished ||
            state.phase is MatchPhase.Resting ||
            state.phase is MatchPhase.TiebreakerRequired
        ) {
            return state
        }

        val currentScore = if (corner == Corner.CHUNG) state.chung.score else state.hong.score
        val newScore = (currentScore + delta).coerceAtLeast(0)
        val actualDelta = newScore - currentScore
        if (actualDelta == 0) return state

        val updatedChung = if (corner == Corner.CHUNG) state.chung.copy(score = newScore) else state.chung
        val updatedHong = if (corner == Corner.HONG) state.hong.copy(score = newScore) else state.hong

        val sign = if (actualDelta > 0) "+$actualDelta" else "$actualDelta"
        val event = ScoreEvent(
            id = state.nextEventId,
            roundNumber = state.currentRound,
            remainingMillis = state.remainingMillis,
            corner = corner,
            targetCorner = corner,
            description = "${state.athleteName(corner)} manual adjust ($sign)",
            deltaLabel = sign,
            pointsAwarded = actualDelta,
        )

        return state.copy(
            chung = updatedChung,
            hong = updatedHong,
            events = state.events + event,
            nextEventId = state.nextEventId + 1,
            statusBanner = null,
            isAlertWarningActive = false,
        )
    }

    fun evaluateAutomaticRoundStoppage(state: MatchUiState): MatchUiState {
        val limit = state.rules.gamJeomLimit
        if (state.chung.gamJeoms >= limit) {
            return finalizeRound(
                state = state,
                winner = Corner.HONG,
                method = WinMethod.PUN,
                detail = "${state.chungName} reached $limit Gam-jeoms",
            )
        }
        if (state.hong.gamJeoms >= limit) {
            return finalizeRound(
                state = state,
                winner = Corner.CHUNG,
                method = WinMethod.PUN,
                detail = "${state.hongName} reached $limit Gam-jeoms",
            )
        }

        val gap = state.rules.pointGap
        if (gap > 0 && abs(state.chung.score - state.hong.score) >= gap) {
            val winner = if (state.chung.score > state.hong.score) Corner.CHUNG else Corner.HONG
            return finalizeRound(
                state = state,
                winner = winner,
                method = WinMethod.PTG,
                detail = "$gap-point gap reached (${state.chung.score}–${state.hong.score})",
            )
        }

        return state
    }

    fun resolveRoundTimeExpired(state: MatchUiState): MatchUiState {
        val zeroed = state.copy(remainingMillis = 0L)
        return when {
            zeroed.chung.score > zeroed.hong.score -> finalizeRound(
                state = zeroed,
                winner = Corner.CHUNG,
                method = WinMethod.PTF,
                detail = "Round ${zeroed.currentRound} final score (${zeroed.chung.score}–${zeroed.hong.score})",
            )
            zeroed.hong.score > zeroed.chung.score -> finalizeRound(
                state = zeroed,
                winner = Corner.HONG,
                method = WinMethod.PTF,
                detail = "Round ${zeroed.currentRound} final score (${zeroed.chung.score}–${zeroed.hong.score})",
            )
            else -> {
                val summary = evaluateTiebreaker(zeroed.chung, zeroed.hong, zeroed.rules)
                if (summary.autoWinner != null) {
                    finalizeRound(
                        state = zeroed,
                        winner = summary.autoWinner,
                        method = WinMethod.SUP,
                        detail = summary.reason,
                    )
                } else {
                    zeroed.copy(
                        phase = MatchPhase.TiebreakerRequired(summary),
                        statusBanner = "TIE ROUND — REFEREE SUPERIORITY DECISION",
                    )
                }
            }
        }
    }

    fun evaluateTiebreaker(
        chung: CornerRoundState,
        hong: CornerRoundState,
        rules: MatchRules,
    ): TiebreakerSummary {
        val chungTurn = chung.tally.turningPoints(rules.spinningHeadPoints)
        val hongTurn = hong.tally.turningPoints(rules.spinningHeadPoints)

        // Criterion 1: More points scored by turning/spinning kicks
        if (chungTurn != hongTurn) {
            val winner = if (chungTurn > hongTurn) Corner.CHUNG else Corner.HONG
            return TiebreakerSummary(
                chungTurningPts = chungTurn,
                hongTurningPts = hongTurn,
                autoWinner = winner,
                reason = "Tiebreaker: Turning kicks ($chungTurn vs $hongTurn pts)",
            )
        }

        // Criterion 2: Higher count of higher-value techniques (Spin Head -> Spin Body -> Head -> Body -> Punch)
        val comparisons = listOf(
            Triple(chung.tally.spinHeadCount, hong.tally.spinHeadCount, "${rules.spinningHeadPoints}-pt spin head"),
            Triple(chung.tally.spinTrunkCount, hong.tally.spinTrunkCount, "4-pt spin body"),
            Triple(chung.tally.headKickCount, hong.tally.headKickCount, "3-pt head kicks"),
            Triple(chung.tally.trunkKickCount, hong.tally.trunkKickCount, "2-pt body kicks"),
            Triple(chung.tally.punchCount, hong.tally.punchCount, "1-pt punches"),
        )
        for ((c, h, label) in comparisons) {
            if (c != h) {
                val winner = if (c > h) Corner.CHUNG else Corner.HONG
                return TiebreakerSummary(
                    chungTurningPts = chungTurn,
                    hongTurningPts = hongTurn,
                    autoWinner = winner,
                    reason = "Tiebreaker: More $label ($c vs $h)",
                )
            }
        }

        // Criterion 3: Fewer Gam-jeoms received in the round
        if (chung.gamJeoms != hong.gamJeoms) {
            val winner = if (chung.gamJeoms < hong.gamJeoms) Corner.CHUNG else Corner.HONG
            return TiebreakerSummary(
                chungTurningPts = chungTurn,
                hongTurningPts = hongTurn,
                autoWinner = winner,
                reason = "Tiebreaker: Fewer Gam-jeoms ($chung.gamJeoms vs $hong.gamJeoms)"
                    .replace("$chung.gamJeoms", chung.gamJeoms.toString())
                    .replace("$hong.gamJeoms", hong.gamJeoms.toString()),
            )
        }

        // Criterion 4: Referee superiority decision (Woo-se-gi-rok)
        return TiebreakerSummary(
            chungTurningPts = chungTurn,
            hongTurningPts = hongTurn,
            autoWinner = null,
            reason = "Completely tied — Select referee superiority winner",
        )
    }

    fun finalizeRound(
        state: MatchUiState,
        winner: Corner,
        method: WinMethod,
        detail: String,
    ): MatchUiState {
        val record = RoundRecord(
            roundNumber = state.currentRound,
            chungScore = state.chung.score,
            hongScore = state.hong.score,
            chungGamJeoms = state.chung.gamJeoms,
            hongGamJeoms = state.hong.gamJeoms,
            winner = winner,
            method = method,
            detail = detail,
        )

        val newChungWins = state.chungRoundWins + if (winner == Corner.CHUNG) 1 else 0
        val newHongWins = state.hongRoundWins + if (winner == Corner.HONG) 1 else 0
        val updatedRounds = state.completedRounds + record

        val isMatchDecided = newChungWins >= state.rules.roundsToWin ||
            newHongWins >= state.rules.roundsToWin ||
            state.currentRound >= state.rules.totalRounds

        val event = ScoreEvent(
            id = state.nextEventId,
            roundNumber = state.currentRound,
            remainingMillis = state.remainingMillis,
            corner = winner,
            targetCorner = winner,
            description = "ROUND ${state.currentRound} WINNER: ${state.athleteName(winner)} (${method.code})",
            deltaLabel = method.code,
            pointsAwarded = 0,
        )

        return state.copy(
            chungRoundWins = newChungWins,
            hongRoundWins = newHongWins,
            completedRounds = updatedRounds,
            events = state.events + event,
            nextEventId = state.nextEventId + 1,
            phase = MatchPhase.RoundEnded(record = record, isMatchDecided = isMatchDecided),
            statusBanner = "${state.athleteName(winner)} WINS ROUND ${state.currentRound} (${method.code})",
            isAlertWarningActive = method == WinMethod.PUN || method == WinMethod.PTG,
        )
    }

    fun createSnapshot(state: MatchUiState): MatchSnapshot = MatchSnapshot(
        currentRound = state.currentRound,
        remainingMillis = state.remainingMillis,
        chung = state.chung,
        hong = state.hong,
        chungRoundWins = state.chungRoundWins,
        hongRoundWins = state.hongRoundWins,
        completedRounds = state.completedRounds,
        events = state.events,
        phase = state.phase,
        statusBanner = state.statusBanner,
    )

    fun restoreSnapshot(state: MatchUiState, snapshot: MatchSnapshot): MatchUiState = state.copy(
        currentRound = snapshot.currentRound,
        remainingMillis = snapshot.remainingMillis,
        chung = snapshot.chung,
        hong = snapshot.hong,
        chungRoundWins = snapshot.chungRoundWins,
        hongRoundWins = snapshot.hongRoundWins,
        completedRounds = snapshot.completedRounds,
        events = snapshot.events,
        phase = if (snapshot.phase is MatchPhase.Running) MatchPhase.Paused else snapshot.phase,
        statusBanner = "Last action undone",
        isAlertWarningActive = false,
        lastBurstCorner = null,
        lastBurstLabel = null,
    )

    fun formatClock(millis: Long, showTenthsUnderTen: Boolean = true): String {
        val clamped = millis.coerceAtLeast(0L)
        if (showTenthsUnderTen && clamped in 1L..10_000L) {
            val totalTenths = clamped / 100L
            val secs = totalTenths / 10L
            val tenths = totalTenths % 10L
            return "0:%02d.%d".format(secs, tenths)
        }
        val totalSeconds = (clamped + 999L) / 1000L
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "%d:%02d".format(mins, secs)
    }

    fun formatEventClock(millis: Long): String {
        val clamped = millis.coerceAtLeast(0L)
        val totalTenths = clamped / 100L
        val mins = totalTenths / 600L
        val secs = (totalTenths % 600L) / 10L
        val tenths = totalTenths % 10L
        return if (clamped < 10_000L) {
            "0:%02d.%d".format(secs, tenths)
        } else {
            "%d:%02d".format(mins, secs)
        }
    }
}
