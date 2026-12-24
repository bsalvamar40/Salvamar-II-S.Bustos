package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

enum class VisualAlertType {
    ROUND_START,
    TEN_SECOND_WARNING,
    GAM_JEOM_ONE_PT,
    GAM_JEOM_TWO_PT,
    ROUND_END,
}

data class TournamentVisualAlert(
    val id: Long,
    val type: VisualAlertType,
    val title: String,
    val subtitle: String,
)

/**
 * Full-screen non-blocking tournament alert overlay providing:
 * 1. Continuous flashing crimson/amber arena perimeter frame while inside the final 10 seconds
 * 2. Edge flash wash on round start (green), 10-second entry (red/amber), and Gam-jeom deductions
 * 3. High-impact animated broadcast alert banner displaying the exact event & point deduction
 */
@Composable
fun TournamentAlertOverlay(
    alert: TournamentVisualAlert?,
    isFinalTenActive: Boolean,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    var visibleBanner by remember { mutableStateOf(false) }
    val flashAlpha = remember { Animatable(0f) }

    LaunchedEffect(alert?.id) {
        if (alert == null) {
            visibleBanner = false
            return@LaunchedEffect
        }
        visibleBanner = true
        val peak = when (alert.type) {
            VisualAlertType.GAM_JEOM_TWO_PT -> 0.42f
            VisualAlertType.TEN_SECOND_WARNING -> 0.36f
            VisualAlertType.ROUND_END -> 0.34f
            VisualAlertType.ROUND_START -> 0.28f
            VisualAlertType.GAM_JEOM_ONE_PT -> 0.24f
        }
        flashAlpha.snapTo(peak)
        flashAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = if (alert.type == VisualAlertType.GAM_JEOM_TWO_PT) 680 else 520,
                easing = FastOutSlowInEasing,
            ),
        )
        val holdMs = when (alert.type) {
            VisualAlertType.GAM_JEOM_TWO_PT -> 1_650L
            VisualAlertType.TEN_SECOND_WARNING -> 1_400L
            VisualAlertType.ROUND_START -> 1_200L
            VisualAlertType.GAM_JEOM_ONE_PT -> 1_200L
            VisualAlertType.ROUND_END -> 900L
        }
        delay(holdMs)
        visibleBanner = false
    }

    val perimeterTransition = rememberInfiniteTransition(label = "arena_perimeter_flash")
    val perimeterPulse by perimeterTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isRunning) 300 else 650,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "perimeter_pulse",
    )

    val flashColor = when (alert?.type) {
        VisualAlertType.ROUND_START -> SuccessGreen
        VisualAlertType.TEN_SECOND_WARNING -> CriticalRed
        VisualAlertType.GAM_JEOM_ONE_PT -> GoldAmber
        VisualAlertType.GAM_JEOM_TWO_PT -> CriticalRed
        VisualAlertType.ROUND_END -> GoldAmber
        null -> Color.Transparent
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Continuous flashing arena perimeter frame during Final 10 seconds
        if (isFinalTenActive) {
            val borderColor = lerp(CriticalRed, GoldAmber, perimeterPulse)
                .copy(alpha = 0.35f + perimeterPulse * 0.6f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 4.dp, color = borderColor)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CriticalRed.copy(alpha = 0.14f * perimeterPulse),
                                Color.Transparent,
                                Color.Transparent,
                                CriticalRed.copy(alpha = 0.12f * perimeterPulse),
                            ),
                        ),
                    )
                    .testTag("final_ten_perimeter_flash"),
            )
        }

        // 2. Momentary strobe edge wash on key tournament cues (non-blocking)
        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(flashColor.copy(alpha = flashAlpha.value)),
            )
        }

        // 3. Broadcast slide-down alert banner (non-blocking, auto-dismisses)
        AnimatedVisibility(
            visible = visibleBanner && alert != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(140)) + scaleIn(spring(stiffness = 500f), initialScale = 0.9f),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp, vertical = 54.dp),
        ) {
            alert?.let { currentAlert ->
                val bgColor = when (currentAlert.type) {
                    VisualAlertType.ROUND_START -> SuccessGreen
                    VisualAlertType.TEN_SECOND_WARNING -> CriticalRed
                    VisualAlertType.GAM_JEOM_ONE_PT -> GoldAmber
                    VisualAlertType.GAM_JEOM_TWO_PT -> CriticalRed
                    VisualAlertType.ROUND_END -> GoldAmber
                }
                val contentColor = when (currentAlert.type) {
                    VisualAlertType.GAM_JEOM_ONE_PT, VisualAlertType.ROUND_END -> ArenaVoid
                    else -> Color.White
                }
                val icon = when (currentAlert.type) {
                    VisualAlertType.ROUND_START -> Icons.Filled.PlayArrow
                    VisualAlertType.TEN_SECOND_WARNING -> Icons.Filled.WarningAmber
                    VisualAlertType.GAM_JEOM_ONE_PT -> Icons.Filled.Warning
                    VisualAlertType.GAM_JEOM_TWO_PT -> Icons.Filled.NotificationsActive
                    VisualAlertType.ROUND_END -> Icons.Filled.NotificationsActive
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = bgColor,
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.75f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tournament_alert_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = currentAlert.title,
                            tint = contentColor,
                            modifier = Modifier.size(30.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentAlert.title,
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                                lineHeight = 24.sp,
                                letterSpacing = 0.8.sp,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = currentAlert.subtitle,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = contentColor.copy(alpha = 0.92f),
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
