package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.TkdRulesEngine
import com.example.model.Corner
import com.example.model.GamJeomReason
import com.example.model.MatchPhase
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.example.ui.components.ArenaDisplayDialog
import com.example.ui.components.ArenaDisplaySnapshot
import com.example.ui.components.CornerScoreCard
import com.example.ui.components.EditFightersDialog
import com.example.ui.components.GamJeomReasonSheet
import com.example.ui.components.KeepScreenOnEffect
import com.example.ui.components.MatchFinishedDialog
import com.example.ui.components.MatchLogSheet
import com.example.ui.components.RoundEndedDialog
import com.example.ui.components.TiebreakerDialog
import com.example.ui.components.TimerHeroBanner
import com.example.ui.components.TournamentAlertOverlay
import com.example.ui.components.TournamentVisualAlert
import com.example.ui.components.VisualAlertType
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.HongBright
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun LiveMatchScreen(
    state: MatchUiState,
    onToggleTimer: () -> Unit,
    onResetClock: () -> Unit,
    onAdjustClockMillis: (Long) -> Unit,
    onScoreTechnique: (Corner, TechniqueType) -> Unit,
    onAddGamJeom: (Corner) -> Unit,
    onTagLastGamJeomReason: (GamJeomReason) -> Unit,
    onManualAdjust: (Corner, Int) -> Unit,
    onUndo: () -> Unit,
    onSwapCorners: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onUpdateFighters: (String, String, String) -> Unit,
    onSelectTiebreakerWinner: (Corner) -> Unit,
    onProceedRoundEnd: () -> Unit,
    onSkipRest: () -> Unit,
    onRematch: () -> Unit,
    onNewMatch: () -> Unit,
    onViewHistory: () -> Unit,
    onDeclareRsc: (Corner) -> Unit,
    activeRingCode: String? = null,
    onOpenSync: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    KeepScreenOnEffect()
    var showEditFighters by remember { mutableStateOf(false) }
    var showReasonSheet by remember { mutableStateOf(false) }
    var showLogSheet by remember { mutableStateOf(false) }
    var showRscMenu by remember { mutableStateOf(false) }
    var showFullscreenDisplay by remember { mutableStateOf(false) }

    val chungLeading = state.chung.score > state.hong.score
    val hongLeading = state.hong.score > state.chung.score
    val lastEvent = state.currentEventLog

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ArenaVoid, Color(0xFF0A1220), ArenaVoid),
                ),
            ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedWide = maxWidth >= 700.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                // Top Arena Header Bar
                TopArenaBar(
                    state = state,
                    activeRingCode = activeRingCode,
                    onOpenSync = onOpenSync,
                    onOpenDisplay = { showFullscreenDisplay = true },
                    onToggleSound = onToggleSound,
                    onToggleHaptics = onToggleHaptics,
                    onSwapCorners = onSwapCorners,
                    onEditFighters = { showEditFighters = true },
                    showRscMenu = showRscMenu,
                    onToggleRscMenu = { showRscMenu = it },
                    onDeclareRsc = onDeclareRsc,
                    onNewMatch = onNewMatch,
                )

                Spacer(Modifier.height(8.dp))

                if (isExpandedWide) {
                    // Tablet / Landscape Olympic Arena Wall Layout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        CornerScoreCard(
                            corner = Corner.CHUNG,
                            athleteName = state.chungName,
                            cornerState = state.chung,
                            roundWins = state.chungRoundWins,
                            rules = state.rules,
                            isTwoPointPenaltyWindow = state.isGamJeomTwoPointActive,
                            isLeading = chungLeading,
                            lastBurstLabel = if (state.lastBurstCorner == Corner.CHUNG) state.lastBurstLabel else null,
                            lastBurstTimestamp = if (state.lastBurstCorner == Corner.CHUNG) state.lastBurstTimestamp else 0L,
                            onScoreTechnique = { onScoreTechnique(Corner.CHUNG, it) },
                            onAddGamJeom = { onAddGamJeom(Corner.CHUNG) },
                            onManualMinusOne = { onManualAdjust(Corner.CHUNG, -1) },
                            onEditName = { showEditFighters = true },
                            modifier = Modifier.weight(1f),
                        )

                        Column(
                            modifier = Modifier.weight(1.1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TimerHeroBanner(
                                state = state,
                                onToggleTimer = onToggleTimer,
                                onResetClock = onResetClock,
                                onAdjustClockMillis = onAdjustClockMillis,
                                onSkipRest = onSkipRest,
                            )
                            ActionTickerBar(
                                state = state,
                                lastEventDescription = lastEvent?.description,
                                lastEventTime = lastEvent?.let { TkdRulesEngine.formatEventClock(it.remainingMillis) },
                                lastEventIsGamJeom = lastEvent?.isGamJeom == true,
                                lastEventIsTwoPt = lastEvent?.isTwoPointPenalty == true,
                                onUndo = onUndo,
                                onOpenLog = { showLogSheet = true },
                                onTagReason = { showReasonSheet = true },
                            )
                            RoundScoreChipsStrip(state = state)
                        }

                        CornerScoreCard(
                            corner = Corner.HONG,
                            athleteName = state.hongName,
                            cornerState = state.hong,
                            roundWins = state.hongRoundWins,
                            rules = state.rules,
                            isTwoPointPenaltyWindow = state.isGamJeomTwoPointActive,
                            isLeading = hongLeading,
                            lastBurstLabel = if (state.lastBurstCorner == Corner.HONG) state.lastBurstLabel else null,
                            lastBurstTimestamp = if (state.lastBurstCorner == Corner.HONG) state.lastBurstTimestamp else 0L,
                            onScoreTechnique = { onScoreTechnique(Corner.HONG, it) },
                            onAddGamJeom = { onAddGamJeom(Corner.HONG) },
                            onManualMinusOne = { onManualAdjust(Corner.HONG, -1) },
                            onEditName = { showEditFighters = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    // Phone / Compact Vertical Arena Layout
                    TimerHeroBanner(
                        state = state,
                        onToggleTimer = onToggleTimer,
                        onResetClock = onResetClock,
                        onAdjustClockMillis = onAdjustClockMillis,
                        onSkipRest = onSkipRest,
                    )

                    Spacer(Modifier.height(10.dp))

                    // Live Side-by-Side Scoreboard Deck
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        CornerScoreCard(
                            corner = Corner.CHUNG,
                            athleteName = state.chungName,
                            cornerState = state.chung,
                            roundWins = state.chungRoundWins,
                            rules = state.rules,
                            isTwoPointPenaltyWindow = state.isGamJeomTwoPointActive,
                            isLeading = chungLeading,
                            lastBurstLabel = if (state.lastBurstCorner == Corner.CHUNG) state.lastBurstLabel else null,
                            lastBurstTimestamp = if (state.lastBurstCorner == Corner.CHUNG) state.lastBurstTimestamp else 0L,
                            onScoreTechnique = { onScoreTechnique(Corner.CHUNG, it) },
                            onAddGamJeom = { onAddGamJeom(Corner.CHUNG) },
                            onManualMinusOne = { onManualAdjust(Corner.CHUNG, -1) },
                            onEditName = { showEditFighters = true },
                            modifier = Modifier.weight(1f),
                        )

                        CornerScoreCard(
                            corner = Corner.HONG,
                            athleteName = state.hongName,
                            cornerState = state.hong,
                            roundWins = state.hongRoundWins,
                            rules = state.rules,
                            isTwoPointPenaltyWindow = state.isGamJeomTwoPointActive,
                            isLeading = hongLeading,
                            lastBurstLabel = if (state.lastBurstCorner == Corner.HONG) state.lastBurstLabel else null,
                            lastBurstTimestamp = if (state.lastBurstCorner == Corner.HONG) state.lastBurstTimestamp else 0L,
                            onScoreTechnique = { onScoreTechnique(Corner.HONG, it) },
                            onAddGamJeom = { onAddGamJeom(Corner.HONG) },
                            onManualMinusOne = { onManualAdjust(Corner.HONG, -1) },
                            onEditName = { showEditFighters = true },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    ActionTickerBar(
                        state = state,
                        lastEventDescription = lastEvent?.description,
                        lastEventTime = lastEvent?.let { TkdRulesEngine.formatEventClock(it.remainingMillis) },
                        lastEventIsGamJeom = lastEvent?.isGamJeom == true,
                        lastEventIsTwoPt = lastEvent?.isTwoPointPenalty == true,
                        onUndo = onUndo,
                        onOpenLog = { showLogSheet = true },
                        onTagReason = { showReasonSheet = true },
                    )

                    Spacer(Modifier.height(8.dp))

                    RoundScoreChipsStrip(state = state)
                }

                Spacer(Modifier.height(12.dp))
            }
        }

        // Full-screen non-blocking tournament audio/visual alert overlay
        val activeVisualAlert = remember(state.activeAlertId) {
            val typeStr = state.activeAlertType
            val title = state.activeAlertTitle
            val subtitle = state.activeAlertSubtitle
            if (state.activeAlertId > 0L && typeStr != null && title != null && subtitle != null) {
                val mappedType = runCatching { VisualAlertType.valueOf(typeStr) }.getOrNull()
                if (mappedType != null) {
                    TournamentVisualAlert(
                        id = state.activeAlertId,
                        type = mappedType,
                        title = title,
                        subtitle = subtitle,
                    )
                } else null
            } else null
        }

        TournamentAlertOverlay(
            alert = activeVisualAlert,
            isFinalTenActive = state.isTimerFlashingZone,
            isRunning = state.phase is MatchPhase.Running,
        )
    }

    // Dialogs & Sheets for automated WT match flow
    when (val phase = state.phase) {
        is MatchPhase.RoundEnded -> RoundEndedDialog(
            phase = phase,
            state = state,
            onContinue = onProceedRoundEnd,
            onUndo = onUndo,
        )
        is MatchPhase.TiebreakerRequired -> TiebreakerDialog(
            phase = phase,
            state = state,
            onSelectWinner = onSelectTiebreakerWinner,
        )
        is MatchPhase.MatchFinished -> MatchFinishedDialog(
            phase = phase,
            state = state,
            onRematch = onRematch,
            onNewMatch = onNewMatch,
            onViewHistory = onViewHistory,
        )
        else -> Unit
    }

    if (showEditFighters) {
        EditFightersDialog(
            initialChung = state.chungName,
            initialHong = state.hongName,
            initialDivision = state.division,
            onDismiss = { showEditFighters = false },
            onSave = { c, h, d ->
                onUpdateFighters(c, h, d)
                showEditFighters = false
            },
        )
    }

    if (showReasonSheet) {
        GamJeomReasonSheet(
            onSelectReason = onTagLastGamJeomReason,
            onDismiss = { showReasonSheet = false },
        )
    }

    if (showLogSheet) {
        MatchLogSheet(
            events = state.events,
            onDismiss = { showLogSheet = false },
        )
    }

    if (showFullscreenDisplay) {
        ArenaDisplayDialog(
            snapshot = ArenaDisplaySnapshot(
                division = state.division,
                badgeText = if (activeRingCode != null) "RING $activeRingCode · LIVE" else "ARENA DISPLAY",
                currentRound = state.currentRound,
                phaseLabel = state.phase::class.simpleName ?: "LIVE",
                remainingMillis = state.remainingMillis,
                chungName = state.chungName,
                chungScore = state.chung.score,
                chungGamJeoms = state.chung.gamJeoms,
                chungRoundWins = state.chungRoundWins,
                hongName = state.hongName,
                hongScore = state.hong.score,
                hongGamJeoms = state.hong.gamJeoms,
                hongRoundWins = state.hongRoundWins,
                gamJeomLimit = state.rules.gamJeomLimit,
                lastEventText = lastEvent?.description ?: state.statusBanner.orEmpty(),
            ),
            onDismiss = { showFullscreenDisplay = false },
        )
    }
}

