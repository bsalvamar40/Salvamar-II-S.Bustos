package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.TkdRulesEngine
import com.example.model.Corner
import com.example.model.GamJeomReason
import com.example.model.MatchPhase
import com.example.model.MatchUiState
import com.example.model.ScoreEvent
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.ChungContainer
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.HongBright
import com.example.ui.theme.HongContainer
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun RoundEndedDialog(
    phase: MatchPhase.RoundEnded,
    state: MatchUiState,
    onContinue: () -> Unit,
    onUndo: () -> Unit,
) {
    val winnerColor = if (phase.record.winner == Corner.CHUNG) ChungBright else HongBright
    val winnerName = state.athleteName(phase.record.winner)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ArenaSurfaceElevated,
            border = BorderStroke(2.dp, winnerColor),
            modifier = Modifier.testTag("round_ended_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = winnerColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, winnerColor),
                ) {
                    Text(
                        text = "ROUND ${phase.record.roundNumber} · ${phase.record.method.code}",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp,
                        color = winnerColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Round winner",
                    tint = GoldAmber,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(Modifier.height(6.dp))

                Text(
                    text = "$winnerName WINS",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 34.sp,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = phase.record.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(16.dp))

                // Score comparison row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RoundSummaryBox(
                        label = state.chungName,
                        score = phase.record.chungScore,
                        gj = phase.record.chungGamJeoms,
                        color = ChungBright,
                        container = ChungContainer,
                        modifier = Modifier.weight(1f),
                    )
                    RoundSummaryBox(
                        label = state.hongName,
                        score = phase.record.hongScore,
                        gj = phase.record.hongGamJeoms,
                        color = HongBright,
                        container = HongContainer,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "SERIES: ${state.chungRoundWins} – ${state.hongRoundWins}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GoldAmber,
                )

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("round_end_continue_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = winnerColor,
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = if (phase.isMatchDecided) "VIEW MATCH RESULT" else "START REST · NEXT ROUND",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        letterSpacing = 0.8.sp,
                    )
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("round_end_undo_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ArenaBorder),
                ) {
                    Text(
                        text = "UNDO LAST CALL",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundSummaryBox(
    label: String,
    score: Int,
    gj: Int,
    color: Color,
    container: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = color,
                maxLines = 1,
            )
            Text(
                text = score.toString(),
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 38.sp,
                color = InkPrimary,
            )
            Text(
                text = "GJ: $gj",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = InkSecondary,
            )
        }
    }
}

@Composable
fun TiebreakerDialog(
    phase: MatchPhase.TiebreakerRequired,
    state: MatchUiState,
    onSelectWinner: (Corner) -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ArenaSurfaceElevated,
            border = BorderStroke(2.dp, GoldAmber),
            modifier = Modifier.testTag("tiebreaker_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = "Tiebreaker decision",
                    tint = GoldAmber,
                    modifier = Modifier.size(38.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "WOO-SE-GI-ROK",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = InkPrimary,
                )
                Text(
                    text = "Scores, turning kicks, high-value techniques, and Gam-jeoms are identical. Select the superior athlete for Round ${state.currentRound}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Turning pts: CHUNG ${phase.summary.chungTurningPts}  ·  HONG ${phase.summary.hongTurningPts}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = GoldAmber,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onSelectWinner(Corner.CHUNG) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("tiebreaker_chung_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChungBright),
                    ) {
                        Text(
                            text = state.chungName,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = { onSelectWinner(Corner.HONG) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("tiebreaker_hong_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HongBright),
                    ) {
                        Text(
                            text = state.hongName,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MatchFinishedDialog(
    phase: MatchPhase.MatchFinished,
    state: MatchUiState,
    onRematch: () -> Unit,
    onNewMatch: () -> Unit,
    onViewHistory: () -> Unit,
) {
    val winnerColor = if (phase.winner == Corner.CHUNG) ChungBright else HongBright
    val winnerName = state.athleteName(phase.winner)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ArenaSurfaceElevated,
            border = BorderStroke(2.5.dp, GoldAmber),
            modifier = Modifier.testTag("match_finished_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GoldAmber.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, GoldAmber),
                ) {
                    Text(
                        text = "OFFICIAL WINNER · ${phase.finalMethod.code}",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                        color = GoldAmber,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Match champion",
                    tint = GoldAmber,
                    modifier = Modifier.size(54.dp),
                )
                Spacer(Modifier.height(6.dp))

                Text(
                    text = winnerName,
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 40.sp,
                    color = winnerColor,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${state.chungName}  ${state.chungRoundWins} – ${state.hongRoundWins}  ${state.hongName}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = InkPrimary,
                )

                Spacer(Modifier.height(14.dp))

                // Round breakdown cards
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.completedRounds.forEach { r ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ArenaVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, ArenaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "R${r.roundNumber}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = InkSecondary,
                                )
                                Text(
                                    text = "${r.chungScore} – ${r.hongScore}",
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = "${state.athleteName(r.winner)} · ${r.method.code}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = if (r.winner == Corner.CHUNG) ChungBright else HongBright,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Saved to offline Match History",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuccessGreen,
                    )
                }

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onRematch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("match_rematch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldAmber,
                        contentColor = ArenaVoid,
                    ),
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "REMATCH",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onViewHistory,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("match_view_history_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArenaBorder),
                    ) {
                        Text("HISTORY", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = onNewMatch,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("match_new_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArenaBorder),
                    ) {
                        Text("NEW MATCH", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun EditFightersDialog(
    initialChung: String,
    initialHong: String,
    initialDivision: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var chung by remember { mutableStateOf(initialChung) }
    var hong by remember { mutableStateOf(initialHong) }
    var division by remember { mutableStateOf(initialDivision) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ArenaSurfaceElevated,
            border = BorderStroke(1.dp, ArenaBorder),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "EDIT ATHLETES",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = InkPrimary,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = chung,
                    onValueChange = { chung = it },
                    label = { Text("CHUNG (Blue Corner)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_chung_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = hong,
                    onValueChange = { hong = it },
                    label = { Text("HONG (Red Corner)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_hong_input"),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = division,
                    onValueChange = { division = it },
                    label = { Text("Division / Weight Class") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_division_input"),
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("CANCEL", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onSave(chung, hong, division) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_fighters_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChungBright),
                    ) {
                        Text("SAVE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamJeomReasonSheet(
    onSelectReason: (GamJeomReason) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ArenaSurfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "TAG GAM-JEOM REASON",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = GoldAmber,
            )
            Text(
                text = "Passivity infractions under 10.0s always award +2 pts under WT Article 12.3.5.1.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
            Spacer(Modifier.height(12.dp))
            GamJeomReason.entries.filter { it != GamJeomReason.UNSPECIFIED }.forEach { reason ->
                Surface(
                    onClick = {
                        onSelectReason(reason)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("gj_reason_${reason.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = ArenaSurface,
                    border = BorderStroke(
                        1.dp,
                        if (reason.isPassivity) GoldAmber.copy(alpha = 0.55f) else ArenaBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reason.shortLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = reason.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted,
                            )
                        }
                        if (reason.isPassivity) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = GoldAmber.copy(alpha = 0.18f),
                            ) {
                                Text(
                                    text = "10s: +2",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = GoldAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchLogSheet(
    events: List<ScoreEvent>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ArenaSurfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "PLAY-BY-PLAY LOG",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = InkPrimary,
            )
            Spacer(Modifier.height(8.dp))
            if (events.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No scoring events recorded yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkMuted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(events.asReversed(), key = { it.id }) { ev ->
                        val accent = when {
                            ev.isGamJeom -> GoldAmber
                            ev.corner == Corner.CHUNG -> ChungBright
                            else -> HongBright
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ArenaVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "R${ev.roundNumber} · ${TkdRulesEngine.formatEventClock(ev.remainingMillis)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = InkMuted,
                                    )
                                    Text(
                                        text = ev.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = ev.deltaLabel,
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = ArenaBorder)
        }
    }
}
