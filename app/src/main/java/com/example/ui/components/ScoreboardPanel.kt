package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Corner
import com.example.model.CornerRoundState
import com.example.model.MatchRules
import com.example.model.TechniqueType
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.ChungContainer
import com.example.ui.theme.ChungDeep
import com.example.ui.theme.ChungPrimary
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.GoldAmberSoft
import com.example.ui.theme.HongBright
import com.example.ui.theme.HongContainer
import com.example.ui.theme.HongDeep
import com.example.ui.theme.HongPrimary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay

@Composable
fun CornerScoreCard(
    corner: Corner,
    athleteName: String,
    cornerState: CornerRoundState,
    roundWins: Int,
    rules: MatchRules,
    isTwoPointPenaltyWindow: Boolean,
    isLeading: Boolean,
    lastBurstLabel: String?,
    lastBurstTimestamp: Long,
    onScoreTechnique: (TechniqueType) -> Unit,
    onAddGamJeom: () -> Unit,
    onManualMinusOne: () -> Unit,
    onEditName: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChung = corner == Corner.CHUNG
    val primaryColor = if (isChung) ChungBright else HongBright
    val solidAccent = if (isChung) ChungPrimary else HongPrimary
    val deepColor = if (isChung) ChungDeep else HongDeep
    val containerColor = if (isChung) ChungContainer else HongContainer
    val prefixTag = if (isChung) "chung" else "hong"

    // Transient floating burst badge (+2 BODY, GJ +2 PTS!)
    var showBurst by remember { mutableStateOf(false) }
    LaunchedEffect(lastBurstTimestamp) {
        if (lastBurstLabel != null && lastBurstTimestamp > 0L) {
            showBurst = true
            delay(1_100L)
            showBurst = false
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "gj_pulse_$prefixTag")
    val penaltyPulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "penalty_pulse",
    )

    val nearDisqualification = cornerState.gamJeoms >= rules.gamJeomLimit - 1

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${prefixTag}_score_card"),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isLeading) 2.dp else 1.dp,
            color = if (isLeading) primaryColor else primaryColor.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(deepColor.copy(alpha = 0.9f), containerColor, ArenaVoid.copy(alpha = 0.95f)),
                    ),
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Athlete Header (tappable to edit name) + Round Win Pips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onEditName)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = corner.label,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        color = primaryColor,
                        maxLines = 1,
                    )
                    Text(
                        text = athleteName,
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${prefixTag}_name_text"),
                    )
                }

                // Round Wins Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(rules.roundsToWin) { idx ->
                        val won = idx < roundWins
                        Box(
                            modifier = Modifier
                                .size(if (won) 18.dp else 14.dp)
                                .clip(CircleShape)
                                .background(if (won) GoldAmber else ArenaVoid.copy(alpha = 0.6f))
                                .padding(2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (won) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = "Round won",
                                    tint = ArenaVoid,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Big Score Display + Burst Overlay + Minus Adjust
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = cornerState.score,
                    transitionSpec = {
                        (scaleIn(spring(stiffness = 600f), initialScale = 0.78f) + fadeIn(tween(100))) togetherWith
                            fadeOut(tween(80))
                    },
                    label = "score_anim_$prefixTag",
                ) { scoreValue ->
                    Text(
                        text = scoreValue.toString(),
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 72.sp,
                        lineHeight = 72.sp,
                        color = Color.White,
                        letterSpacing = (-1).sp,
                        modifier = Modifier.testTag("${prefixTag}_score_text"),
                    )
                }

                // Transient burst indicator (+2 BODY / GJ +2 PTS!)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBurst && lastBurstLabel != null,
                    enter = scaleIn(spring(stiffness = 500f)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (lastBurstLabel?.startsWith("GJ") == true) GoldAmber else primaryColor,
                    ) {
                        Text(
                            text = lastBurstLabel.orEmpty(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = if (lastBurstLabel?.startsWith("GJ") == true) ArenaVoid else Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Manual -1 Adjust Button positioned discreetly bottom-end
                Surface(
                    onClick = onManualMinusOne,
                    enabled = cornerState.score > 0,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .minimumInteractiveComponentSize()
                        .testTag("${prefixTag}_minus_one_button"),
                    shape = CircleShape,
                    color = ArenaVoid.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.35f)),
                ) {
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Subtract 1 point from ${corner.label}",
                            tint = if (cornerState.score > 0) InkSecondary else InkSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Gam-jeom Penalty Pips Bar (0..5)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = ArenaVoid.copy(alpha = 0.62f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (nearDisqualification) CriticalRed else Color.Transparent,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "GJ ${cornerState.gamJeoms}/${rules.gamJeomLimit}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = when {
                            nearDisqualification -> CriticalRed
                            cornerState.gamJeoms > 0 -> GoldAmber
                            else -> InkSecondary
                        },
                        modifier = Modifier.testTag("${prefixTag}_gamjeom_count"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(rules.gamJeomLimit) { idx ->
                            val filled = idx < cornerState.gamJeoms
                            val pipColor = when {
                                !filled -> Color.White.copy(alpha = 0.14f)
                                idx >= rules.gamJeomLimit - 1 -> CriticalRed
                                else -> GoldAmber
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 12.dp, height = 8.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(pipColor),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Scoring Technique Grid (+1, +2, +3, +4, +6)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoreTechButton(
                    points = 1,
                    label = "PUNCH",
                    accentColor = solidAccent,
                    onClick = { onScoreTechnique(TechniqueType.PUNCH) },
                    testTag = "${prefixTag}_score_1",
                    modifier = Modifier.weight(1f),
                )
                ScoreTechButton(
                    points = 2,
                    label = "BODY",
                    accentColor = solidAccent,
                    onClick = { onScoreTechnique(TechniqueType.TRUNK_KICK) },
                    testTag = "${prefixTag}_score_2",
                    modifier = Modifier.weight(1f),
                )
                ScoreTechButton(
                    points = 3,
                    label = "HEAD",
                    accentColor = solidAccent,
                    onClick = { onScoreTechnique(TechniqueType.HEAD_KICK) },
                    testTag = "${prefixTag}_score_3",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoreTechButton(
                    points = 4,
                    label = "SPIN B",
                    accentColor = primaryColor,
                    onClick = { onScoreTechnique(TechniqueType.SPIN_TRUNK) },
                    testTag = "${prefixTag}_score_4",
                    modifier = Modifier.weight(1f),
                    highlighted = true,
                )
                ScoreTechButton(
                    points = rules.spinningHeadPoints,
                    label = "SPIN H",
                    accentColor = primaryColor,
                    onClick = { onScoreTechnique(TechniqueType.SPIN_HEAD) },
                    testTag = "${prefixTag}_score_spin_head",
                    modifier = Modifier.weight(1f),
                    highlighted = true,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Prominent Automated GAM-JEOM Button (pulses in final 10 seconds!)
            val gjBgColor = if (isTwoPointPenaltyWindow) {
                lerp(GoldAmber, CriticalRed, penaltyPulse * 0.55f)
            } else {
                GoldAmber.copy(alpha = 0.92f)
            }

            Button(
                onClick = onAddGamJeom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${prefixTag}_gamjeom_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = gjBgColor,
                    contentColor = ArenaVoid,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Award Gam-jeom to ${corner.label}",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isTwoPointPenaltyWindow) "GAM-JEOM (+2)" else "GAM-JEOM (+1)",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ScoreTechButton(
    points: Int,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(50.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) accentColor.copy(alpha = 0.28f) else ArenaVoid.copy(alpha = 0.6f),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = accentColor.copy(alpha = if (highlighted) 0.9f else 0.55f),
        ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 2.dp),
        ) {
            Text(
                text = "+$points",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                lineHeight = 20.sp,
                color = Color.White,
            )
            Text(
                text = label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                letterSpacing = 0.5.sp,
                color = InkSecondary,
                maxLines = 1,
            )
        }
    }
}
