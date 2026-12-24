package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MatchHistoryEntity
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("ALL"),
    CHUNG("CHUNG WINS"),
    HONG("HONG WINS"),
    PTG("PTG GAP"),
    PUN("5-GJ PUN"),
}

@Composable
fun HistoryScreen(
    matches: List<MatchHistoryEntity>,
    onDeleteMatch: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filteredMatches = remember(matches, activeFilter) {
        when (activeFilter) {
            HistoryFilter.ALL -> matches
            HistoryFilter.CHUNG -> matches.filter { it.winnerCorner == "CHUNG" }
            HistoryFilter.HONG -> matches.filter { it.winnerCorner == "HONG" }
            HistoryFilter.PTG -> matches.filter { it.winMethodCode == "PTG" }
            HistoryFilter.PUN -> matches.filter { it.winMethodCode == "PUN" }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(ArenaVoid, Color(0xFF0A1220), ArenaVoid)),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "HISTORY & STATS",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        letterSpacing = 0.8.sp,
                        color = InkPrimary,
                    )
                    Text(
                        text = "${matches.size} completed ${if (matches.size == 1) "match" else "matches"} logged offline",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                    )
                }

                if (matches.isNotEmpty()) {
                    IconButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.testTag("clear_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.action_clear_history),
                            tint = CriticalRed,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (matches.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ArenaSurface,
                        border = BorderStroke(1.dp, ArenaBorder),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = GoldAmber,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.history_empty_title),
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = InkPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.history_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    // Tournament Statistics Summary Dashboard
                    item(key = "stats_dashboard") {
                        TournamentStatsCard(matches = matches)
                    }

                    // Filter Chips Row
                    item(key = "filter_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HistoryFilter.entries.forEach { filter ->
                                val selected = activeFilter == filter
                                Surface(
                                    onClick = { activeFilter = filter },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("history_filter_${filter.name.lowercase()}"),
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) GoldAmber else ArenaSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) GoldAmber else ArenaBorder,
                                    ),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                    ) {
                                        Text(
                                            text = filter.label,
                                            fontFamily = BarlowCondensedFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = if (selected) ArenaVoid else InkSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredMatches.isEmpty()) {
                        item(key = "filter_empty") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ArenaSurface,
                                border = BorderStroke(1.dp, ArenaBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No matches match this filter yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    } else {
                        items(filteredMatches, key = { it.id }) { match ->
                            HistoryMatchCard(
                                match = match,
                                onDelete = { onDeleteMatch(match.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = ArenaSurfaceElevated,
            title = { Text("Clear Match History?") },
            text = { Text("All saved offline match records, statistics, and play-by-play logs will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearAll()
                    },
                ) {
                    Text("CLEAR ALL", color = CriticalRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("CANCEL", color = InkSecondary)
                }
            },
        )
    }
}

@Composable
private fun TournamentStatsCard(matches: List<MatchHistoryEntity>) {
    val totalMatches = matches.size
    val chungWins = matches.count { it.winnerCorner == "CHUNG" }
    val hongWins = matches.count { it.winnerCorner == "HONG" }
    val totalPoints = matches.sumOf { it.totalChungPoints + it.totalHongPoints }
    val avgPtsPerMatch = if (totalMatches > 0) totalPoints / totalMatches else 0
    val totalGamJeoms = matches.sumOf { it.totalChungGamJeoms + it.totalHongGamJeoms }
    val totalTwoPtPenalties = matches.sumOf { it.totalTwoPointPenalties }
    val ptgCount = matches.count { it.winMethodCode == "PTG" }
    val punCount = matches.count { it.winMethodCode == "PUN" }
    val supCount = matches.count { it.winMethodCode == "SUP" }
    val ptfCount = matches.count { it.winMethodCode == "PTF" }

    val chungFraction = if (totalMatches > 0) chungWins.toFloat() / totalMatches.toFloat() else 0.5f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(1.dp, GoldAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_stats_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = "Tournament statistics",
                    tint = GoldAmber,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "TOURNAMENT STATISTICS",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    letterSpacing = 0.8.sp,
                    color = GoldAmber,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Corner win split progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "CHUNG $chungWins WINS",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = ChungBright,
                )
                Text(
                    text = "HONG $hongWins WINS",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = HongBright,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(ArenaVoid),
            ) {
                if (chungWins > 0) {
                    Box(
                        modifier = Modifier
                            .weight(chungFraction.coerceAtLeast(0.01f))
                            .height(8.dp)
                            .background(ChungBright),
                    )
                }
                if (hongWins > 0) {
                    Box(
                        modifier = Modifier
                            .weight((1f - chungFraction).coerceAtLeast(0.01f))
                            .height(8.dp)
                            .background(HongBright),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // KPI Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatMetricTile(
                    label = "AVG PTS",
                    value = avgPtsPerMatch.toString(),
                    accent = SuccessGreen,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    label = "TOTAL GJ",
                    value = totalGamJeoms.toString(),
                    accent = GoldAmber,
                    modifier = Modifier.weight(1f),
                )
                StatMetricTile(
                    label = "10s +2 PEN",
                    value = totalTwoPtPenalties.toString(),
                    accent = CriticalRed,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Win method tally chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MethodPill("PTF", ptfCount, InkSecondary, Modifier.weight(1f))
                MethodPill("PTG", ptgCount, ChungBright, Modifier.weight(1f))
                MethodPill("PUN", punCount, CriticalRed, Modifier.weight(1f))
                MethodPill("SUP", supCount, GoldAmber, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ArenaVoid.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
                lineHeight = 26.sp,
                color = accent,
            )
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = InkMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MethodPill(
    code: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$code $count",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryMatchCard(
    match: MatchHistoryEntity,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isChungWinner = match.winnerCorner == "CHUNG"
    val winnerColor = if (isChungWinner) ChungBright else HongBright
    val dateText = remember(match.timestampMillis) {
        SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(match.timestampMillis))
    }

    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(1.dp, winnerColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${match.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${match.division} · $dateText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = match.chungName,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = ChungBright,
                            maxLines = 1,
                        )
                        Text(
                            text = "${match.chungRoundWins} – ${match.hongRoundWins}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = InkPrimary,
                        )
                        Text(
                            text = match.hongName,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = HongBright,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = winnerColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, winnerColor.copy(alpha = 0.8f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = GoldAmber,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = match.winMethodCode,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = winnerColor,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Winner detail & Final total points row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WINNER: ${match.winnerName}",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = winnerColor,
                )
                Text(
                    text = "TOTAL PTS: ${match.totalChungPoints} – ${match.totalHongPoints}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = InkPrimary,
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = match.roundSummaries,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = InkSecondary,
            )

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "GJ: ${match.totalChungGamJeoms}–${match.totalHongGamJeoms}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = GoldAmber,
                    )
                    if (match.totalTwoPointPenalties > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CriticalRed.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "10s +2 ×${match.totalTwoPointPenalties}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = CriticalRed,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_match_${match.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_match),
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expand match log",
                        tint = InkSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaVoid.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, ArenaBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = match.ruleSummary,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = GoldAmber,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = match.eventLogSerialized.ifBlank { "No events recorded." },
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
