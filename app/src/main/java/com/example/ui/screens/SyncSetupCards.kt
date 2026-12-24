package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sync.DiscoveredLanRing
import com.example.sync.LanSyncProtocol
import com.example.sync.RingQrPayload
import com.example.sync.RingRole
import com.example.sync.RingSyncUiState
import com.example.sync.SyncTransport
import com.example.ui.components.QrScannerDialog
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaSurfaceElevated
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChungBright
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun SyncTransportSwitcher(
    selected: SyncTransport,
    onSelect: (SyncTransport) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TransportPill(
            label = "LOCAL LAN (WI-FI)",
            subtitle = "No internet or login",
            icon = Icons.Filled.Wifi,
            selected = selected == SyncTransport.LAN,
            accent = SuccessGreen,
            onClick = { onSelect(SyncTransport.LAN) },
            modifier = Modifier
                .weight(1f)
                .testTag("transport_lan_button"),
        )
        TransportPill(
            label = "CLOUD SYNC",
            subtitle = "Any network · Google",
            icon = Icons.Filled.Cloud,
            selected = selected == SyncTransport.CLOUD,
            accent = ChungBright,
            onClick = { onSelect(SyncTransport.CLOUD) },
            modifier = Modifier
                .weight(1f)
                .testTag("transport_cloud_button"),
        )
    }
}

