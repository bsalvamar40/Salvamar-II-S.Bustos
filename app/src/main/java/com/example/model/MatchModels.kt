package com.example.model

enum class AppTab {
    MATCH,
    SYNC,
    HISTORY,
    RULES,
}

enum class Corner(val label: String) {
    CHUNG("CHUNG"),
    HONG("HONG");

    fun opponent(): Corner = if (this == CHUNG) HONG else CHUNG
}

enum class TechniqueType(
    val shortLabel: String,
    val fullName: String,
    val isTurning: Boolean,
) {
    PUNCH("Punch", "Straight Punch to Trunk", false),
    TRUNK_KICK("Body", "Kick to Trunk Protector", false),
    HEAD_KICK("Head", "Kick to Head", false),
    SPIN_TRUNK("Spin Body", "Turning Kick to Trunk", true),
    SPIN_HEAD("Spin Head", "Turning Kick to Head", true),
}

enum class GamJeomReason(
    val shortLabel: String,
    val description: String,
    val isPassivity: Boolean,
) {
    OUT_OF_BOUNDS("Out of Bounds", "Crossing the boundary line", true),
    FALLING("Falling Down", "Intentionally falling to avoid attack", true),
    AVOIDING("Avoiding / Stalling", "Refusing to engage or running away", true),
    GRABBING("Grabbing", "Holding or grabbing opponent", false),
    PUSHING("Pushing", "Pushing opponent out of bounds or illegally", false),
    ILLEGAL_STRIKE("Illegal Attack", "Kicking below waist or after Kal-yeo", false),
    UNSPECIFIED("Gam-jeom", "Prohibited act (unspecified)", true),
}

enum class LastTenSecondsPenaltyMode(val title: String, val subtitle: String) {
    ALL_GAM_JEOMS(
        title = "All Gam-jeoms (+2 pts)",
        subtitle = "Any penalty under 10.0s awards 2 pts automatically",
    ),
    PASSIVITY_ONLY(
        title = "Passivity Only (WT Art. 12.3.5.1)",
        subtitle = "Out of bounds, falling, or avoiding under 10.0s = +2 pts",
    ),
    OFF(
        title = "Standard (+1 pt always)",
        subtitle = "Disable automated 2-point final-10s penalty",
    ),
}

enum class WinMethod(val code: String, val title: String) {
    PTF("PTF", "Final Score"),
    PTG("PTG", "Point Gap"),
    PUN("PUN", "5 Gam-jeoms (Penalty Limit)"),
    SUP("SUP", "Superiority / Tiebreaker"),
    RSC("RSC", "Referee Stops Contest"),
}

data class MatchRules(
    val roundDurationSeconds: Int = 120,
    val restDurationSeconds: Int = 60,
    val totalRounds: Int = 3,
    val pointGap: Int = 15, // 15 (WT updated), 12 (legacy), or 0 (disabled)
    val spinningHeadPoints: Int = 6, // 6 (WT updated), or 5 (legacy)
    val gamJeomLimit: Int = 5,
    val lastTenSecondsMode: LastTenSecondsPenaltyMode = LastTenSecondsPenaltyMode.ALL_GAM_JEOMS,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    fun pointsFor(technique: TechniqueType): Int = when (technique) {
        TechniqueType.PUNCH -> 1
        TechniqueType.TRUNK_KICK -> 2
        TechniqueType.HEAD_KICK -> 3
        TechniqueType.SPIN_TRUNK -> 4
        TechniqueType.SPIN_HEAD -> spinningHeadPoints
    }

    val roundsToWin: Int get() = (totalRounds / 2) + 1
}

data class TechniqueTally(
    val punchCount: Int = 0,
    val trunkKickCount: Int = 0,
    val headKickCount: Int = 0,
    val spinTrunkCount: Int = 0,
    val spinHeadCount: Int = 0,
) {
    fun increment(technique: TechniqueType): TechniqueTally = when (technique) {
        TechniqueType.PUNCH -> copy(punchCount = punchCount + 1)
        TechniqueType.TRUNK_KICK -> copy(trunkKickCount = trunkKickCount + 1)
        TechniqueType.HEAD_KICK -> copy(headKickCount = headKickCount + 1)
        TechniqueType.SPIN_TRUNK -> copy(spinTrunkCount = spinTrunkCount + 1)
        TechniqueType.SPIN_HEAD -> copy(spinHeadCount = spinHeadCount + 1)
    }

    fun turningPoints(spinningHeadPoints: Int): Int =
        (spinTrunkCount * 4) + (spinHeadCount * spinningHeadPoints)
}

