package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.FocusLockApplication
import com.example.R
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.authStateFlow
import com.example.ui.blocker.BlockerScreen
import com.example.ui.blocker.BlockerViewModel
import com.example.ui.focus.FocusScreen
import com.example.ui.focus.FocusUiEvent
import com.example.ui.focus.FocusViewModel
import com.example.ui.groups.GroupsTabRoot
import com.example.ui.insights.InsightsScreen
import com.example.ui.insights.InsightsViewModel
import com.example.ui.schedule.SchedulePlannerScreen
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.SoftTeal
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.onboarding.OnboardingPreferences
import com.example.ui.onboarding.OnboardingScreen

object FocusLockRoutes {
    const val FOCUS = "focus"
    const val BLOCKER = "blocker"
    const val GROUPS = "groups"
    const val INSIGHTS = "insights"
    const val SCHEDULE_PLANNER = "schedule_planner"
}

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = FocusLockRoutes.FOCUS,
        labelRes = R.string.nav_focus,
        selectedIcon = Icons.Rounded.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "nav_tab_focus"
    ),
    TopLevelDestination(
        route = FocusLockRoutes.BLOCKER,
        labelRes = R.string.nav_blocker,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tab_blocker"
    ),
    TopLevelDestination(
        route = FocusLockRoutes.GROUPS,
        labelRes = R.string.nav_groups,
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_tab_groups"
    ),
    TopLevelDestination(
        route = FocusLockRoutes.INSIGHTS,
        labelRes = R.string.nav_insights,
        selectedIcon = Icons.Rounded.Insights,
        unselectedIcon = Icons.Outlined.Insights,
        testTag = "nav_tab_insights"
    )
)