@Composable
private fun TransportPill(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else ArenaSurfaceElevated,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else ArenaBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else InkMuted,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    text = label,
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = if (selected) InkPrimary else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 9.sp,
                    color = if (selected) accent else InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun DisconnectedSyncSetup(
    transport: SyncTransport,
    isSignedIn: Boolean,
    syncState: RingSyncUiState,
    onCreateHostRing: (Int) -> Unit,
    onJoinCloudRing: (String, RingRole, Int, String) -> Unit,
    onJoinLanRing: (String, Int, String, RingRole, Int, String) -> Unit,
    onStartLanDiscovery: () -> Unit,
    onStopLanDiscovery: () -> Unit,
    onSwitchToCloudAuth: () -> Unit,
) {
    val context = LocalContext.current
    var consensusPref by remember { mutableIntStateOf(2) }
    var joinCode by remember { mutableStateOf("") }
    var hostIp by remember { mutableStateOf("") }
    var hostPortText by remember { mutableStateOf(LanSyncProtocol.DEFAULT_PORT.toString()) }
    var selectedRole by remember { mutableStateOf(RingRole.JUDGE) }
    var seatNumber by remember { mutableIntStateOf(1) }
    var customLabel by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }

    // Auto-scan Wi-Fi for nearby LAN rings whenever user is on the LAN setup screen
    DisposableEffect(transport) {
        if (transport == SyncTransport.LAN) {
            onStartLanDiscovery()
        }
        onDispose {
            if (transport == SyncTransport.LAN) {
                onStopLanDiscovery()
            }
        }
    }

    val effectiveLabel = customLabel.ifBlank {
        if (selectedRole == RingRole.JUDGE) "Judge $seatNumber" else "Coach Display"
    }
    val effectiveSeat = if (selectedRole == RingRole.JUDGE) seatNumber else 0
    val hostAccent = if (transport == SyncTransport.LAN) SuccessGreen else ChungBright

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val twoColumnTablet = maxWidth >= 820.dp

        val hostCard: @Composable (Modifier) -> Unit = { cardModifier ->
            // 1. Host Ring Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ArenaSurfaceElevated,
                border = BorderStroke(1.dp, hostAccent.copy(alpha = 0.65f)),
                modifier = cardModifier,
            ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(if (transport == SyncTransport.LAN) Icons.Filled.Wifi else Icons.Filled.Cast, null, tint = hostAccent)
                Text(
                    text = if (transport == SyncTransport.LAN) "HOST RING ON LOCAL LAN" else "HOST THIS RING (CLOUD)",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = hostAccent,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (transport == SyncTransport.LAN) {
                    "Starts an offline ring server on your Wi-Fi or phone hotspot. Judges scan your QR code or enter the 6-character code — no internet needed."
                } else {
                    "Broadcasts live scores over the internet so judges & displays can connect from any Wi-Fi or cellular network."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetupChoiceChip(
                    label = "2-of-3 WT Official",
                    selected = consensusPref == 2,
                    onClick = { consensusPref = 2 },
                    accent = GoldAmber,
                    modifier = Modifier.weight(1f),
                )
                SetupChoiceChip(
                    label = "1-Judge Direct",
                    selected = consensusPref == 1,
                    onClick = { consensusPref = 1 },
                    accent = hostAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { onCreateHostRing(consensusPref) },
                enabled = !syncState.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_ring_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = hostAccent,
                    contentColor = if (transport == SyncTransport.LAN) ArenaVoid else Color.White,
                ),
            ) {
                if (syncState.busy) {
                    CircularProgressIndicator(
                        Modifier.size(20.dp),
                        color = if (transport == SyncTransport.LAN) ArenaVoid else Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Filled.Link, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (transport == SyncTransport.LAN) "CREATE LAN RING & QR CODE" else "CREATE RING & QR CODE",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
        }

        val joinCard: @Composable (Modifier) -> Unit = { cardModifier ->
            // 2. Join Ring Card (QR Scan + Auto-Discovery + 6-Char Code)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ArenaSurfaceElevated,
                border = BorderStroke(1.dp, GoldAmber.copy(alpha = 0.6f)),
                modifier = cardModifier,
            ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Groups, null, tint = GoldAmber)
                Text(
                    text = "JOIN AS CORNER JUDGE / DISPLAY",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = GoldAmber,
                )
            }
            Spacer(Modifier.height(10.dp))

            // Role & Seat Selection first so QR scan connects immediately with the chosen seat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SetupChoiceChip(
                    label = "Corner Judge",
                    selected = selectedRole == RingRole.JUDGE,
                    onClick = { selectedRole = RingRole.JUDGE },
                    accent = GoldAmber,
                    modifier = Modifier.weight(1f),
                )
                SetupChoiceChip(
                    label = "Coach Display",
                    selected = selectedRole == RingRole.DISPLAY,
                    onClick = { selectedRole = RingRole.DISPLAY },
                    accent = SuccessGreen,
                    modifier = Modifier.weight(1f),
                )
            }

            if (selectedRole == RingRole.JUDGE) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "SELECT JUDGE SEAT",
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
                    listOf(1, 2, 3, 4).forEach { seat ->
                        SetupChoiceChip(
                            label = "J$seat",
                            selected = seatNumber == seat,
                            onClick = { seatNumber = seat },
                            accent = GoldAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Primary fast-connect action: Scan QR Code
            Button(
                onClick = { showQrScanner = true },
                enabled = !syncState.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("scan_qr_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldAmber,
                    contentColor = ArenaVoid,
                ),
            ) {
                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "SCAN HOST QR CODE",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    letterSpacing = 0.5.sp,
                )
            }

            // LAN Auto-Discovery section
            if (transport == SyncTransport.LAN) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NEARBY RINGS ON WI-FI (${syncState.discoveredLanRings.size})",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = SuccessGreen,
                    )
                    OutlinedButton(
                        onClick = onStartLanDiscovery,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Filled.Refresh, null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RESCAN", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = SuccessGreen)
                    }
                }

                syncState.lanDiscoveryStatus?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                    )
                }

                if (syncState.discoveredLanRings.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        syncState.discoveredLanRings.forEach { ring ->
                            DiscoveredRingRow(
                                ring = ring,
                                onSelect = {
                                    joinCode = ring.ringCode
                                    hostIp = ring.hostIp
                                    hostPortText = ring.port.toString()
                                    onJoinLanRing(
                                        ring.hostIp,
                                        ring.port,
                                        ring.ringCode,
                                        selectedRole,
                                        effectiveSeat,
                                        effectiveLabel,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = ArenaBorder)
                Text(
                    text = "OR ENTER 6-CHAR CODE",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = InkMuted,
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = ArenaBorder)
            }
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = joinCode,
                onValueChange = { input ->
                    joinCode = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                },
                label = { Text("6-Character Ring Code") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_ring_code_input"),
            )

            if (transport == SyncTransport.LAN) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = hostIp,
                        onValueChange = { hostIp = it.trim().take(45) },
                        label = { Text("Host IP (if not auto-found)") },
                        placeholder = { Text("192.168.1.24") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("join_lan_ip_input"),
                    )
                    OutlinedTextField(
                        value = hostPortText,
                        onValueChange = { hostPortText = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("join_lan_port_input"),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = customLabel,
                onValueChange = { customLabel = it.take(30) },
                label = {
                    Text(if (selectedRole == RingRole.JUDGE) "Label (optional, e.g. Judge $seatNumber)" else "Display Name (optional)")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(12.dp))

            val portNum = hostPortText.toIntOrNull() ?: LanSyncProtocol.DEFAULT_PORT
            val canJoin = if (transport == SyncTransport.LAN) {
                !syncState.busy && joinCode.length == 6 && (
                    hostIp.isNotBlank() ||
                        syncState.discoveredLanRings.any { it.ringCode == joinCode }
                    )
            } else {
                !syncState.busy && joinCode.length == 6
            }

            OutlinedButton(
                onClick = {
                    if (transport == SyncTransport.LAN) {
                        val matched = syncState.discoveredLanRings.firstOrNull { it.ringCode == joinCode }
                        val ipToUse = hostIp.ifBlank { matched?.hostIp.orEmpty() }
                        val portToUse = if (hostIp.isNotBlank()) portNum else (matched?.port ?: portNum)
                        onJoinLanRing(ipToUse, portToUse, joinCode, selectedRole, effectiveSeat, effectiveLabel)
                    } else {
                        onJoinCloudRing(joinCode, selectedRole, effectiveSeat, effectiveLabel)
                    }
                },
                enabled = canJoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("join_ring_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, if (canJoin) GoldAmber else ArenaBorder),
            ) {
                Text(
                    text = "JOIN RING ${joinCode.ifBlank { "" }}",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = if (canJoin) GoldAmber else InkMuted,
                )
            }
        }
    }
        }

        if (twoColumnTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                hostCard(Modifier.weight(1f))
                joinCard(Modifier.weight(1.15f))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                hostCard(Modifier.fillMaxWidth())
                joinCard(Modifier.fillMaxWidth())
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            onDismiss = { showQrScanner = false },
            onQrScanned = { raw ->
                showQrScanner = false
                val parsed = RingQrPayload.parse(raw)
                if (parsed == null) {
                    Toast.makeText(context, "Unrecognized QR code. Scan a TKD Score Ring QR.", Toast.LENGTH_LONG).show()
                    return@QrScannerDialog
                }

                joinCode = parsed.ringCode
                when (parsed.transport) {
                    SyncTransport.LAN -> {
                        val ip = parsed.hostIp.orEmpty()
                        val port = parsed.port ?: LanSyncProtocol.DEFAULT_PORT
                        hostIp = ip
                        hostPortText = port.toString()
                        if (ip.isNotBlank()) {
                            onJoinLanRing(ip, port, parsed.ringCode, selectedRole, effectiveSeat, effectiveLabel)
                        } else {
                            Toast.makeText(context, "Loaded Ring ${parsed.ringCode}. Enter Host IP or pick from Wi-Fi list.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    SyncTransport.CLOUD -> {
                        if (isSignedIn) {
                            onJoinCloudRing(parsed.ringCode, selectedRole, effectiveSeat, effectiveLabel)
                        } else {
                            Toast.makeText(context, "Ring ${parsed.ringCode} is a Cloud ring. Sign in with Google to join.", Toast.LENGTH_LONG).show()
                            onSwitchToCloudAuth()
                        }
                    }
                    null -> {
                        if (transport == SyncTransport.CLOUD) {
                            onJoinCloudRing(parsed.ringCode, selectedRole, effectiveSeat, effectiveLabel)
                        } else {
                            val match = syncState.discoveredLanRings.firstOrNull { it.ringCode == parsed.ringCode }
                            if (match != null) {
                                hostIp = match.hostIp
                                hostPortText = match.port.toString()
                                onJoinLanRing(match.hostIp, match.port, parsed.ringCode, selectedRole, effectiveSeat, effectiveLabel)
                            } else {
                                Toast.makeText(context, "Code ${parsed.ringCode} filled. Tap a nearby Wi-Fi ring or enter Host IP.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun DiscoveredRingRow(
    ring: DiscoveredLanRing,
    onSelect: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SuccessGreen.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("discovered_ring_${ring.ringCode}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RING ${ring.ringCode}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = InkPrimary,
                )
                Text(
                    text = "${ring.hostIp}:${ring.port}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = InkSecondary,
                )
            }
            Text(
                text = "TAP TO JOIN",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                color = SuccessGreen,
            )
        }
    }
}

@Composable
private fun SetupChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else ArenaVoid.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else ArenaBorder,
        ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (selected) InkPrimary else InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
