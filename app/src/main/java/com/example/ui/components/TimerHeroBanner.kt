package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.TkdRulesEngine
import com.example.model.LastTenSecondsPenaltyMode
import com.example.model.MatchPhase
import com.example.model.MatchUiState
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaSurfaceHigh
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CriticalRedDeep
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.GoldAmberSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun TimerHeroBanner(
    state: MatchUiState,
    onToggleTimer: () -> Unit,
    onResetClock: () -> Unit,
    onAdjustClockMillis: (Long) -> Unit,
    onSkipRest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFlashingZone = state.isTimerFlashingZone
    val isRunning = state.phase is MatchPhase.Running
    val isResting = state.phase is MatchPhase.Resting

    val infiniteTransition = rememberInfiniteTransition(label = "final_ten_flash")
    val flashPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isRunning) 280 else 560,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flash_pulse",
    )

    val activeBorderColor = when {
        isFlashingZone -> lerp(CriticalRed, GoldAmber, flashPulse)
        isResting -> ChungBright
        isRunning -> SuccessGreen
        else -> ArenaBorder
    }

    val containerBgBrush = when {
        isFlashingZone -> Brush.verticalGradient(
            colors = listOf(
                CriticalRedDeep.copy(alpha = 0.55f + (flashPulse * 0.42f)),
                ArenaSurface.copy(alpha = 0.96f),
            ),
        )
        isResting -> Brush.verticalGradient(
            colors = listOf(ChungBright.copy(alpha = 0.22f), ArenaSurface),
        )
        else -> Brush.verticalGradient(
            colors = listOf(ArenaSurfaceElevated, ArenaSurface),
        )
    }

    val clockTextColor by animateColorAsState(
        targetValue = when {
            isFlashingZone -> if (flashPulse > 0.45f) GoldAmberSoft else Color.White
            isResting -> ChungBright
            state.phase is MatchPhase.Paused -> GoldAmberSoft
            else -> InkPrimary
        },
        animationSpec = tween(durationMillis = 120),
        label = "clock_color",
    )

    val formattedTime = when (val phase = state.phase) {
        is MatchPhase.Resting -> TkdRulesEngine.formatClock(phase.restRemainingMillis, showTenthsUnderTen = false)
        else -> TkdRulesEngine.formatClock(state.remainingMillis, showTenthsUnderTen = true)
    }

    val statusLabel = when (val phase = state.phase) {
        MatchPhase.Ready -> "READY · R${state.currentRound}"
        MatchPhase.Running -> if (isFlashingZone) "FINAL 10s!" else "LIVE · R${state.currentRound}"
        MatchPhase.Paused -> "KAL-YEO · PAUSED"
        is MatchPhase.Resting -> "REST · NEXT R${phase.nextRound}"
        is MatchPhase.RoundEnded -> "ROUND ${phase.record.roundNumber} ENDED"
        is MatchPhase.TiebreakerRequired -> "TIEBREAKER"
        is MatchPhase.MatchFinished -> "MATCH COMPLETE"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("timer_hero_card"),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(if (isFlashingZone) 2.5.dp else 1.dp, activeBorderColor),
    ) {
        Column(
            modifier = Modifier
                .background(containerBgBrush)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top badge row: Round status + Rules active pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .alpha(if (isRunning || isFlashingZone) (0.45f + 0.55f * flashPulse) else 1f)
                            .background(
                                when {
                                    isFlashingZone -> CriticalRed
                                    isRunning -> SuccessGreen
                                    isResting -> ChungBright
                                    else -> GoldAmber
                                },
                            ),
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isFlashingZone) GoldAmberSoft else InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Active rule indicator chip
                val ruleChipText = buildString {
                    if (state.rules.pointGap > 0) append("${state.rules.pointGap} PTG") else append("NO GAP")
                    append(" · ")
                    append("${state.rules.gamJeomLimit} GJ")
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ArenaVoid.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ArenaBorder),
                ) {
                    Text(
                        text = ruleChipText,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Monumental Timer Digits
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formattedTime,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isFlashingZone) 56.sp else 54.sp,
                    letterSpacing = 1.sp,
                    color = clockTextColor,
                    maxLines = 1,
                    modifier = Modifier.testTag("match_timer_text"),
                )
            }

            // Flashing final 10-second 2-point Gam-jeom warning pill
            AnimatedVisibility(
                visible = isFlashingZone && state.rules.lastTenSecondsMode != LastTenSecondsPenaltyMode.OFF,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .testTag("final_ten_warning_banner"),
                    shape = RoundedCornerShape(999.dp),
                    color = lerp(CriticalRed, GoldAmber, flashPulse * 0.65f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Final 10 seconds penalty alert",
                            tint = ArenaVoid,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (state.rules.lastTenSecondsMode == LastTenSecondsPenaltyMode.PASSIVITY_ONLY) {
                                stringResource(R.string.label_final_10s_passivity)
                            } else {
                                stringResource(R.string.label_final_10s_banner)
                            },
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            letterSpacing = 0.8.sp,
                            color = ArenaVoid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Timer Controls Row
            if (isResting) {
                Button(
                    onClick = onSkipRest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("skip_rest_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChungBright,
                        contentColor = InkPrimary,
                    ),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_skip_rest),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Quick clock adjust (-10s)
                    ClockAdjustChip(
                        label = "−10s",
                        onClick = { onAdjustClockMillis(-10_000L) },
                        testTag = "clock_minus_10s",
                    )
                    ClockAdjustChip(
                        label = "−1s",
                        onClick = { onAdjustClockMillis(-1_000L) },
                        testTag = "clock_minus_1s",
                    )

                    // Center Play / Pause Button
                    Button(
                        onClick = onToggleTimer,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("timer_toggle_button"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isRunning -> GoldAmber
                                isFlashingZone -> CriticalRed
                                else -> SuccessGreen
                            },
                            contentColor = if (isRunning) ArenaVoid else Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isRunning) "Pause timer" else "Start timer",
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when (state.phase) {
                                MatchPhase.Running -> stringResource(R.string.action_pause)
                                MatchPhase.Paused -> stringResource(R.string.action_resume)
                                else -> stringResource(R.string.action_start)
                            },
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                        )
                    }

                    ClockAdjustChip(
                        label = "+1s",
                        onClick = { onAdjustClockMillis(1_000L) },
                        testTag = "clock_plus_1s",
                    )

                    FilledTonalIconButton(
                        onClick = onResetClock,
                        modifier = Modifier.testTag("clock_reset_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ArenaSurfaceHigh,
                            contentColor = InkSecondary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_reset),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Optional compact progress bar of the round
            if (!isResting && state.rules.roundDurationSeconds > 0) {
                val maxMs = (state.rules.roundDurationSeconds * 1000L).coerceAtLeast(1L)
                val progress = (state.remainingMillis.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(ArenaVoid.copy(alpha = 0.7f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                when {
                                    isFlashingZone -> CriticalRed
                                    isRunning -> SuccessGreen
                                    else -> InkMuted
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockAdjustChip(
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = ArenaSurfaceHigh,
        border = BorderStroke(1.dp, ArenaBorder),
    ) {
        Box(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = InkSecondary,
                maxLines = 1,
            )
        }
    }
}
