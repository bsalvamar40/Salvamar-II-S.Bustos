package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.domain.TkdRulesEngine
import com.example.model.Corner
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.example.sync.RingQrPayload
import com.example.sync.RingRole
import com.example.sync.RingSession
import com.example.sync.RingSyncUiState
import com.example.sync.SyncConnectionState
import com.example.sync.SyncTransport
import com.example.sync.attemptAutoSignIn
import com.example.sync.onGoogleSignInClicked
import androidx.compose.foundation.layout.BoxWithConstraints
import com.example.ui.components.ArenaDisplayDialog
import com.example.ui.components.ArenaDisplaySnapshot
import com.example.ui.components.EnlargedQrDialog
import com.example.ui.components.KeepScreenOnEffect
import com.example.ui.components.RingQrImage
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

@Composable
fun SyncAuthScreen(
    onSignedIn: () -> Unit,
    onSwitchToLan: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onSignedIn,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(ArenaVoid, Color(0xFF0A1220), ArenaVoid)),
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ArenaSurfaceElevated,
            border = BorderStroke(1.5.dp, ChungBright.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("sync_auth_card"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = ChungBright.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, ChungBright),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Devices,
                            contentDescription = "Ring Sync",
                            tint = ChungBright,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "RING SYNC",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    letterSpacing = 1.sp,
                    color = InkPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Connect Center Table, Corner Judges (J1–J3), and Coach Displays in real time using a 6-character Ring Code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SyncFeatureRow(Icons.Filled.Cast, "Live Host broadcast of scores, clock & Gam-jeoms", ChungBright)
                    SyncFeatureRow(Icons.Filled.Groups, "2-of-3 Corner Judge voting consensus auto-scores", GoldAmber)
                    SyncFeatureRow(Icons.Filled.Tv, "Read-only Spectator / Coach display mirroring", SuccessGreen)
                }

                errorMessage?.let { msg ->
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CriticalRedDeep.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, CriticalRed),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onSignedIn()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            },
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChungBright,
                        contentColor = Color.White,
                    ),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "SIGN IN WITH GOOGLE",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }

                if (onSwitchToLan != null) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSwitchToLan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_lan_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SuccessGreen),
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "USE LOCAL LAN (NO LOGIN / OFFLINE)",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = SuccessGreen,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    accent: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
    }
}

