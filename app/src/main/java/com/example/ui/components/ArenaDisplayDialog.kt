package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.domain.TkdRulesEngine
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.ChungContainer
import com.example.ui.theme.ChungDeep
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CriticalRedDeep
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.GoldAmberSoft
import com.example.ui.theme.HongBright
import com.example.ui.theme.HongContainer
import com.example.ui.theme.HongDeep
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import kotlin.math.min

data class ArenaDisplaySnapshot(
    val division: String,
    val badgeText: String,
    val currentRound: Int,
    val phaseLabel: String,
    val remainingMillis: Long,
    val chungName: String,
    val chungScore: Int,
    val chungGamJeoms: Int,
    val chungRoundWins: Int,
    val hongName: String,
    val hongScore: Int,
    val hongGamJeoms: Int,
    val hongRoundWins: Int,
    val gamJeomLimit: Int = 5,
    val lastEventText: String = "",
)

private tailrec fun Context.findActivityWindow(): android.view.Window? = when (this) {
    is Activity -> window
    is ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}

/**
 * Keeps the screen awake while this composable is visible (essential for tablet displays).
 */
@Composable
fun KeepScreenOnEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previous
        }
    }
}

/**
 * Full-screen distraction-free Stadium Arena Scoreboard designed for tablets & wall/table displays.
 * Scales dynamically using [BoxWithConstraints] in both landscape and portrait orientations.
 */
@Composable
fun ArenaDisplayDialog(
    snapshot: ArenaDisplaySnapshot,
    onDismiss: () -> Unit,
    onDisconnect: (() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler { onDismiss() }

        val view = LocalView.current
        DisposableEffect(view) {
            val prevKeepOn = view.keepScreenOn
            view.keepScreenOn = true

            val window = view.context.findActivityWindow()
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())

            onDispose {
                view.keepScreenOn = prevKeepOn
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }

        val isFinalTen = snapshot.remainingMillis in 1L..TkdRulesEngine.FINAL_TEN_SECONDS_MILLIS
        val flashTransition = rememberInfiniteTransition(label = "arena_flash")
        val pulse by flashTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(320, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "arena_pulse",
        )
        val outerBorderColor = if (isFinalTen) {
            lerp(CriticalRed, GoldAmber, pulse)
        } else {
            Color.Transparent
        }

        var showControls by remember { mutableStateOf(true) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ArenaVoid)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { showControls = !showControls }
                .testTag("arena_display_fullscreen"),
        ) {
            val isLandscape = maxWidth >= maxHeight
            val minDim = min(maxWidth.value, maxHeight.value)
            val widthVal = maxWidth.value

            val scoreFontSize = if (isLandscape) {
                (minDim * 0.42f).coerceIn(88f, 240f).sp
            } else {
                (minDim * 0.34f).coerceIn(72f, 180f).sp
            }
            val clockFontSize = if (isLandscape) {
                (minDim * 0.16f).coerceIn(48f, 128f).sp
            } else {
                (widthVal * 0.21f).coerceIn(52f, 118f).sp
            }
            val nameFontSize = (minDim * 0.068f).coerceIn(20f, 44f).sp
            val pipSize = (minDim * 0.036f).coerceIn(12f, 26.dp.value).dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (isFinalTen) {
                                listOf(CriticalRedDeep.copy(alpha = 0.5f + pulse * 0.35f), ArenaVoid, ArenaVoid)
                            } else {
                                listOf(Color(0xFF0A1220), ArenaVoid, Color(0xFF070B12))
                            },
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                // Top Display Header Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SuccessGreen.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, SuccessGreen),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(SuccessGreen),
                                )
                                Text(
                                    text = snapshot.badgeText,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = SuccessGreen,
                                    maxLines = 1,
                                )
                            }
                        }
                        Text(
                            text = snapshot.division.uppercase(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (showControls) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (onDisconnect != null) {
                                IconButton(
                                    onClick = onDisconnect,
                                    modifier = Modifier.testTag("arena_display_disconnect_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LinkOff,
                                        contentDescription = "Disconnect display",
                                        tint = CriticalRed,
                                    )
                                }
                            }
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                color = ArenaSurfaceElevated,
                                border = BorderStroke(1.dp, ArenaBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("arena_display_exit_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FullscreenExit,
                                        contentDescription = "Exit fullscreen display",
                                        tint = InkPrimary,
                                    )
                                    Text(
                                        text = "EXIT",
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = InkPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Main Arena Scoreboard Body
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArenaCornerPanel(
                            label = "CHUNG · BLUE",
                            name = snapshot.chungName,
                            score = snapshot.chungScore,
                            gamJeoms = snapshot.chungGamJeoms,
                            gamJeomLimit = snapshot.gamJeomLimit,
                            roundWins = snapshot.chungRoundWins,
                            accent = ChungBright,
                            bgTop = ChungDeep,
                            bgBottom = ChungContainer,
                            scoreFontSize = scoreFontSize,
                            nameFontSize = nameFontSize,
                            pipSize = pipSize,
                            isLeading = snapshot.chungScore > snapshot.hongScore,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )

                        ArenaCenterClockPanel(
                            currentRound = snapshot.currentRound,
                            phaseLabel = snapshot.phaseLabel,
                            remainingMillis = snapshot.remainingMillis,
                            isFinalTen = isFinalTen,
                            pulse = pulse,
                            clockFontSize = clockFontSize,
                            modifier = Modifier.weight(0.78f),
                        )

                        ArenaCornerPanel(
                            label = "HONG · RED",
                            name = snapshot.hongName,
                            score = snapshot.hongScore,
                            gamJeoms = snapshot.hongGamJeoms,
                            gamJeomLimit = snapshot.gamJeomLimit,
                            roundWins = snapshot.hongRoundWins,
                            accent = HongBright,
                            bgTop = HongDeep,
                            bgBottom = HongContainer,
                            scoreFontSize = scoreFontSize,
                            nameFontSize = nameFontSize,
                            pipSize = pipSize,
                            isLeading = snapshot.hongScore > snapshot.chungScore,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ArenaCenterClockPanel(
                            currentRound = snapshot.currentRound,
                            phaseLabel = snapshot.phaseLabel,
                            remainingMillis = snapshot.remainingMillis,
                            isFinalTen = isFinalTen,
                            pulse = pulse,
                            clockFontSize = clockFontSize,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ArenaCornerPanel(
                            label = "CHUNG · BLUE",
                            name = snapshot.chungName,
                            score = snapshot.chungScore,
                            gamJeoms = snapshot.chungGamJeoms,
                            gamJeomLimit = snapshot.gamJeomLimit,
                            roundWins = snapshot.chungRoundWins,
                            accent = ChungBright,
                            bgTop = ChungDeep,
                            bgBottom = ChungContainer,
                            scoreFontSize = scoreFontSize,
                            nameFontSize = nameFontSize,
                            pipSize = pipSize,
                            isLeading = snapshot.chungScore > snapshot.hongScore,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        ArenaCornerPanel(
                            label = "HONG · RED",
                            name = snapshot.hongName,
                            score = snapshot.hongScore,
                            gamJeoms = snapshot.gamJeomsLimitSafe(snapshot.hongGamJeoms),
                            gamJeomLimit = snapshot.gamJeomLimit,
                            roundWins = snapshot.hongRoundWins,
                            accent = HongBright,
                            bgTop = HongDeep,
                            bgBottom = HongContainer,
                            scoreFontSize = scoreFontSize,
                            nameFontSize = nameFontSize,
                            pipSize = pipSize,
                            isLeading = snapshot.hongScore > snapshot.chungScore,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Bottom Live Event Ticker
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isFinalTen) CriticalRedDeep.copy(alpha = 0.65f) else ArenaSurface,
                    border = BorderStroke(1.dp, if (isFinalTen) CriticalRed else ArenaBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = snapshot.lastEventText.ifBlank { "Tap screen to show/hide controls" },
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isFinalTen) GoldAmberSoft else InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "TAP TO ${if (showControls) "HIDE" else "SHOW"} CONTROLS",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = InkMuted,
                        )
                    }
                }
            }

            if (isFinalTen) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Transparent,
                    border = BorderStroke(6.dp, outerBorderColor),
                ) {}
            }
        }
    }
}

