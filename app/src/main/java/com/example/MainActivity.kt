package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.model.AppTab
import com.example.sync.RingSyncRepository
import com.example.sync.RingSyncUiState
import com.example.sync.SyncTransport
import com.example.sync.signOutGoogle
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveMatchScreen
import com.example.ui.screens.RingSyncWorkspace
import com.example.ui.screens.RulesSettingsScreen
import com.example.ui.screens.SyncAuthScreen
import com.example.ui.theme.ArenaSurface
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.TkdScoreTheme
import com.example.viewmodel.LanSyncViewModel
import com.example.viewmodel.MatchViewModel
import com.example.viewmodel.RingSyncViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TkdScoreTheme {
                TkdScoreApp()
            }
        }
    }
}

@Composable
fun TkdScoreApp(
    viewModel: MatchViewModel = viewModel(),
    lanSyncViewModel: LanSyncViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.matchHistory.collectAsStateWithLifecycle()
    val lanSyncState by lanSyncViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTransport by remember { mutableStateOf(SyncTransport.LAN) }

    // Observe Firebase Auth session for auth-gated Cloud Ring Sync multi-device features
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Scope Cloud RingSyncViewModel strictly to authenticated user UID
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val syncUid = currentUser?.uid
    val cloudSyncViewModel: RingSyncViewModel? = if (syncUid != null) {
        key(syncUid) {
            viewModel(
                key = "ring_sync_$syncUid",
                factory = viewModelFactory {
                    initializer {
                        RingSyncViewModel(
                            currentUserId = syncUid,
                            repository = RingSyncRepository(context.applicationContext),
                        )
                    }
                },
            )
        }
    } else {
        null
    }

    val cloudSyncState: RingSyncUiState = cloudSyncViewModel?.uiState?.collectAsStateWithLifecycle()?.value
        ?: RingSyncUiState(selectedTransport = SyncTransport.CLOUD)

    // Wire host live broadcast & 2-of-3 corner judge consensus confirmation for both LAN and Cloud
    LaunchedEffect(cloudSyncViewModel, lanSyncViewModel, state) {
        val applyScore: (com.example.model.Corner, com.example.model.TechniqueType, String) -> Unit =
            { corner, technique, _ -> viewModel.scoreTechnique(corner, technique) }
        cloudSyncViewModel?.onConsensusConfirmed = applyScore
        lanSyncViewModel.onConsensusConfirmed = applyScore
        cloudSyncViewModel?.syncMatchStateFromHost(state)
        lanSyncViewModel.syncMatchStateFromHost(state)
    }

    val activeRingCode = lanSyncState.activeRingCode ?: cloudSyncState.activeRingCode

    if (state.activeTab != AppTab.MATCH) {
        BackHandler {
            viewModel.setActiveTab(AppTab.MATCH)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        if (useNavRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                NavigationRail(
                    containerColor = ArenaSurface,
                    contentColor = InkPrimary,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = state.activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.setActiveTab(tab) },
                            icon = { TabIcon(tab, selected) },
                            label = {
                                Text(
                                    text = tabLabel(tab),
                                    fontFamily = BarlowCondensedFamily,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ArenaVoid,
                                selectedTextColor = GoldAmber,
                                indicatorColor = GoldAmber,
                                unselectedIconColor = InkMuted,
                                unselectedTextColor = InkMuted,
                            ),
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    TabContent(
                        activeTab = state.activeTab,
                        viewModel = viewModel,
                        state = state,
                        history = history,
                        selectedTransport = selectedTransport,
                        onSelectTransport = { selectedTransport = it },
                        activeRingCode = activeRingCode,
                        userEmail = currentUser?.email,
                        isSignedIn = currentUser != null,
                        lanSyncState = lanSyncState,
                        lanSyncViewModel = lanSyncViewModel,
                        cloudSyncState = cloudSyncState,
                        cloudSyncViewModel = cloudSyncViewModel,
                        onSignedIn = { currentUser = Firebase.auth.currentUser },
                        onSignOut = {
                            signOutGoogle(
                                credentialManager = credentialManager,
                                scope = scope,
                                beforeSignOut = { cloudSyncViewModel?.stopObservers() },
                                onSignOutComplete = { currentUser = null },
                            )
                        },
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = ArenaVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = ArenaSurface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.setActiveTab(tab) },
                                icon = { TabIcon(tab, selected) },
                                label = {
                                    Text(
                                        text = tabLabel(tab),
                                        fontFamily = BarlowCondensedFamily,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArenaVoid,
                                    selectedTextColor = GoldAmber,
                                    indicatorColor = GoldAmber,
                                    unselectedIconColor = InkMuted,
                                    unselectedTextColor = InkMuted,
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    TabContent(
                        activeTab = state.activeTab,
                        viewModel = viewModel,
                        state = state,
                        history = history,
                        selectedTransport = selectedTransport,
                        onSelectTransport = { selectedTransport = it },
                        activeRingCode = activeRingCode,
                        userEmail = currentUser?.email,
                        isSignedIn = currentUser != null,
                        lanSyncState = lanSyncState,
                        lanSyncViewModel = lanSyncViewModel,
                        cloudSyncState = cloudSyncState,
                        cloudSyncViewModel = cloudSyncViewModel,
                        onSignedIn = { currentUser = Firebase.auth.currentUser },
                        onSignOut = {
                            signOutGoogle(
                                credentialManager = credentialManager,
                                scope = scope,
                                beforeSignOut = { cloudSyncViewModel?.stopObservers() },
                                onSignOutComplete = { currentUser = null },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    activeTab: AppTab,
    viewModel: MatchViewModel,
    state: com.example.model.MatchUiState,
    history: List<com.example.data.MatchHistoryEntity>,
    selectedTransport: SyncTransport,
    onSelectTransport: (SyncTransport) -> Unit,
    activeRingCode: String?,
    userEmail: String?,
    isSignedIn: Boolean,
    lanSyncState: RingSyncUiState,
    lanSyncViewModel: LanSyncViewModel,
    cloudSyncState: RingSyncUiState,
    cloudSyncViewModel: RingSyncViewModel?,
    onSignedIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    when (activeTab) {
        AppTab.MATCH -> LiveMatchScreen(
            state = state,
            onToggleTimer = viewModel::toggleTimer,
            onResetClock = viewModel::resetRoundClock,
            onAdjustClockMillis = viewModel::adjustClockMillis,
            onScoreTechnique = viewModel::scoreTechnique,
            onAddGamJeom = { viewModel.addGamJeom(it) },
            onTagLastGamJeomReason = viewModel::tagLastGamJeomReason,
            onManualAdjust = viewModel::manualAdjustScore,
            onUndo = viewModel::undo,
            onSwapCorners = viewModel::swapCorners,
            onToggleSound = viewModel::toggleSound,
            onToggleHaptics = viewModel::toggleHaptics,
            onUpdateFighters = viewModel::updateFighters,
            onSelectTiebreakerWinner = viewModel::selectTiebreakerWinner,
            onProceedRoundEnd = viewModel::proceedFromRoundEnd,
            onSkipRest = viewModel::skipRestAndStartNextRound,
            onRematch = { viewModel.startFreshMatch(keepNames = true) },
            onNewMatch = { viewModel.startFreshMatch(keepNames = false) },
            onViewHistory = { viewModel.setActiveTab(AppTab.HISTORY) },
            onDeclareRsc = viewModel::declareRscWinner,
            activeRingCode = activeRingCode,
            onOpenSync = { viewModel.setActiveTab(AppTab.SYNC) },
        )
        AppTab.SYNC -> {
            // Keep showing whichever transport has an active connection
            val effectiveTransport = when {
                lanSyncState.activeRingCode != null -> SyncTransport.LAN
                cloudSyncState.activeRingCode != null -> SyncTransport.CLOUD
                else -> selectedTransport
            }

            if (effectiveTransport == SyncTransport.LAN) {
                RingSyncWorkspace(
                    transport = SyncTransport.LAN,
                    onSelectTransport = onSelectTransport,
                    isSignedIn = isSignedIn,
                    userEmail = userEmail,
                    matchState = state,
                    syncState = lanSyncState,
                    onCreateHostRing = { consensus -> lanSyncViewModel.hostLanRing(state, consensus) },
                    onJoinCloudRing = { code, role, seat, label ->
                        onSelectTransport(SyncTransport.CLOUD)
                        cloudSyncViewModel?.joinRing(code, role, seat, label)
                    },
                    onJoinLanRing = lanSyncViewModel::joinLanRing,
                    onStartLanDiscovery = lanSyncViewModel::startDiscovery,
                    onStopLanDiscovery = lanSyncViewModel::stopDiscovery,
                    onRefreshHostIp = lanSyncViewModel::refreshLocalIp,
                    onSetConsensusMode = { req -> lanSyncViewModel.setConsensusMode(req, state) },
                    onJudgeTap = lanSyncViewModel::submitJudgeTap,
                    onDisconnect = lanSyncViewModel::disconnectLanRing,
                    onSignedIn = onSignedIn,
                    onSignOut = onSignOut,
                    onGoToMatchBoard = { viewModel.setActiveTab(AppTab.MATCH) },
                )
            } else {
                if (!isSignedIn || cloudSyncViewModel == null) {
                    SyncAuthScreen(
                        onSignedIn = onSignedIn,
                        onSwitchToLan = { onSelectTransport(SyncTransport.LAN) },
                    )
                } else {
                    RingSyncWorkspace(
                        transport = SyncTransport.CLOUD,
                        onSelectTransport = onSelectTransport,
                        isSignedIn = true,
                        userEmail = userEmail,
                        matchState = state,
                        syncState = cloudSyncState,
                        onCreateHostRing = { consensus -> cloudSyncViewModel.createAndHostRing(state, consensus) },
                        onJoinCloudRing = cloudSyncViewModel::joinRing,
                        onJoinLanRing = { ip, port, code, role, seat, label ->
                            onSelectTransport(SyncTransport.LAN)
                            lanSyncViewModel.joinLanRing(ip, port, code, role, seat, label)
                        },
                        onStartLanDiscovery = lanSyncViewModel::startDiscovery,
                        onStopLanDiscovery = lanSyncViewModel::stopDiscovery,
                        onSetConsensusMode = { req -> cloudSyncViewModel.setConsensusMode(req, state) },
                        onJudgeTap = cloudSyncViewModel::submitJudgeTap,
                        onDisconnect = cloudSyncViewModel::disconnectRing,
                        onSignedIn = onSignedIn,
                        onSignOut = onSignOut,
                        onGoToMatchBoard = { viewModel.setActiveTab(AppTab.MATCH) },
                    )
                }
            }
        }
        AppTab.HISTORY -> HistoryScreen(
            matches = history,
            onDeleteMatch = viewModel::deleteHistoryMatch,
            onClearAll = viewModel::clearHistory,
        )
        AppTab.RULES -> RulesSettingsScreen(
            state = state,
            onUpdateFighters = viewModel::updateFighters,
            onUpdateRules = viewModel::updateRules,
            onPreviewCue = viewModel::previewSoundEffect,
            onReturnToMatch = { viewModel.setActiveTab(AppTab.MATCH) },
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean) {
    val icon = when (tab) {
        AppTab.MATCH -> if (selected) Icons.Filled.SportsMartialArts else Icons.Outlined.SportsMartialArts
        AppTab.SYNC -> if (selected) Icons.Filled.Devices else Icons.Outlined.Devices
        AppTab.HISTORY -> if (selected) Icons.Filled.History else Icons.Outlined.History
        AppTab.RULES -> if (selected) Icons.Filled.MenuBook else Icons.Outlined.MenuBook
    }
    Icon(imageVector = icon, contentDescription = tabLabel(tab))
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.MATCH -> stringResource(R.string.nav_match)
    AppTab.SYNC -> stringResource(R.string.nav_sync)
    AppTab.HISTORY -> stringResource(R.string.nav_history)
    AppTab.RULES -> stringResource(R.string.nav_rules)
}