@Composable
fun RingSyncWorkspace(
    transport: SyncTransport,
    onSelectTransport: (SyncTransport) -> Unit,
    isSignedIn: Boolean,
    userEmail: String?,
    matchState: MatchUiState,
    syncState: RingSyncUiState,
    onCreateHostRing: (Int) -> Unit,
    onJoinCloudRing: (String, RingRole, Int, String) -> Unit,
    onJoinLanRing: (String, Int, String, RingRole, Int, String) -> Unit,
    onStartLanDiscovery: () -> Unit,
    onStopLanDiscovery: () -> Unit,
    onRefreshHostIp: () -> Unit = {},
    onSetConsensusMode: (Int) -> Unit,
    onJudgeTap: (Corner, TechniqueType) -> Unit,
    onDisconnect: () -> Unit,
    onSignedIn: () -> Unit,
    onSignOut: () -> Unit,
    onGoToMatchBoard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isConnected = syncState.connection is SyncConnectionState.Connected

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(ArenaVoid, Color(0xFF0A1220), ArenaVoid)),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isTabletWide = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1120.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row with transport/user badge + optional sign out
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RING SYNC",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        letterSpacing = 0.8.sp,
                        color = InkPrimary,
                    )
                    Text(
                        text = when (transport) {
                            SyncTransport.LAN -> syncState.lanLocalIp?.let { "Local Wi-Fi · This device: $it" }
                                ?: "Local Wi-Fi / Hotspot · No internet required"
                            SyncTransport.CLOUD -> userEmail ?: "Signed in with Google"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (transport == SyncTransport.LAN) SuccessGreen else InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (transport == SyncTransport.CLOUD && isSignedIn) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sync_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = InkSecondary,
                        )
                    }
                }
            }

            if (!isConnected) {
                SyncTransportSwitcher(
                    selected = transport,
                    onSelect = onSelectTransport,
                )
            }

            syncState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CriticalRedDeep.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, CriticalRed),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            when (val conn = syncState.connection) {
                is SyncConnectionState.Connected -> {
                    when (conn.role) {
                        RingRole.HOST -> HostConnectedView(
                            ringCode = conn.ringCode,
                            transport = conn.transport,
                            endpointAddress = conn.endpointAddress,
                            lanLocalIp = syncState.lanLocalIp,
                            lanPort = syncState.lanPort,
                            discoveryStatus = syncState.lanDiscoveryStatus,
                            syncState = syncState,
                            matchState = matchState,
                            onCopyCode = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Ring Code", conn.ringCode))
                                Toast.makeText(context, "Copied Ring Code: ${conn.ringCode}", Toast.LENGTH_SHORT).show()
                            },
                            onCopyEndpoint = { ep ->
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("LAN Address", ep))
                                Toast.makeText(context, "Copied Address: $ep", Toast.LENGTH_SHORT).show()
                            },
                            onRefreshHostIp = onRefreshHostIp,
                            onSetConsensusMode = onSetConsensusMode,
                            onGoToMatchBoard = onGoToMatchBoard,
                            onCloseRing = onDisconnect,
                        )
                        RingRole.JUDGE -> JudgePadView(
                            ringCode = conn.ringCode,
                            judgeLabel = if (conn.transport == SyncTransport.LAN) "${conn.label} · LAN" else conn.label,
                            session = syncState.session,
                            lastTapSummary = syncState.lastJudgeTapSummary,
                            onJudgeTap = onJudgeTap,
                            onLeave = onDisconnect,
                        )
                        RingRole.DISPLAY -> SpectatorDisplayView(
                            ringCode = conn.ringCode,
                            transport = conn.transport,
                            session = syncState.session,
                            autoFullscreenOnTablet = isTabletWide,
                            onLeave = onDisconnect,
                        )
                    }
                }
                else -> DisconnectedSyncSetup(
                    transport = transport,
                    isSignedIn = isSignedIn,
                    syncState = syncState,
                    onCreateHostRing = onCreateHostRing,
                    onJoinCloudRing = onJoinCloudRing,
                    onJoinLanRing = onJoinLanRing,
                    onStartLanDiscovery = onStartLanDiscovery,
                    onStopLanDiscovery = onStopLanDiscovery,
                    onSwitchToCloudAuth = { onSelectTransport(SyncTransport.CLOUD) },
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HostConnectedView(
    ringCode: String,
    transport: SyncTransport,
    endpointAddress: String?,
    lanLocalIp: String?,
    lanPort: Int,
    discoveryStatus: String?,
    syncState: RingSyncUiState,
    matchState: MatchUiState,
    onCopyCode: () -> Unit,
    onCopyEndpoint: (String) -> Unit,
    onRefreshHostIp: () -> Unit,
    onSetConsensusMode: (Int) -> Unit,
    onGoToMatchBoard: () -> Unit,
    onCloseRing: () -> Unit,
) {
    KeepScreenOnEffect()
    var showEnlargedQr by remember { mutableStateOf(false) }
    var showHostDisplay by remember { mutableStateOf(false) }
    val qrPayload = remember(transport, ringCode, lanLocalIp, lanPort) {
        if (transport == SyncTransport.LAN) {
            RingQrPayload.encodeLan(ringCode = ringCode, hostIp = lanLocalIp, port = lanPort)
        } else {
            RingQrPayload.encodeCloud(ringCode = ringCode)
        }
    }
    val modeLabel = if (transport == SyncTransport.LAN) "LOCAL LAN" else "CLOUD SYNC"

    // Shareable QR + Ring Code Hero Card
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(2.dp, SuccessGreen),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("host_ring_code_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(SuccessGreen),
                )
                Text(
                    text = if (transport == SyncTransport.LAN) {
                        "LAN RING LIVE · NO INTERNET NEEDED"
                    } else {
                        "CLOUD RING LIVE · SHARE QR OR CODE"
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = SuccessGreen,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Scannable QR Code (tap to enlarge for table-side scanning)
            Box(
                modifier = Modifier
                    .clickable { showEnlargedQr = true }
                    .testTag("host_ring_qr_code"),
                contentAlignment = Alignment.Center,
            ) {
                RingQrImage(
                    payload = qrPayload,
                    size = 168.dp,
                    contentDescription = "Ring $ringCode QR Code. Tap to enlarge.",
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.QrCode2, null, tint = GoldAmber, modifier = Modifier.size(14.dp))
                Text(
                    text = "Tap QR to enlarge for judges to scan",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = InkMuted,
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = ringCode,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    letterSpacing = 6.sp,
                    color = InkPrimary,
                    modifier = Modifier.testTag("active_ring_code_text"),
                )
                IconButton(
                    onClick = onCopyCode,
                    modifier = Modifier.testTag("copy_ring_code_button"),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Ring Code", tint = GoldAmber)
                }
            }

            if (transport == SyncTransport.LAN) {
                if (lanLocalIp.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldAmber.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, GoldAmber),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.WarningAmber, null, tint = GoldAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "No Wi-Fi or Hotspot IP detected",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = GoldAmber,
                                )
                            }
                            Text(
                                text = "Turn on Wi-Fi or Mobile Hotspot on this device so judges can reach it, then refresh IP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                textAlign = TextAlign.Center,
                            )
                            OutlinedButton(
                                onClick = onRefreshHostIp,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("refresh_host_ip_button"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldAmber),
                            ) {
                                Icon(Icons.Filled.Refresh, null, tint = GoldAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("REFRESH IP", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, color = GoldAmber)
                            }
                        }
                    }
                } else if (!endpointAddress.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ArenaVoid.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, ArenaBorder),
                            modifier = Modifier.clickable { onCopyEndpoint(endpointAddress) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.Wifi, null, tint = SuccessGreen, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "IP $endpointAddress",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = InkPrimary,
                                )
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy IP address", tint = InkSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                        IconButton(
                            onClick = onRefreshHostIp,
                            modifier = Modifier.testTag("refresh_host_ip_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh host IP", tint = SuccessGreen)
                        }
                    }
                }
                discoveryStatus?.let { msg ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Keep both devices on the same Wi-Fi or this device's hotspot (client isolation off).",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Live Score: ${matchState.chungName} ${matchState.chung.score} – ${matchState.hong.score} ${matchState.hongName}",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onGoToMatchBoard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChungBright),
                ) {
                    Icon(Icons.Filled.SportsMartialArts, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SCOREBOARD", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = { showHostDisplay = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("host_fullscreen_display_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldAmber),
                ) {
                    Icon(Icons.Filled.Fullscreen, null, tint = GoldAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("DISPLAY", color = GoldAmber, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCloseRing,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("close_ring_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CriticalRed),
                ) {
                    Icon(Icons.Filled.LinkOff, null, tint = CriticalRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CLOSE", color = CriticalRed, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showHostDisplay) {
        ArenaDisplayDialog(
            snapshot = ArenaDisplaySnapshot(
                division = matchState.division,
                badgeText = "RING $ringCode · $modeLabel",
                currentRound = matchState.currentRound,
                phaseLabel = matchState.phase::class.simpleName ?: "LIVE",
                remainingMillis = matchState.remainingMillis,
                chungName = matchState.chungName,
                chungScore = matchState.chung.score,
                chungGamJeoms = matchState.chung.gamJeoms,
                chungRoundWins = matchState.chungRoundWins,
                hongName = matchState.hongName,
                hongScore = matchState.hong.score,
                hongGamJeoms = matchState.hong.gamJeoms,
                hongRoundWins = matchState.hongRoundWins,
                gamJeomLimit = matchState.rules.gamJeomLimit,
                lastEventText = matchState.currentEventLog?.description ?: matchState.statusBanner.orEmpty(),
            ),
            onDismiss = { showHostDisplay = false },
        )
    }

    if (showEnlargedQr) {
        EnlargedQrDialog(
            ringCode = ringCode,
            modeLabel = modeLabel,
            endpointAddress = if (transport == SyncTransport.LAN) endpointAddress else null,
            payload = qrPayload,
            onDismiss = { showEnlargedQr = false },
        )
    }

    // Consensus Switch
    val currentConsensus = (syncState.session?.consensusCount ?: 2L).toInt()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectableChip(
            label = "2-of-3 WT Official",
            selected = currentConsensus == 2,
            onClick = { onSetConsensusMode(2) },
            accent = GoldAmber,
            modifier = Modifier.weight(1f),
        )
        SelectableChip(
            label = "1-Judge Direct",
            selected = currentConsensus == 1,
            onClick = { onSetConsensusMode(1) },
            accent = ChungBright,
            modifier = Modifier.weight(1f),
        )
    }

    if (currentConsensus == 2 && syncState.judgeCount < 2) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = GoldAmber.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, GoldAmber),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "2-of-3 mode needs 2 different judges to tap the same kick within 2s. Only ${syncState.judgeCount} judge connected — switch to 1-Judge Direct for instant scoring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary,
                )
                Button(
                    onClick = { onSetConsensusMode(1) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("switch_one_judge_direct_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAmber, contentColor = ArenaVoid),
                ) {
                    Text(
                        text = "SWITCH TO 1-JUDGE DIRECT",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }

    // Confirmed Consensus Toast Card
    AnimatedVisibility(visible = syncState.lastConsensusBanner != null) {
        syncState.lastConsensusBanner?.let { banner ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SuccessGreen.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, SuccessGreen),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Text(banner, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = SuccessGreen)
                }
            }
        }
    }

    // Connected Devices List
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(1.dp, ArenaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "CONNECTED OFFICIALS (${syncState.members.size})",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = GoldAmber,
            )
            syncState.members.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(m.displayLabel, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when (m.role) {
                            "HOST" -> ChungBright.copy(alpha = 0.22f)
                            "JUDGE" -> GoldAmber.copy(alpha = 0.22f)
                            else -> SuccessGreen.copy(alpha = 0.22f)
                        },
                    ) {
                        Text(
                            text = if (m.role == "JUDGE") "JUDGE #${m.seatNumber}" else m.role,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = when (m.role) {
                                "HOST" -> ChungBright
                                "JUDGE" -> GoldAmber
                                else -> SuccessGreen
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }

    // Incoming Pending Judge Votes
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(1.dp, ArenaBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "INCOMING JUDGE VOTES (${syncState.pendingVotes.size})",
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = InkPrimary,
            )
            if (syncState.pendingVotes.isEmpty()) {
                Text(
                    text = "Waiting for corner judges to tap scoring techniques...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
            } else {
                syncState.pendingVotes.take(6).forEach { vote ->
                    val cornerColor = if (vote.corner == "CHUNG") ChungBright else HongBright
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ArenaVoid.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, cornerColor.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${vote.judgeLabel} · ${vote.corner}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = cornerColor,
                                )
                                if (currentConsensus == 2) {
                                    Text(
                                        text = "Waiting for 2nd matching judge",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        color = GoldAmber,
                                    )
                                }
                            }
                            Text(
                                text = vote.technique.replace("_", " "),
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = InkPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JudgePadView(
    ringCode: String,
    judgeLabel: String,
    session: RingSession?,
    lastTapSummary: String?,
    onJudgeTap: (Corner, TechniqueType) -> Unit,
    onLeave: () -> Unit,
) {
    SyncedMiniScoreboardBanner(ringCode = ringCode, roleBadge = judgeLabel, session = session)

    val hostConsensus = (session?.consensusCount ?: 2L).toInt()
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (hostConsensus == 1) SuccessGreen.copy(alpha = 0.16f) else GoldAmber.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, if (hostConsensus == 1) SuccessGreen else GoldAmber),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (hostConsensus == 1) {
                "1-JUDGE DIRECT · Every tap scores immediately on host"
            } else {
                "2-OF-3 MODE · Needs 2 judges to tap the same kick within 2s"
            },
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (hostConsensus == 1) SuccessGreen else GoldAmber,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }

    AnimatedVisibility(visible = lastTapSummary != null) {
        lastTapSummary?.let { text ->
            val ackColor = when {
                text.startsWith("SCORED") -> SuccessGreen
                text.startsWith("NOT SCORED") -> CriticalRed
                else -> GoldAmber
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ackColor.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, ackColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = text,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ackColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }

    val spinHeadPts = (session?.spinningHeadPoints ?: 6L).toInt()

    // Giant Dual-Column Tactile Judge Scoring Pad
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        JudgeCornerColumn(
            corner = Corner.CHUNG,
            athleteName = session?.chungName ?: "CHUNG",
            spinHeadPts = spinHeadPts,
            onTap = { onJudgeTap(Corner.CHUNG, it) },
            modifier = Modifier.weight(1f),
        )
        JudgeCornerColumn(
            corner = Corner.HONG,
            athleteName = session?.hongName ?: "HONG",
            spinHeadPts = spinHeadPts,
            onTap = { onJudgeTap(Corner.HONG, it) },
            modifier = Modifier.weight(1f),
        )
    }

    OutlinedButton(
        onClick = onLeave,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("leave_ring_button"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CriticalRed),
    ) {
        Icon(Icons.Filled.LinkOff, null, tint = CriticalRed, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("LEAVE RING $ringCode", color = CriticalRed, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun JudgeCornerColumn(
    corner: Corner,
    athleteName: String,
    spinHeadPts: Int,
    onTap: (TechniqueType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isChung = corner == Corner.CHUNG
    val accent = if (isChung) ChungBright else HongBright
    val bg = if (isChung) ChungContainer else HongContainer
    val deep = if (isChung) ChungDeep else HongDeep

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, accent),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(deep, bg)))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = athleteName,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            listOf(
                Triple(TechniqueType.PUNCH, "+1", "PUNCH"),
                Triple(TechniqueType.TRUNK_KICK, "+2", "BODY KICK"),
                Triple(TechniqueType.HEAD_KICK, "+3", "HEAD KICK"),
                Triple(TechniqueType.SPIN_TRUNK, "+4", "SPIN BODY"),
                Triple(TechniqueType.SPIN_HEAD, "+$spinHeadPts", "SPIN HEAD"),
            ).forEach { (tech, ptsText, label) ->
                Surface(
                    onClick = { onTap(tech) },
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = if (tech.isTurning) 0.34f else 0.2f),
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("judge_${corner.name.lowercase()}_${tech.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = InkPrimary,
                        )
                        Text(
                            text = ptsText,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 26.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpectatorDisplayView(
    ringCode: String,
    transport: SyncTransport,
    session: RingSession?,
    autoFullscreenOnTablet: Boolean,
    onLeave: () -> Unit,
) {
    KeepScreenOnEffect()
    var showFullscreen by remember(ringCode, autoFullscreenOnTablet) {
        mutableStateOf(autoFullscreenOnTablet)
    }
    val modeLabel = if (transport == SyncTransport.LAN) "LAN LIVE" else "CLOUD LIVE"

    SyncedMiniScoreboardBanner(
        ringCode = ringCode,
        roleBadge = "DISPLAY · $modeLabel",
        session = session,
        large = true,
    )

    Button(
        onClick = { showFullscreen = true },
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("open_fullscreen_display_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GoldAmber, contentColor = ArenaVoid),
    ) {
        Icon(Icons.Filled.Fullscreen, null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "OPEN FULLSCREEN TABLET DISPLAY",
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp,
        )
    }

    OutlinedButton(
        onClick = onLeave,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("leave_ring_button"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ArenaBorder),
    ) {
        Icon(Icons.Filled.LinkOff, null, tint = InkSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("DISCONNECT DISPLAY", color = InkSecondary, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold)
    }

    if (showFullscreen) {
        ArenaDisplayDialog(
            snapshot = ArenaDisplaySnapshot(
                division = session?.division ?: "Senior Sparring",
                badgeText = "RING $ringCode · $modeLabel",
                currentRound = (session?.currentRound ?: 1L).toInt(),
                phaseLabel = session?.phase ?: "READY",
                remainingMillis = session?.remainingMillis ?: 120_000L,
                chungName = session?.chungName ?: "CHUNG",
                chungScore = (session?.chungScore ?: 0L).toInt(),
                chungGamJeoms = (session?.chungGamJeoms ?: 0L).toInt(),
                chungRoundWins = (session?.chungRoundWins ?: 0L).toInt(),
                hongName = session?.hongName ?: "HONG",
                hongScore = (session?.hongScore ?: 0L).toInt(),
                hongGamJeoms = (session?.hongGamJeoms ?: 0L).toInt(),
                hongRoundWins = (session?.hongRoundWins ?: 0L).toInt(),
                gamJeomLimit = 5,
                lastEventText = session?.lastEventText.orEmpty(),
            ),
            onDismiss = { showFullscreen = false },
            onDisconnect = {
                showFullscreen = false
                onLeave()
            },
        )
    }
}

@Composable
private fun SyncedMiniScoreboardBanner(
    ringCode: String,
    roleBadge: String,
    session: RingSession?,
    large: Boolean = false,
) {
    val remainingMs = session?.remainingMillis ?: 120_000L
    val isFinalTen = remainingMs in 1L..10_000L

    val flashTransition = rememberInfiniteTransition(label = "mirror_flash")
    val pulse by flashTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mirror_pulse",
    )

    val borderColor = if (isFinalTen) lerp(CriticalRed, GoldAmber, pulse) else SuccessGreen.copy(alpha = 0.65f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ArenaSurfaceElevated,
        border = BorderStroke(if (isFinalTen) 2.5.dp else 1.5.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .background(
                    if (isFinalTen) {
                        Brush.verticalGradient(listOf(CriticalRedDeep.copy(alpha = 0.5f + pulse * 0.35f), ArenaSurface))
                    } else {
                        Brush.verticalGradient(listOf(ArenaSurfaceElevated, ArenaSurface))
                    },
                )
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RING $ringCode · $roleBadge",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = SuccessGreen,
                )
                Text(
                    text = "R${session?.currentRound ?: 1} · ${session?.phase ?: "READY"}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = GoldAmber,
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = TkdRulesEngine.formatClock(remainingMs, showTenthsUnderTen = true),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (large) 56.sp else 38.sp,
                color = if (isFinalTen) GoldAmberSoft else InkPrimary,
            )

            if (isFinalTen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.WarningAmber, null, tint = CriticalRed, modifier = Modifier.size(16.dp))
                    Text(
                        text = "FINAL 10s · GAM-JEOM = +2 PTS",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = GoldAmber,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MirrorCornerBox(
                    name = session?.chungName ?: "CHUNG",
                    score = session?.chungScore ?: 0L,
                    gj = session?.chungGamJeoms ?: 0L,
                    wins = session?.chungRoundWins ?: 0L,
                    accent = ChungBright,
                    bg = ChungContainer,
                    large = large,
                    modifier = Modifier.weight(1f),
                )
                MirrorCornerBox(
                    name = session?.hongName ?: "HONG",
                    score = session?.hongScore ?: 0L,
                    gj = session?.hongGamJeoms ?: 0L,
                    wins = session?.hongRoundWins ?: 0L,
                    accent = HongBright,
                    bg = HongContainer,
                    large = large,
                    modifier = Modifier.weight(1f),
                )
            }

            session?.lastEventText?.takeIf { it.isNotBlank() }?.let { evt ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = evt,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MirrorCornerBox(
    name: String,
    score: Long,
    gj: Long,
    wins: Long,
    accent: Color,
    bg: Color,
    large: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = if (large) 16.dp else 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(name, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = accent, maxLines = 1)
            Text(
                text = score.toString(),
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (large) 64.sp else 44.sp,
                lineHeight = if (large) 64.sp else 46.sp,
                color = Color.White,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("GJ $gj", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = GoldAmber)
                if (wins > 0) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = GoldAmber, modifier = Modifier.size(13.dp))
                    Text("$wins", fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = InkPrimary)
                }
            }
        }
    }
}

@Composable
private fun SelectableChip(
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
