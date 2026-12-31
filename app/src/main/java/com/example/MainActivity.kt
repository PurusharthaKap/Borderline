package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.configureAppCheck
import com.example.ui.FocusPhase
import com.example.ui.ThresholdViewModel
import com.example.ui.components.EmergencyPassSheet
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.screens.CheckInScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.GatekeeperScreen
import com.example.ui.screens.LimitsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgBottom
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.ThresholdTheme
import kotlinx.coroutines.launch

private val THRESHOLD_TABS = listOf(
    FloatingNavItem("focus", "Focus", Icons.Rounded.Spa, Icons.Outlined.Spa),
    FloatingNavItem("apps", "Apps", Icons.Rounded.Shield, Icons.Outlined.Shield),
    FloatingNavItem("insights", "Insights", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    FloatingNavItem("gatekeeper", "Gatekeeper", Icons.Rounded.Tune, Icons.Outlined.Tune),
)

class MainActivity : ComponentActivity() {
    private val viewModel: ThresholdViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            ThresholdTheme {
                ThresholdApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun ThresholdApp(viewModel: ThresholdViewModel) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { THRESHOLD_TABS.size })
    val scope = rememberCoroutineScope()

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val limitGroups by viewModel.limitGroups.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val recentCheckIns by viewModel.recentCheckIns.collectAsStateWithLifecycle()
    val recentFocusSessions by viewModel.recentFocusSessions.collectAsStateWithLifecycle()
    val recentEmergencyLogs by viewModel.recentEmergencyLogs.collectAsStateWithLifecycle()
    val hasUsageAccess by viewModel.hasUsageAccess.collectAsStateWithLifecycle()
    val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
    val hasIgnoringBatteryOptimizations by viewModel.hasIgnoringBatteryOptimizations.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val deviceUsageMinutes by viewModel.deviceUsageMinutes.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val selectedCheckInPkg by viewModel.selectedCheckInAppPkg.collectAsStateWithLifecycle()
    val focusState by viewModel.focusState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var showCheckInOverlay by rememberSaveable { mutableStateOf(false) }
    var showEmergencySheet by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
                viewModel.reconcileTimerState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    // Hold on calm dark surface briefly while DataStore emits the saved first-launch flag
    if (onboardingCompleted == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GatekeeperBgBottom),
        )
        return
    }

    // Show Welcome -> Permissions flow strictly on the very first launch
    if (onboardingCompleted == false) {
        OnboardingScreen(
            hasUsageAccess = hasUsageAccess,
            hasOverlayPermission = hasOverlayPermission,
            hasIgnoringBatteryOptimizations = hasIgnoringBatteryOptimizations,
            hasNotificationPermission = hasNotificationPermission,
            onRefreshPermissions = viewModel::refreshSystemState,
            onComplete = viewModel::completeOnboarding,
        )
        return
    }

    val isFocusPage = pagerState.currentPage == 0
    val isFocusRunningFullScreen = isFocusPage && focusState.phase != FocusPhase.SETUP

    val navigateToPage: (Int) -> Unit = { index ->
        scope.launch {
            pagerState.animateScrollToPage(
                page = index,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val openCheckInFor: (String) -> Unit = { pkg ->
        viewModel.selectCheckInApp(pkg)
        showCheckInOverlay = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp
            val layoutDir = LocalLayoutDirection.current

            Scaffold(
                contentWindowInsets = WindowInsets(0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(
                            bottom = if (!useNavRail && !isFocusRunningFullScreen && !showCheckInOverlay) 88.dp else 0.dp,
                        ),
                    )
                },
                containerColor = GatekeeperBgBottom,
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = innerPadding.calculateLeftPadding(layoutDir),
                            end = innerPadding.calculateRightPadding(layoutDir),
                        ),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail && !isFocusRunningFullScreen && !showCheckInOverlay) {
                            NavigationRail(
                                containerColor = GatekeeperBgMid,
                                contentColor = GatekeeperAiText,
                            ) {
                                THRESHOLD_TABS.forEachIndexed { index, tab ->
                                    val selected = pagerState.currentPage == index
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToPage(index) },
                                        modifier = Modifier.testTag("nav_rail_${tab.route}"),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                tint = if (selected) GatekeeperSageBubble else GatekeeperMutedText,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                color = if (selected) GatekeeperSageBubble else GatekeeperMutedText,
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isFocusRunningFullScreen && !showCheckInOverlay,
                            beyondViewportPageCount = 1,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        ) { page ->
                            when (page) {
                                0 -> FocusScreen(
                                    focusState = focusState,
                                    skyMode = preferences.focusSkyMode,
                                    guardedApps = apps.filter { it.isGuarded },
                                    protectionEnabled = preferences.protectionEnabled && hasOverlayPermission && hasUsageAccess,
                                    nowMs = nowMs,
                                    hasNotificationPermission = hasNotificationPermission,
                                    onSetDurationSeconds = viewModel::setFocusDurationSeconds,
                                    onSetSkyMode = viewModel::setFocusSkyMode,
                                    onTogglePomodoro = viewModel::togglePomodoroMode,
                                    onStart = { viewModel.startFocusSession() },
                                    onPause = viewModel::pauseFocusSession,
                                    onResume = viewModel::resumeFocusSession,
                                    onEndEarly = viewModel::endFocusSessionEarly,
                                    onSkipBreak = viewModel::skipBreak,
                                    onStartBreak = viewModel::startPomodoroBreak,
                                    onStartNextRound = viewModel::startNextPomodoroRound,
                                    onDismissCompleted = viewModel::dismissCompletedFocus,
                                    onReset = viewModel::resetFocusSetup,
                                    onUpdatePomodoroConfig = viewModel::updatePomodoroConfig,
                                    onUpdateLabel = viewModel::updateFocusLabel,
                                    onNotificationPermissionResult = viewModel::refreshSystemState,
                                    onOpenApps = { navigateToPage(1) },
                                    onOpenGatekeeperSettings = { navigateToPage(3) },
                                )
                                1 -> LimitsScreen(
                                    preferences = preferences,
                                    apps = apps,
                                    limitGroups = limitGroups,
                                    schedules = schedules,
                                    installedApps = installedApps,
                                    deviceUsageMinutes = deviceUsageMinutes,
                                    nowMs = nowMs,
                                    onSaveLimitGroup = viewModel::saveLimitGroup,
                                    onDeleteLimitGroup = viewModel::deleteLimitGroup,
                                    onSaveSchedule = viewModel::saveSchedule,
                                    onToggleScheduleEnabled = viewModel::toggleScheduleEnabled,
                                    onDeleteSchedule = viewModel::deleteSchedule,
                                    onOpenCheckIn = openCheckInFor,
                                    onRefreshInstalledApps = viewModel::loadInstalledApps,
                                )
                                2 -> TodayScreen(
                                    preferences = preferences,
                                    apps = apps,
                                    deviceUsageMinutes = deviceUsageMinutes,
                                    recentCheckIns = recentCheckIns,
                                    recentFocusSessions = recentFocusSessions,
                                    nowMs = nowMs,
                                    onOpenEmergencySheet = { showEmergencySheet = true },
                                    onEndEmergencyPass = viewModel::endEmergencyPassEarly,
                                    onEndAppPass = viewModel::endActiveAppPassEarly,
                                    onNavigateApps = { navigateToPage(1) },
                                    limitGroups = limitGroups,
                                    installedApps = installedApps,
                                )
                                3 -> GatekeeperScreen(
                                    preferences = preferences,
                                    recentEmergencyLogs = recentEmergencyLogs,
                                    nowMs = nowMs,
                                    onSetName = viewModel::setGatekeeperName,
                                    onSetPersonality = viewModel::setPersonality,
                                    onSetStrictness = viewModel::setStrictness,
                                    onSetShareSingleAppLimit = viewModel::setShareSingleAppLimit,
                                    onActivateEmergencyPass = viewModel::activateEmergencyPass,
                                    onEndEmergencyPass = viewModel::endEmergencyPassEarly,
                                    onClearLocalHistory = viewModel::clearLocalHistory,
                                    hasRequiredPermissions = hasOverlayPermission && hasUsageAccess,
                                    onSetProtectionEnabled = viewModel::setProtectionEnabled,
                                )
                            }
                        }
                    }

                    // Translucent Floating Pill Navigation Bar
                    AnimatedVisibility(
                        visible = !useNavRail && !isFocusRunningFullScreen && !showCheckInOverlay,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        FloatingPillNavBar(
                            items = THRESHOLD_TABS,
                            selectedIndex = pagerState.currentPage,
                            onSelect = navigateToPage,
                            darkGlass = isFocusPage,
                        )
                    }
                }
            }
        }

        // In-App AI Gatekeeper Check-In Overlay
        AnimatedVisibility(
            visible = showCheckInOverlay,
            enter = fadeIn() + slideInVertically(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 5 },
            ),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 5 }),
        ) {
            CheckInScreen(
                preferences = preferences,
                apps = apps,
                selectedPackageName = selectedCheckInPkg,
                chatState = chatState,
                usedMinutesProvider = viewModel::usedMinutesForApp,
                onSelectApp = viewModel::selectCheckInApp,
                onSendMessage = viewModel::sendCheckInMessage,
                onRetryMessage = viewModel::retryCheckInMessage,
                onClaimPass = { app, minutes ->
                    viewModel.claimPassTicket(app, minutes)
                },
                onAcceptMindfulPassAfterWait = { app ->
                    viewModel.grantShortMindfulPassAfterWait(app)
                    showCheckInOverlay = false
                    viewModel.stopCheckInTimer()
                },
                onStartQuickFocus = { label ->
                    showCheckInOverlay = false
                    viewModel.stopCheckInTimer()
                    viewModel.startFocusSession(durationOverrideMinutes = 5, labelOverride = label)
                    navigateToPage(0)
                },
                onOpenEmergencySheet = { showEmergencySheet = true },
                onOpenWithPass = { app ->
                    showCheckInOverlay = false
                    viewModel.stopCheckInTimer()
                    runCatching {
                        val launchIntent = viewModel.getApplication<android.app.Application>()
                            .packageManager
                            .getLaunchIntentForPackage(app.packageName)
                        if (launchIntent != null) {
                            com.example.service.GatekeeperMonitorService.suppressTemporarily(app.packageName, 5_000L)
                            launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            viewModel.getApplication<android.app.Application>().startActivity(launchIntent)
                        }
                    }
                },
                onBack = {
                    showCheckInOverlay = false
                    viewModel.stopCheckInTimer()
                },
                nowMs = nowMs,
            )
        }

        if (showEmergencySheet) {
            EmergencyPassSheet(
                onDismiss = { showEmergencySheet = false },
                onSelectDuration = { duration ->
                    viewModel.activateEmergencyPass(duration)
                    if (showCheckInOverlay) {
                        showCheckInOverlay = false
                        viewModel.stopCheckInTimer()
                    }
                },
            )
        }
    }
}