@Composable
fun FocusLockApp() {
    val context = LocalContext.current
    val app = context.applicationContext as FocusLockApplication
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val focusViewModel: FocusViewModel = viewModel(
        factory = FocusViewModel.Factory(app.repository, app.groupsRepository)
    )
    val scheduleViewModel: ScheduleViewModel = viewModel(
        factory = ScheduleViewModel.Factory(app, app.repository)
    )
    val blockerViewModel: BlockerViewModel = viewModel(
        factory = BlockerViewModel.Factory(app, app.repository)
    )
    val insightsViewModel: InsightsViewModel = viewModel(
        factory = InsightsViewModel.Factory(app, app.repository)
    )

    val focusUiState by focusViewModel.uiState.collectAsStateWithLifecycle()
    val scheduleUiState by scheduleViewModel.uiState.collectAsStateWithLifecycle()
    val blockerUiState by blockerViewModel.uiState.collectAsStateWithLifecycle()
    val insightsUiState by insightsViewModel.uiState.collectAsStateWithLifecycle()
    val celebration by focusViewModel.celebration.collectAsStateWithLifecycle()

    // First launch runs the intro automatically; the Focus top bar can replay it any time
    val onboardingPrefs = remember(context) { OnboardingPreferences(context) }
    var showOnboarding by rememberSaveable { mutableStateOf(!onboardingPrefs.hasCompletedOnboarding) }
    var onboardingIsReplay by rememberSaveable { mutableStateOf(false) }

    // Silent auto-sign-in attempt on launch for returning Google accounts
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { focusViewModel.syncCurrentStateToCloud() },
            onUnauthenticated = { /* Focus tab & Schedule Planner stay fully usable locally */ },
            scope = uiScope
        )
    }

    // Whenever auth session becomes active, push verified Room stats + live timer status
    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            focusViewModel.syncCurrentStateToCloud()
        }
    }

    LaunchedEffect(focusViewModel) {
        focusViewModel.events.collect { event ->
            val message = when (event) {
                is FocusUiEvent.SessionLogged ->
                    context.getString(R.string.snackbar_session_logged, event.minutes, event.tagName)
                FocusUiEvent.SessionTooShort ->
                    context.getString(R.string.snackbar_session_too_short)
                FocusUiEvent.BreakCompleted ->
                    context.getString(R.string.snackbar_break_complete)
                is FocusUiEvent.TagCreated ->
                    "Added subject tag \"${event.name}\""
                FocusUiEvent.TagDuplicateError ->
                    "That subject tag already exists"
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: FocusLockRoutes.FOCUS
    val isTopLevelRoute = TopLevelDestinations.any { it.route == currentRoute }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isTopLevelRoute && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars,
                        modifier = Modifier.testTag("bottom_navigation_bar")
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SoftTeal,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = ElectricIndigo.copy(alpha = 0.24f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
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
                if (isTopLevelRoute && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SoftTeal,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = ElectricIndigo.copy(alpha = 0.24f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = FocusLockRoutes.FOCUS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(FocusLockRoutes.FOCUS) {
                        FocusScreen(
                            uiState = focusUiState,
                            onSelectTag = focusViewModel::selectTag,
                            onAddTag = focusViewModel::addCustomTag,
                            onSelectMode = focusViewModel::selectMode,
                            onSelectPomodoroPhase = focusViewModel::selectPomodoroPhase,
                            onUpdateCustomMinutes = focusViewModel::updateCustomCountdownMinutes,
                            onUpdatePomodoroIntervals = focusViewModel::updatePomodoroIntervals,
                            onUpdateDailyGoal = focusViewModel::updateDailyGoal,
                            onToggleStrictMode = focusViewModel::toggleStrictMode,
                            onStartOrResume = focusViewModel::startOrResumeTimer,
                            onPause = focusViewModel::pauseTimer,
                            onReset = focusViewModel::resetTimer,
                            onGiveUpOrFinish = focusViewModel::giveUpOrFinishSession,
                            onToggleRain = focusViewModel::toggleRainSound,
                            onToggleBrown = focusViewModel::toggleBrownNoise,
                            onToggleWhite = focusViewModel::toggleWhiteNoise,
                            onVolumeChange = focusViewModel::updateAmbientVolume,
                            onMuteAllSounds = focusViewModel::muteAllSounds,
                            onOpenSchedulePlanner = {
                                navController.navigate(FocusLockRoutes.SCHEDULE_PLANNER)
                            },
                            celebration = celebration,
                            onDismissCelebration = focusViewModel::dismissCelebration,
                            onReplayIntro = {
                                onboardingIsReplay = true
                                showOnboarding = true
                            }
                        )
                    }

                    composable(FocusLockRoutes.BLOCKER) {
                        BlockerScreen(
                            uiState = blockerUiState,
                            onSearchQueryChange = blockerViewModel::updateSearchQuery,
                            onSelectFilter = blockerViewModel::selectFilter,
                            onToggleBlockDuringFocus = blockerViewModel::toggleBlockDuringFocus,
                            onToggleMindfulPause = blockerViewModel::toggleMindfulPause,
                            onSetDailyLimit = blockerViewModel::setDailyLimitMinutes,
                            onToggleStrictMode = blockerViewModel::toggleStrictMode,
                            onToggleWhitelistMode = blockerViewModel::setWhitelistModeEnabled,
                            onSetWhitelistedPackages = blockerViewModel::setWhitelistedPackages,
                            onToggleWindDown = blockerViewModel::setWindDownEnabled,
                            onSetWindDownStartMinutes = blockerViewModel::setWindDownStartMinutes,
                            onSetWindDownEndMinutes = blockerViewModel::setWindDownEndMinutes,
                            onToggleBlockInstagramReels = blockerViewModel::setBlockInstagramReels,
                            onSetInstagramReelsAlwaysActive = blockerViewModel::setInstagramReelsAlwaysActive,
                            onToggleBlockYoutubeShorts = blockerViewModel::setBlockYoutubeShorts,
                            onSetYoutubeShortsAlwaysActive = blockerViewModel::setYoutubeShortsAlwaysActive,
                            onToggleYoutubeStudyMode = blockerViewModel::setYoutubeStudyMode,
                            onAddBlockedWebsite = blockerViewModel::addBlockedWebsite,
                            onSetBlockedWebsiteAlwaysActive = blockerViewModel::setBlockedWebsiteAlwaysActive,
                            onRemoveBlockedWebsite = blockerViewModel::removeBlockedWebsite,
                            onRefresh = blockerViewModel::refresh
                        )
                    }

                    composable(FocusLockRoutes.GROUPS) {
                        GroupsTabRoot(
                            currentUser = currentUser,
                            onShowSnackbar = { msg ->
                                uiScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onProfileSynced = { focusViewModel.syncCurrentStateToCloud() },
                            onBeforeSignOut = { focusViewModel.clearPresenceBeforeSignOut() }
                        )
                    }

                    composable(FocusLockRoutes.INSIGHTS) {
                        InsightsScreen(
                            uiState = insightsUiState,
                            onSelectRange = insightsViewModel::selectRange,
                            onSelectDayIndex = insightsViewModel::selectDayIndex,
                            onRefresh = insightsViewModel::refresh
                        )
                    }

                    composable(FocusLockRoutes.SCHEDULE_PLANNER) {
                        SchedulePlannerScreen(
                            uiState = scheduleUiState,
                            onBack = { navController.popBackStack() },
                            onCreateBlock = scheduleViewModel::createScheduleBlock,
                            onToggleBlock = scheduleViewModel::toggleBlockEnabled,
                            onDeleteBlock = scheduleViewModel::deleteBlock
                        )
                    }
                }
            }
        }

        // Onboarding sits above everything, navigation bar included
        AnimatedVisibility(
            visible = showOnboarding,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(300)) + slideOutVertically(tween(300)) { it / 8 },
            modifier = Modifier.fillMaxSize()
        ) {
            OnboardingScreen(
                isReplay = onboardingIsReplay,
                initialDailyGoalMinutes = focusUiState.settings.dailyGoalMinutes,
                onSaveDailyGoal = focusViewModel::updateDailyGoal,
                onFinish = {
                    onboardingPrefs.hasCompletedOnboarding = true
                    showOnboarding = false
                }
            )
        }
    }
}