private fun ArenaDisplaySnapshot.gamJeomsLimitSafe(value: Int): Int = value.coerceAtLeast(0)

@Composable
private fun ArenaCenterClockPanel(
    currentRound: Int,
    phaseLabel: String,
    remainingMillis: Long,
    isFinalTen: Boolean,
    pulse: Float,
    clockFontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = if (isFinalTen) CriticalRedDeep.copy(alpha = 0.65f + pulse * 0.25f) else ArenaSurfaceElevated,
        border = BorderStroke(
            width = if (isFinalTen) 3.dp else 1.5.dp,
            color = if (isFinalTen) lerp(CriticalRed, GoldAmber, pulse) else ArenaBorder,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "ROUND $currentRound",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
                letterSpacing = 2.sp,
                color = GoldAmber,
            )
            Text(
                text = phaseLabel.replace("_", " "),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = InkSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = TkdRulesEngine.formatClock(remainingMillis, showTenthsUnderTen = true),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = clockFontSize,
                lineHeight = clockFontSize,
                color = if (isFinalTen) GoldAmberSoft else InkPrimary,
                maxLines = 1,
            )
            if (isFinalTen) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CriticalRed,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Filled.WarningAmber, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = "10s · GJ = +2 PTS",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArenaCornerPanel(
    label: String,
    name: String,
    score: Int,
    gamJeoms: Int,
    gamJeomLimit: Int,
    roundWins: Int,
    accent: Color,
    bgTop: Color,
    bgBottom: Color,
    scoreFontSize: TextUnit,
    nameFontSize: TextUnit,
    pipSize: Dp,
    isLeading: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isLeading) 3.5.dp else 2.dp,
            color = if (isLeading) GoldAmber else accent,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.5.sp,
                    color = accent.copy(alpha = 0.9f),
                )
                Text(
                    text = name,
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = nameFontSize,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedContent(
                targetState = score,
                transitionSpec = {
                    (fadeIn(tween(120)) + scaleIn(initialScale = 0.9f, animationSpec = tween(140))) togetherWith
                        fadeOut(tween(100))
                },
                label = "arena_score_anim",
            ) { currentScore ->
                Text(
                    text = currentScore.toString(),
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = scoreFontSize,
                    lineHeight = scoreFontSize,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Visual Gam-jeom Penalty Pips (up to limit)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "GJ",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = GoldAmber,
                    )
                    repeat(gamJeomLimit.coerceIn(3, 5)) { index ->
                        val filled = index < gamJeoms
                        val critical = filled && gamJeoms >= gamJeomLimit - 1
                        Box(
                            modifier = Modifier
                                .size(pipSize)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        critical -> CriticalRed
                                        filled -> GoldAmber
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                ),
                        )
                    }
                    Text(
                        text = "$gamJeoms/$gamJeomLimit",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = InkPrimary,
                    )
                }

                // Round Wins Trophy Strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(2) { idx ->
                        val won = idx < roundWins
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = if (won) "Round won" else null,
                            tint = if (won) GoldAmber else Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Text(
                        text = "ROUNDS $roundWins",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (roundWins > 0) GoldAmber else InkMuted,
                    )
                }
            }
        }
    }
}
