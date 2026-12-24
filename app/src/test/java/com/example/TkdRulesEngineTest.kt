package com.example

import com.example.domain.TkdRulesEngine
import com.example.model.Corner
import com.example.model.GamJeomReason
import com.example.model.LastTenSecondsPenaltyMode
import com.example.model.MatchPhase
import com.example.model.MatchRules
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.example.model.WinMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TkdRulesEngineTest {

    @Test
    fun `normal gam-jeom above 10 seconds awards 1 point to opponent`() {
        val state = MatchUiState(remainingMillis = 45_000L)
        val after = TkdRulesEngine.applyGamJeom(state, Corner.CHUNG)

        assertEquals(1, after.chung.gamJeoms)
        assertEquals(0, after.chung.score)
        assertEquals(1, after.hong.score)
        assertFalse(after.events.last().isTwoPointPenalty)
    }

    @Test
    fun `gam-jeom under 10 seconds automatically awards 2 points and counts 1 gam-jeom`() {
        val state = MatchUiState(remainingMillis = 8_400L)
        val after = TkdRulesEngine.applyGamJeom(state, Corner.HONG)

        assertEquals(1, after.hong.gamJeoms)
        assertEquals(2, after.chung.score)
        assertEquals(0, after.hong.score)
        assertTrue(after.events.last().isTwoPointPenalty)
        assertTrue(after.isUnderTenSeconds)
    }

    @Test
    fun `passivity-only mode awards 2 points for out of bounds and 1 point for grabbing under 10s`() {
        val rules = MatchRules(lastTenSecondsMode = LastTenSecondsPenaltyMode.PASSIVITY_ONLY)
        val state = MatchUiState(remainingMillis = 5_000L, rules = rules)

        val passivePenalty = TkdRulesEngine.applyGamJeom(state, Corner.CHUNG, GamJeomReason.OUT_OF_BOUNDS)
        assertEquals(2, passivePenalty.hong.score)
        assertEquals(1, passivePenalty.chung.gamJeoms)

        val grabPenalty = TkdRulesEngine.applyGamJeom(state, Corner.CHUNG, GamJeomReason.GRABBING)
        assertEquals(1, grabPenalty.hong.score)
        assertEquals(1, grabPenalty.chung.gamJeoms)
    }

    @Test
    fun `five gam-jeoms automatically stops the round with PUN victory`() {
        var state = MatchUiState(remainingMillis = 60_000L)
        repeat(5) {
            state = TkdRulesEngine.applyGamJeom(state, Corner.CHUNG)
        }

        val phase = state.phase as MatchPhase.RoundEnded
        assertEquals(Corner.HONG, phase.record.winner)
        assertEquals(WinMethod.PUN, phase.record.method)
        assertEquals(1, state.hongRoundWins)
    }

    @Test
    fun `15 point gap automatically stops the round with PTG victory`() {
        var state = MatchUiState(remainingMillis = 90_000L)
        state = TkdRulesEngine.applyTechnique(state, Corner.CHUNG, TechniqueType.SPIN_HEAD) // 6
        state = TkdRulesEngine.applyTechnique(state, Corner.CHUNG, TechniqueType.SPIN_HEAD) // 12
        state = TkdRulesEngine.applyTechnique(state, Corner.CHUNG, TechniqueType.HEAD_KICK) // 15

        val phase = state.phase as MatchPhase.RoundEnded
        assertEquals(Corner.CHUNG, phase.record.winner)
        assertEquals(WinMethod.PTG, phase.record.method)
        assertEquals(15, state.chung.score)
    }

    @Test
    fun `tiebreaker prefers turning kicks over standard kicks`() {
        var state = MatchUiState(remainingMillis = 1_000L)
        state = TkdRulesEngine.applyTechnique(state, Corner.CHUNG, TechniqueType.SPIN_TRUNK) // 4 turning pts
        state = TkdRulesEngine.applyTechnique(state, Corner.HONG, TechniqueType.TRUNK_KICK) // 2
        state = TkdRulesEngine.applyTechnique(state, Corner.HONG, TechniqueType.TRUNK_KICK) // 4

        val expired = TkdRulesEngine.resolveRoundTimeExpired(state)
        val phase = expired.phase as MatchPhase.RoundEnded
        assertEquals(Corner.CHUNG, phase.record.winner)
        assertEquals(WinMethod.SUP, phase.record.method)
    }

    @Test
    fun `clock formatting shows tenths under 10 seconds`() {
        assertEquals("2:00", TkdRulesEngine.formatClock(120_000L))
        assertEquals("0:11", TkdRulesEngine.formatClock(10_500L))
        assertEquals("0:09.4", TkdRulesEngine.formatClock(9_450L))
        assertEquals("0:00.8", TkdRulesEngine.formatClock(850L))
        assertEquals("0:00", TkdRulesEngine.formatClock(0L))
    }

    @Test
    fun `undo restores previous score, gam-jeom, and active phase`() {
        val initial = MatchUiState(remainingMillis = 8_000L)
        val snap = TkdRulesEngine.createSnapshot(initial)
        val modified = TkdRulesEngine.applyGamJeom(initial, Corner.CHUNG)
        assertEquals(2, modified.hong.score)
        assertEquals(1, modified.chung.gamJeoms)

        val restored = TkdRulesEngine.restoreSnapshot(modified, snap)
        assertEquals(0, restored.hong.score)
        assertEquals(0, restored.chung.gamJeoms)
    }
}