@Composable
private fun TopArenaBar(
    state: MatchUiState,
    activeRingCode: String?,
    onOpenSync: () -> Unit,
    onOpenDisplay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onSwapCorners: () -> Unit,
    onEditFighters: () -> Unit,
    showRscMenu: Boolean,
    onToggleRscMenu: (Boolean) -> Unit,
    onDeclareRsc: (Corner) -> Unit,
    onNewMatch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onEditFighters)
                .padding(vertical = 2.dp, horizontal = 2.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.app_icon_foreground_1798033086192),
                contentDescription = "TKD Score emblem",
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "TKD SCORE",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        letterSpacing = 0.8.sp,
                        color = InkPrimary,
                        maxLines = 1,
                    )
                    if (activeRingCode != null) {
                        Surface(
                            onClick = onOpenSync,
                            shape = RoundedCornerShape(999.dp),
                            color = SuccessGreen.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, SuccessGreen),
                        ) {
                            Text(
                                text = "SYNC $activeRingCode",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = state.division,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenDisplay,
                modifier = Modifier.testTag("open_tablet_display_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = "Fullscreen scoreboard display",
                    tint = GoldAmber,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onToggleSound,
                modifier = Modifier.testTag("toggle_sound_button"),
            ) {
                Icon(
                    imageVector = if (state.rules.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                    contentDescription = "Toggle audio cue",
                    tint = if (state.rules.soundEnabled) SuccessGreen else InkMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onToggleHaptics,
                modifier = Modifier.testTag("toggle_haptics_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Vibration,
                    contentDescription = "Toggle haptics",
                    tint = if (state.rules.hapticsEnabled) GoldAmber else InkMuted,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onSwapCorners,
                modifier = Modifier.testTag("swap_corners_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = "Swap corners",
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box {
                IconButton(
                    onClick = { onToggleRscMenu(true) },
                    modifier = Modifier.testTag("match_actions_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = "Match stop and reset options",
                        tint = InkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = showRscMenu,
                    onDismissRequest = { onToggleRscMenu(false) },
                ) {
                    DropdownMenuItem(
                        text = { Text("Declare RSC: ${state.chungName} wins round") },
                        onClick = {
                            onToggleRscMenu(false)
                            onDeclareRsc(Corner.CHUNG)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Declare RSC: ${state.hongName} wins round") },
                        onClick = {
                            onToggleRscMenu(false)
                            onDeclareRsc(Corner.HONG)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Reset entire match") },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            onToggleRscMenu(false)
                            onNewMatch()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionTickerBar(
    state: MatchUiState,
    lastEventDescription: String?,
    lastEventTime: String?,
    lastEventIsGamJeom: Boolean,
    lastEventIsTwoPt: Boolean,
    onUndo: () -> Unit,
    onOpenLog: () -> Unit,
    onTagReason: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onOpenLog,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("action_ticker_bar"),
            shape = RoundedCornerShape(12.dp),
            color = if (lastEventIsTwoPt) CriticalRed.copy(alpha = 0.2f) else ArenaSurface,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    lastEventIsTwoPt -> CriticalRed
                    lastEventIsGamJeom -> GoldAmber.copy(alpha = 0.7f)
                    else -> ArenaBorder
                },
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = "Open match log",
                        tint = if (lastEventIsGamJeom) GoldAmber else InkMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lastEventDescription != null && lastEventTime != null) {
                            "$lastEventTime · $lastEventDescription"
                        } else {
                            "Tap scores or Gam-jeom · Log ready"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            lastEventIsTwoPt -> GoldAmber
                            lastEventIsGamJeom -> GoldAmber
                            else -> InkSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (lastEventIsGamJeom) {
                    Surface(
                        onClick = onTagReason,
                        shape = RoundedCornerShape(8.dp),
                        color = GoldAmber.copy(alpha = 0.22f),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .testTag("tag_gj_reason_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tag,
                                contentDescription = "Tag Gam-jeom reason",
                                tint = GoldAmber,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "REASON",
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = GoldAmber,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            onClick = onUndo,
            enabled = state.undoStackSize > 0,
            modifier = Modifier
                .height(48.dp)
                .testTag("undo_button"),
            shape = RoundedCornerShape(12.dp),
            color = if (state.undoStackSize > 0) ArenaSurfaceElevated else ArenaSurface.copy(alpha = 0.5f),
            border = BorderStroke(
                1.dp,
                if (state.undoStackSize > 0) ArenaBorder else ArenaBorder.copy(alpha = 0.4f),
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo last action",
                    tint = if (state.undoStackSize > 0) InkPrimary else InkMuted,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "UNDO",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (state.undoStackSize > 0) InkPrimary else InkMuted,
                )
            }
        }
    }
}

@Composable
private fun RoundScoreChipsStrip(state: MatchUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(state.rules.totalRounds) { idx ->
            val roundNum = idx + 1
            val completed = state.completedRounds.find { it.roundNumber == roundNum }
            val isCurrent = state.currentRound == roundNum && completed == null
            val borderColor = when {
                completed != null -> if (completed.winner == Corner.CHUNG) ChungBright else HongBright
                isCurrent -> GoldAmber
                else -> ArenaBorder
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = if (isCurrent) ArenaSurfaceElevated else ArenaSurface,
                border = BorderStroke(1.dp, borderColor.copy(alpha = if (isCurrent || completed != null) 0.9f else 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (completed != null) "R$roundNum · ${completed.method.code}" else "ROUND $roundNum",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isCurrent) GoldAmber else InkMuted,
                    )
                    Text(
                        text = when {
                            completed != null -> "${completed.chungScore} – ${completed.hongScore}"
                            isCurrent -> "${state.chung.score} – ${state.hong.score}"
                            else -> "— : —"
                        },
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = if (completed != null || isCurrent) InkPrimary else InkMuted,
                    )
                }
            }
        }
    }
}