data class CornerRoundState(
    val score: Int = 0,
    val gamJeoms: Int = 0,
    val tally: TechniqueTally = TechniqueTally(),
)

data class ScoreEvent(
    val id: Long,
    val roundNumber: Int,
    val remainingMillis: Long,
    val corner: Corner,
    val description: String,
    val deltaLabel: String,
    val pointsAwarded: Int,
    val isGamJeom: Boolean = false,
    val isTwoPointPenalty: Boolean = false,
    val gamJeomReason: GamJeomReason? = null,
    val targetCorner: Corner = corner,
)

data class RoundRecord(
    val roundNumber: Int,
    val chungScore: Int,
    val hongScore: Int,
    val chungGamJeoms: Int,
    val hongGamJeoms: Int,
    val winner: Corner,
    val method: WinMethod,
    val detail: String,
)

data class TiebreakerSummary(
    val chungTurningPts: Int,
    val hongTurningPts: Int,
    val autoWinner: Corner?,
    val reason: String,
)

sealed interface MatchPhase {
    data object Ready : MatchPhase
    data object Running : MatchPhase
    data object Paused : MatchPhase
    data class RoundEnded(
        val record: RoundRecord,
        val isMatchDecided: Boolean,
    ) : MatchPhase
    data class TiebreakerRequired(
        val summary: TiebreakerSummary,
    ) : MatchPhase
    data class Resting(
        val nextRound: Int,
        val restRemainingMillis: Long,
    ) : MatchPhase
    data class MatchFinished(
        val winner: Corner,
        val finalMethod: WinMethod,
        val summaryText: String,
    ) : MatchPhase
}

data class MatchUiState(
    val chungName: String = "CHUNG",
    val hongName: String = "HONG",
    val division: String = "Senior Sparring",
    val rules: MatchRules = MatchRules(),
    val currentRound: Int = 1,
    val remainingMillis: Long = 120_000L,
    val chung: CornerRoundState = CornerRoundState(),
    val hong: CornerRoundState = CornerRoundState(),
    val chungRoundWins: Int = 0,
    val hongRoundWins: Int = 0,
    val completedRounds: List<RoundRecord> = emptyList(),
    val events: List<ScoreEvent> = emptyList(),
    val phase: MatchPhase = MatchPhase.Ready,
    val nextEventId: Long = 1L,
    val matchSaved: Boolean = false,
    val lastBurstCorner: Corner? = null,
    val lastBurstLabel: String? = null,
    val lastBurstTimestamp: Long = 0L,
    val statusBanner: String? = null,
    val isAlertWarningActive: Boolean = false,
    val activeTab: AppTab = AppTab.MATCH,
    val undoStackSize: Int = 0,
    val activeAlertId: Long = 0L,
    val activeAlertType: String? = null,
    val activeAlertTitle: String? = null,
    val activeAlertSubtitle: String? = null,
) {
    val isUnderTenSeconds: Boolean
        get() = remainingMillis in 1L..10_000L

    val isTimerFlashingZone: Boolean
        get() = remainingMillis in 1L..10_000L &&
            (phase is MatchPhase.Running || phase is MatchPhase.Paused || phase is MatchPhase.Ready)

    val isGamJeomTwoPointActive: Boolean
        get() = isUnderTenSeconds && rules.lastTenSecondsMode != LastTenSecondsPenaltyMode.OFF

    val totalChungGamJeoms: Int
        get() = completedRounds.sumOf { it.chungGamJeoms } + chung.gamJeoms

    val totalHongGamJeoms: Int
        get() = completedRounds.sumOf { it.hongGamJeoms } + hong.gamJeoms

    val currentEventLog: ScoreEvent?
        get() = events.lastOrNull()

    fun athleteName(corner: Corner): String = if (corner == Corner.CHUNG) chungName else hongName
}

data class MatchSnapshot(
    val currentRound: Int,
    val remainingMillis: Long,
    val chung: CornerRoundState,
    val hong: CornerRoundState,
    val chungRoundWins: Int,
    val hongRoundWins: Int,
    val completedRounds: List<RoundRecord>,
    val events: List<ScoreEvent>,
    val phase: MatchPhase,
    val statusBanner: String?,
)
