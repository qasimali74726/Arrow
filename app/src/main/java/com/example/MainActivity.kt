package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.audio.GameAudioEngine
import com.example.data.local.PreferencesManager
import com.example.data.local.stringsForLanguage
import com.example.data.model.UserProfile
import com.example.data.notifications.NotificationHelper
import com.example.data.remote.GameRepository
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.authStateFlow
import com.example.data.remote.signOutUser
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.AnalyticsProfileScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunitySettingsScreen
import com.example.ui.screens.CompeteScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.StoreMarketScreen
import com.example.ui.theme.ArrowDriftTheme
import com.example.ui.viewmodel.ArrowDriftViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.NetworkMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private const val ROUTE_PLAY = "play"
private const val ROUTE_COMPETE = "compete"
private const val ROUTE_ECONOMY = "economy"
private const val ROUTE_STATS = "stats"
private const val ROUTE_HUB = "hub"

private data class NavTab(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val audioEngine = GameAudioEngine()
    private val preferencesManager by lazy { PreferencesManager(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)

        setContent {
            val prefs by preferencesManager.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.AppPreferences()
            )

            LaunchedEffect(prefs.musicEnabled, prefs.musicVolume, prefs.sfxEnabled, prefs.sfxVolume) {
                audioEngine.updateSettings(
                    musicEnabled = prefs.musicEnabled,
                    musicVolume = prefs.musicVolume,
                    sfxEnabled = prefs.sfxEnabled,
                    sfxVolume = prefs.sfxVolume
                )
            }

            ArrowDriftTheme(
                themeMode = prefs.themeMode,
                highContrast = prefs.highContrastMode
            ) {
                AppRoot(
                    audioEngine = audioEngine,
                    preferencesManager = preferencesManager
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        audioEngine.startMusic()
    }

    override fun onPause() {
        super.onPause()
        audioEngine.stopMusic()
    }
}

@Composable
private fun AppRoot(
    audioEngine: GameAudioEngine,
    preferencesManager: PreferencesManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            kotlinx.coroutines.delay(450L)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            ArrowDriftApp(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "VectorPlayer",
                audioEngine = audioEngine,
                preferencesManager = preferencesManager,
                onSignOut = {
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }
}

@Composable
private fun ArrowDriftApp(
    currentUserId: String,
    initialDisplayName: String,
    audioEngine: GameAudioEngine,
    preferencesManager: PreferencesManager,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ArrowDriftViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = GameRepository.createConfiguredFirestore(app)
                ArrowDriftViewModel(
                    repository = GameRepository(db),
                    preferencesManager = preferencesManager,
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val levelHistory by viewModel.levelHistory.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val guildsState by viewModel.guildsState.collectAsStateWithLifecycle()
    val guildMessages by viewModel.activeGuildMessages.collectAsStateWithLifecycle()
    val marketplaceState by viewModel.marketplaceState.collectAsStateWithLifecycle()
    val communityPosts by viewModel.communityPosts.collectAsStateWithLifecycle()
    val feedbackReports by viewModel.myFeedbackReports.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isOnline by remember { NetworkMonitor.observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = true)

    val strings = remember(preferences.languageCode) {
        stringsForLanguage(preferences.languageCode)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: ROUTE_PLAY

    val navTabs = remember(strings) {
        listOf(
            NavTab(ROUTE_PLAY, strings.navPlay, Icons.Filled.PlayArrow, Icons.Outlined.PlayArrow),
            NavTab(ROUTE_COMPETE, strings.navCompete, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
            NavTab(ROUTE_ECONOMY, strings.navEconomy, Icons.Filled.Storefront, Icons.Outlined.Storefront),
            NavTab(ROUTE_STATS, strings.navStats, Icons.Filled.Analytics, Icons.Outlined.Analytics),
            NavTab(ROUTE_HUB, strings.navHub, Icons.Filled.Forum, Icons.Outlined.Forum)
        )
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeProfile: UserProfile = when (val p = profileState) {
        is UiState.Success -> p.data
        else -> viewModel.currentProfileOrNull() ?: UserProfile(userId = currentUserId, displayName = initialDisplayName)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (profileState is UiState.Loading && viewModel.currentProfileOrNull() == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (profileState is UiState.Error && viewModel.currentProfileOrNull() == null) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            EmptyStateCard(
                                icon = Icons.Filled.PlayArrow,
                                title = "Cloud Sync Issue",
                                subtitle = (profileState as UiState.Error).message
                            )
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_PLAY
                        ) {
                            composable(ROUTE_PLAY) {
                                PlayScreen(
                                    profile = activeProfile,
                                    session = session,
                                    levelHistory = levelHistory,
                                    preferences = preferences,
                                    strings = strings,
                                    isOnline = isOnline,
                                    audioEngine = audioEngine,
                                    onCellTap = viewModel::onCellTapped,
                                    onSelectLevel = viewModel::loadLevel,
                                    onUndo = viewModel::undoMove,
                                    onHint = viewModel::showHint,
                                    onRestart = viewModel::restartLevel,
                                    onLaunchTutorial = viewModel::launchTutorial,
                                    onAdvanceTutorial = viewModel::advanceTutorialStep,
                                    onDismissTutorial = viewModel::completeTutorial
                                )
                            }
                            composable(ROUTE_COMPETE) {
                                CompeteScreen(
                                    profile = activeProfile,
                                    strings = strings,
                                    leaderboardState = leaderboardState,
                                    guildsState = guildsState,
                                    guildMessages = guildMessages,
                                    onCreateGuild = viewModel::createGuild,
                                    onJoinGuild = viewModel::joinGuild,
                                    onSendGuildMessage = viewModel::sendGuildMessage,
                                    onClaimSeasonTier = viewModel::claimSeasonTier
                                )
                            }
                            composable(ROUTE_ECONOMY) {
                                StoreMarketScreen(
                                    profile = activeProfile,
                                    strings = strings,
                                    isOnline = isOnline,
                                    marketplaceState = marketplaceState,
                                    onPurchaseOrEquip = viewModel::purchaseOrEquipCosmetic,
                                    onListOnMarketplace = viewModel::listSkinOnMarketplace,
                                    onBuyListing = viewModel::buyMarketplaceListing,
                                    onCancelListing = viewModel::cancelMarketplaceListing,
                                    onClaimDailyReward = viewModel::claimDailyReward,
                                    onClaimReferral = viewModel::claimReferral
                                )
                            }
                            composable(ROUTE_STATS) {
                                AnalyticsProfileScreen(
                                    profile = activeProfile,
                                    levelHistory = levelHistory,
                                    strings = strings,
                                    onSaveProfile = viewModel::saveProfileCustomization,
                                    onSignOut = onSignOut
                                )
                            }
                            composable(ROUTE_HUB) {
                                CommunitySettingsScreen(
                                    profile = activeProfile,
                                    strings = strings,
                                    preferences = preferences,
                                    postsState = communityPosts,
                                    feedbackReports = feedbackReports,
                                    onCreatePost = viewModel::createForumPost,
                                    onToggleLike = viewModel::togglePostLike,
                                    onSubmitFeedback = viewModel::submitFeedback,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetMusicEnabled = viewModel::setMusicEnabled,
                                    onSetMusicVolume = viewModel::setMusicVolume,
                                    onSetSfxEnabled = viewModel::setSfxEnabled,
                                    onSetSfxVolume = viewModel::setSfxVolume,
                                    onSetHapticsEnabled = viewModel::setHapticsEnabled,
                                    onSetHighContrast = viewModel::setHighContrast,
                                    onSetReducedMotion = viewModel::setReducedMotion,
                                    onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                    onSetLanguage = viewModel::setLanguage,
                                    onLaunchTutorial = {
                                        viewModel.launchTutorial()
                                        navigateTab(ROUTE_PLAY)
                                    },
                                    onShowMessage = viewModel::showBanner
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
