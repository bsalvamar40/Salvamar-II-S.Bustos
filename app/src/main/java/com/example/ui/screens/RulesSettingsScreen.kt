package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LastTenSecondsPenaltyMode
import com.example.model.MatchRules
import com.example.model.MatchUiState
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
fun RulesSettingsScreen(
    state: MatchUiState,
    onUpdateFighters: (String, String, String) -> Unit,
    onUpdateRules: (MatchRules) -> Unit,
    onPreviewCue: (String) -> Unit,
    onReturnToMatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chung by remember(state.chungName) { mutableStateOf(state.chungName) }
    var hong by remember(state.hongName) { mutableStateOf(state.hongName) }
    var division by remember(state.division) { mutableStateOf(state.division) }
    val rules = state.rules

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = "RULES & SETUP",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    letterSpacing = 0.8.sp,
                    color = InkPrimary,
                )
                Text(
                    text = "Updated World Taekwondo rules, automated penalties, and arena alert check.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            }

            // 1. Athletes & Division Setup Card
            SectionCard(title = "MATCH SETUP") {
                OutlinedTextField(
                    value = chung,
                    onValueChange = { chung = it },
                    label = { Text("CHUNG (Blue Corner)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hong,
                    onValueChange = { hong = it },
                    label = { Text("HONG (Red Corner)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = division,
                    onValueChange = { division = it },
                    label = { Text("Division / Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onUpdateFighters(chung, hong, division)
                        onReturnToMatch()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_fighters_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChungBright),
                ) {
                    Text(
                        text = "APPLY & GO TO SCOREBOARD",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    )
                }
            }

            // 2. Final 10-Second Automated 2-Point Penalty Rule
            SectionCard(title = "FINAL 10-SECOND PENALTY RULE") {
                Text(
                    text = "Automatically awards 2 points to the opponent for a Gam-jeom in the final 10.0 seconds while recording 1 Gam-jeom on the offender.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                Spacer(Modifier.height(10.dp))
                LastTenSecondsPenaltyMode.entries.forEach { mode ->
                    val selected = rules.lastTenSecondsMode == mode
                    Surface(
                        onClick = { onUpdateRules(rules.copy(lastTenSecondsMode = mode)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .testTag("ten_sec_mode_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) GoldAmber.copy(alpha = 0.16f) else ArenaVoid.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) GoldAmber else ArenaBorder,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = mode.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) GoldAmber else InkPrimary,
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }

            // 3. Tournament Audio & Haptics Sound Check
            SectionCard(title = "AUDIO & VISUAL ALERTS") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tournament Audio Effects", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text("Horns, whistles, 10s warning & penalty buzzers", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                    }
                    Switch(
                        checked = rules.soundEnabled,
                        onCheckedChange = { onUpdateRules(rules.copy(soundEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = SuccessGreen),
                        modifier = Modifier.testTag("settings_sound_switch"),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Referee Haptic Alerts", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text("Vibration pulses for scores, Gam-jeom & horn", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                    }
                    Switch(
                        checked = rules.hapticsEnabled,
                        onCheckedChange = { onUpdateRules(rules.copy(hapticsEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = GoldAmber),
                        modifier = Modifier.testTag("settings_haptics_switch"),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "SOUND CHECK (TAP TO AUDITION)",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = InkMuted,
                )
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoundTestChip(
                        label = "Start",
                        accent = SuccessGreen,
                        icon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp), tint = SuccessGreen) },
                        onClick = { onPreviewCue("ROUND_START") },
                        testTag = "preview_round_start",
                        modifier = Modifier.weight(1f),
                    )
                    SoundTestChip(
                        label = "10s Alert",
                        accent = CriticalRed,
                        icon = { Icon(Icons.Filled.WarningAmber, null, Modifier.size(16.dp), tint = CriticalRed) },
                        onClick = { onPreviewCue("TEN_SECOND") },
                        testTag = "preview_ten_second",
                        modifier = Modifier.weight(1f),
                    )
                    SoundTestChip(
                        label = "GJ +1",
                        accent = GoldAmber,
                        icon = { Icon(Icons.Filled.Warning, null, Modifier.size(16.dp), tint = GoldAmber) },
                        onClick = { onPreviewCue("GAM_JEOM_1") },
                        testTag = "preview_gj_1",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoundTestChip(
                        label = "10s GJ +2",
                        accent = CriticalRed,
                        icon = { Icon(Icons.Filled.NotificationsActive, null, Modifier.size(16.dp), tint = CriticalRed) },
                        onClick = { onPreviewCue("GAM_JEOM_2") },
                        testTag = "preview_gj_2",
                        modifier = Modifier.weight(1f),
                    )
                    SoundTestChip(
                        label = "End Horn",
                        accent = GoldAmber,
                        icon = { Icon(Icons.Filled.VolumeUp, null, Modifier.size(16.dp), tint = GoldAmber) },
                        onClick = { onPreviewCue("ROUND_END") },
                        testTag = "preview_round_end",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 4. Match Format & Thresholds
            SectionCard(title = "FORMAT & THRESHOLDS") {
                ChipSettingRow(
                    label = "Round Duration",
                    options = listOf(60 to "1:00", 90 to "1:30", 120 to "2:00"),
                    selected = rules.roundDurationSeconds,
                    onSelect = { onUpdateRules(rules.copy(roundDurationSeconds = it)) },
                )
                Spacer(Modifier.height(10.dp))
                ChipSettingRow(
                    label = "Point Gap (PTG)",
                    options = listOf(15 to "15 pts (WT)", 12 to "12 pts", 0 to "Off"),
                    selected = rules.pointGap,
                    onSelect = { onUpdateRules(rules.copy(pointGap = it)) },
                )
                Spacer(Modifier.height(10.dp))
                ChipSettingRow(
                    label = "Turning Kick to Head",
                    options = listOf(6 to "+6 pts (WT)", 5 to "+5 pts"),
                    selected = rules.spinningHeadPoints,
                    onSelect = { onUpdateRules(rules.copy(spinningHeadPoints = it)) },
                )
                Spacer(Modifier.height(10.dp))
                ChipSettingRow(
                    label = "Match Format",
                    options = listOf(3 to "Best of 3", 1 to "Single Round"),
                    selected = rules.totalRounds,
                    onSelect = { onUpdateRules(rules.copy(totalRounds = it)) },
                )
            }

            // 5. Official WT Quick Reference Card
            SectionCard(title = "WORLD TAEKWONDO SCORING REFERENCE") {
                RefRow("+1 PT", "Straight punch to trunk protector", ChungBright)
                RefRow("+2 PTS", "Valid kick to trunk protector", ChungBright)
                RefRow("+3 PTS", "Valid kick to head", ChungBright)
                RefRow("+4 PTS", "Turning / spinning kick to trunk", GoldAmber)
                RefRow("+${rules.spinningHeadPoints} PTS", "Turning / spinning kick to head", GoldAmber)
                HorizontalDivider(color = ArenaBorder, modifier = Modifier.padding(vertical = 8.dp))
                RefRow("GJ +1", "Standard Gam-jeom awards +1 pt to opponent", GoldAmber)
                RefRow("GJ +2", "Gam-jeom in final 10.0s awards +2 pts (1 GJ tallied)", CriticalRed)
                RefRow("5 GJ", "Automatic round loss (PUN) at 5 Gam-jeoms", CriticalRed)
                RefRow("PTG", "Automatic round win at ${if (rules.pointGap > 0) "${rules.pointGap}-point" else "disabled"} lead", HongBright)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(1.dp, ArenaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                letterSpacing = 0.8.sp,
                color = GoldAmber,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun <T> ChipSettingRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, title) ->
                val active = value == selected
                Surface(
                    onClick = { onSelect(value) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) ChungBright.copy(alpha = 0.25f) else ArenaVoid.copy(alpha = 0.55f),
                    border = BorderStroke(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) ChungBright else ArenaBorder,
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = title,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (active) InkPrimary else InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundTestChip(
    label: String,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = ArenaVoid.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            icon()
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RefRow(badge: String, description: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accent.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.width(64.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 4.dp),
            ) {
                Text(
                    text = badge,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = accent,
                )
            }
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}
