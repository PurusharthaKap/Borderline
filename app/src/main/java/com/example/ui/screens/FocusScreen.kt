package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FocusSkyMode
import com.example.data.GuardedAppEntity
import com.example.data.formatClock
import com.example.data.formatMinutesCompact
import com.example.data.formatSecondsCompact
import com.example.ui.FocusPhase
import com.example.ui.FocusUiState
import com.example.ui.components.AnimatedDayCycleLandscape
import com.example.ui.components.CircularMultiTurnDial
import com.example.ui.components.FocusLabelSheet
import com.example.ui.components.PomodoroSettingsSheet
import com.example.ui.components.SkySettingsSheet
import com.example.ui.components.TimePickerWheelSheet
import com.example.ui.components.TwoStepStopConfirmDialog
import com.example.ui.components.computeDeviceClockSkyPhase
import com.example.ui.components.skyIsDark
import com.example.ui.components.skyPhaseLabel
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.MistInkPrimary
import com.example.ui.theme.MistInkSecondary
import com.example.ui.theme.MistPillDark
import com.example.ui.theme.MistPillLight

@Composable
fun FocusScreen(
    focusState: FocusUiState,
    skyMode: FocusSkyMode,
    guardedApps: List<GuardedAppEntity>,
    protectionEnabled: Boolean,
    nowMs: Long,
    onSetDurationSeconds: (Long) -> Unit,
    onSetSkyMode: (FocusSkyMode) -> Unit,
    onTogglePomodoro: (Boolean) -> Unit,
    onStart: () -> Unit,
    onEndEarly: () -> Unit,
    onStartBreak: () -> Unit,
    onReset: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenGatekeeperSettings: () -> Unit,
    modifier: Modifier = Modifier,
    hasNotificationPermission: Boolean = true,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onSkipBreak: () -> Unit = {},
    onStartNextRound: () -> Unit = {},
    onDismissCompleted: () -> Unit = onReset,
    onUpdatePomodoroConfig: (workSeconds: Long, shortBreakSeconds: Long, longBreakSeconds: Long, roundsBeforeLongBreak: Int, autoAdvance: Boolean) -> Unit = { _, _, _, _, _ -> },
    onUpdateLabel: (String) -> Unit = {},
    onNotificationPermissionResult: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current

    val isRunning = focusState.phase == FocusPhase.RUNNING || focusState.phase == FocusPhase.BREAK_RUNNING
    val isBreakRunning = focusState.phase == FocusPhase.BREAK_RUNNING
    val isPaused = focusState.phase == FocusPhase.PAUSED
    val isActiveSession = isRunning || isPaused
    val isSetup = focusState.phase == FocusPhase.SETUP
    val isCompleted = focusState.phase == FocusPhase.COMPLETED
    val isBreakActive = isBreakRunning || (isPaused && focusState.pausedFromBreak)

    var showTimePickerSheet by rememberSaveable { mutableStateOf(false) }
    var showSkySettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showPomodoroSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showLabelSheet by rememberSaveable { mutableStateOf(false) }
    var isDialDragging by remember { mutableStateOf(false) }
    var stopConfirmStep by rememberSaveable { mutableIntStateOf(0) }
    var dismissedNotificationBanner by rememberSaveable { mutableStateOf(false) }
    var askedNotificationOnStart by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onNotificationPermissionResult()
    }

    // Pressing system back while running/paused routes through the two-step stop/skip confirmation
    BackHandler(enabled = isActiveSession) {
        stopConfirmStep = 1
    }

    val progressFraction = when {
        isSetup -> 0f
        isCompleted -> 1f
        else -> (1f - (focusState.remainingSeconds.toFloat() / focusState.totalSeconds.coerceAtLeast(1L)))
            .coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "session_progress",
    )

    val targetSkyPhase = remember(skyMode, focusState.phase, progressFraction, nowMs) {
        when (skyMode) {
            FocusSkyMode.DEVICE_CLOCK -> computeDeviceClockSkyPhase(nowMs)
            FocusSkyMode.SESSION_PROGRESS -> when {
                isSetup -> 0.06f
                isCompleted -> 0.95f
                else -> progressFraction
            }
        }
    }
    val animatedSkyPhase by animateFloatAsState(
        targetValue = targetSkyPhase,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "animated_sky_phase",
    )
    val isDarkSky = skyIsDark(animatedSkyPhase)

    val primaryInk by animateColorAsState(
        targetValue = if (isDarkSky) Color(0xFFEEF3EE) else MistInkPrimary,
        animationSpec = tween(600),
        label = "focus_primary_ink",
    )
    val secondaryInk by animateColorAsState(
        targetValue = if (isDarkSky) Color(0xFFBFCABE) else MistInkSecondary,
        animationSpec = tween(600),
        label = "focus_secondary_ink",
    )
    val headerButtonBg by animateColorAsState(
        targetValue = if (isDarkSky) Color(0x7A1B2620) else MistPillLight,
        animationSpec = tween(600),
        label = "focus_header_btn_bg",
    )
    val headerButtonBorder by animateColorAsState(
        targetValue = if (isDarkSky) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.45f),
        animationSpec = tween(600),
        label = "focus_header_btn_border",
    )
    val knobFillColor by animateColorAsState(
        targetValue = if (isDarkSky) Color(0xFF17221C) else Color(0xFFF3F6F1),
        animationSpec = tween(600),
        label = "focus_dial_knob_fill",
    )
    val actionPillBg by animateColorAsState(
        targetValue = if (isDarkSky) Color(0xBF1E2922) else MistPillDark,
        animationSpec = tween(600),
        label = "focus_action_pill_bg",
    )

    val bottomPadding by animateDpAsState(
        targetValue = if (isSetup) 104.dp else 44.dp,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "focus_bottom_padding",
    )

    val breathing = rememberInfiniteTransition(label = "sky_breathing")
    val sunPulse by breathing.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sun_pulse",
    )

    val displaySeconds = when {
        isSetup -> focusState.selectedDurationSeconds
        else -> focusState.remainingSeconds
    }
    val clockText = when {
        isCompleted && focusState.completedBreak -> formatSecondsCompact(focusState.totalSeconds)
        isCompleted -> formatMinutesCompact(focusState.completedFocusMinutes.coerceAtLeast(1))
        else -> formatClock(displaySeconds)
    }
    val clockFontSize = when {
        clockText.length >= 8 -> 44.sp
        clockText.length >= 7 -> 50.sp
        else -> 66.sp
    }

    val setupSubtitle = remember(
        focusState.isPomodoro,
        focusState.selectedDurationSeconds,
        focusState.pomodoroShortBreakSeconds,
        focusState.pomodoroLongBreakSeconds,
        focusState.pomodoroRoundsBeforeLongBreak,
    ) {
        val span = formatSecondsCompact(focusState.selectedDurationSeconds)
        if (focusState.isPomodoro) {
            val shortM = (focusState.pomodoroShortBreakSeconds / 60L).coerceAtLeast(1L)
            val longM = (focusState.pomodoroLongBreakSeconds / 60L).coerceAtLeast(1L)
            "Pomodoro \u00B7 $span \u00B7 ${shortM}m/${longM}m \u00B7 ${focusState.pomodoroRoundsBeforeLongBreak}r"
        } else {
            "Regular \u00B7 $span"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Animated living Sunrise -> Morning -> Afternoon -> Sunset -> Twilight landscape
        AnimatedDayCycleLandscape(
            skyPhase = animatedSkyPhase,
            sunPulse = if (isRunning) sunPulse else 1f,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = bottomPadding)
                .widthIn(max = 600.dp)
                .align(Alignment.Center),
        ) {
            // Top bar: smoothly fades & lifts away completely while timer is running, paused, or completed
            AnimatedVisibility(
                visible = isSetup,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { -it / 2 },
                exit = fadeOut(tween(360)) + slideOutVertically(tween(360)) { -it / 2 },
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Session",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = FrauncesFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 32.sp,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = primaryInk,
                        )
                        Text(
                            text = setupSubtitle,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Normal,
                            ),
                            color = secondaryInk,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Sky mood toggle button (Session timer vs Device clock)
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showSkySettingsSheet = true
                            },
                            modifier = Modifier.testTag("focus_sky_settings_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(headerButtonBg)
                                    .border(1.dp, headerButtonBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WbTwilight,
                                    contentDescription = "Sky mood settings",
                                    tint = primaryInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Gatekeeper settings shortcut button
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenGatekeeperSettings()
                            },
                            modifier = Modifier.testTag("focus_settings_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(headerButtonBg)
                                    .border(1.dp, headerButtonBorder, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Gatekeeper settings",
                                    tint = primaryInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Centerpiece: Multi-turn 0–24h Circular Dial wrapping tappable editorial serif digits
            CircularMultiTurnDial(
                durationSeconds = focusState.selectedDurationSeconds,
                isRunning = isActiveSession,
                isCompleted = isCompleted,
                runningProgress = animatedProgress,
                inkColor = primaryInk,
                knobColor = knobFillColor,
                onDurationChangeSeconds = onSetDurationSeconds,
                onDraggingChange = { isDialDragging = it },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Subtle, legible phase pill while running, break-running, or paused
                    AnimatedVisibility(
                        visible = isActiveSession,
                        enter = fadeIn(tween(260)),
                        exit = fadeOut(tween(200)),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkSky) Color(0x661B2620) else Color.White.copy(alpha = 0.28f),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkSky) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.42f),
                            ),
                            modifier = Modifier.testTag("focus_phase_pill"),
                        ) {
                            Text(
                                text = focusState.phaseLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = primaryInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (isSetup) {
                                    Modifier
                                        .clickable(role = Role.Button) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showTimePickerSheet = true
                                        }
                                        .semantics {
                                            contentDescription = "Tap to set exact hours, minutes, and seconds"
                                        }
                                        .testTag("focus_digits_button")
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = clockText,
                            transitionSpec = {
                                if (isDialDragging) {
                                    fadeIn(tween(60)) togetherWith fadeOut(tween(40))
                                } else {
                                    (fadeIn(tween(180)) + slideInVertically { it / 6 }) togetherWith
                                        (fadeOut(tween(130)) + slideOutVertically { -it / 6 })
                                }
                            },
                            label = "session_clock",
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = clockFontSize,
                                    lineHeight = clockFontSize * 1.06f,
                                    letterSpacing = (-1.8).sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = primaryInk,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }

                    val activeSessionLabel = focusState.label.takeIf {
                        isActiveSession && it.isNotBlank() && !it.equals(focusState.phaseLabel, ignoreCase = true)
                    }
                    AnimatedVisibility(
                        visible = isSetup || isCompleted || activeSessionLabel != null || isPaused,
                        enter = fadeIn(tween(260)),
                        exit = fadeOut(tween(260)),
                    ) {
                        Text(
                            text = when {
                                isCompleted && focusState.completedBreak -> "Break complete"
                                isCompleted -> "Session complete"
                                isPaused -> if (activeSessionLabel != null) "Paused \u00B7 $activeSessionLabel" else "Paused"
                                activeSessionLabel != null -> activeSessionLabel
                                isDialDragging -> {
                                    val hrs = focusState.selectedDurationSeconds / 3600L
                                    if (hrs > 0) "loop ${hrs.coerceAtMost(24)} of 24" else "drag ring to adjust"
                                }
                                else -> "drag ring \u00B7 tap time"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.25.sp,
                            ),
                            color = secondaryInk.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }

            // Bottom Setup Controls — fade & slide smoothly away when running starts
            AnimatedVisibility(
                visible = isSetup,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 2 },
                exit = fadeOut(tween(340)) + slideOutVertically(tween(340)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Non-blocking notification permission banner on Android 13+ when denied
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission && !dismissedNotificationBanner) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_notification_banner"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDarkSky) Color(0x991F2B23) else Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color(0xFFE8F1E7),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Enable alerts for timer completion",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF3F6F1),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        },
                                )
                                IconButton(
                                    onClick = { dismissedNotificationBanner = true },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Dismiss notification banner",
                                        tint = Color(0xFFF3F6F1).copy(alpha = 0.7f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Optional Focus label chip + Pomodoro settings chip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showLabelSheet = true
                            },
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("focus_label_chip"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkSky) Color(0x551F2B23) else Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkSky) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.30f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tag,
                                    contentDescription = null,
                                    tint = Color(0xFFF3F6F1).copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = focusState.label.ifBlank { "Add label" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF3F6F1),
                                    maxLines = 1,
                                )
                            }
                        }

                        if (focusState.isPomodoro) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showPomodoroSettingsSheet = true
                                },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("focus_pomodoro_settings_button"),
                                shape = RoundedCornerShape(999.dp),
                                color = if (isDarkSky) Color(0x551F2B23) else Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkSky) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.30f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Pomodoro settings",
                                        tint = Color(0xFFF3F6F1).copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "${focusState.pomodoroShortBreakSeconds / 60}m / ${focusState.pomodoroLongBreakSeconds / 60}m \u00B7 ${focusState.pomodoroRoundsBeforeLongBreak}r",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFF3F6F1),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        GuardedAppsPill(
                            guardedApps = guardedApps,
                            protectionEnabled = protectionEnabled,
                            pillColor = actionPillBg,
                            onClick = onOpenApps,
                        )

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePomodoro(!focusState.isPomodoro)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_mode_toggle"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkSky) Color(0x551F2B23) else Color.White.copy(alpha = 0.20f),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkSky) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.34f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (focusState.isPomodoro) Color(0xFFE8F1E7) else Color.White.copy(alpha = 0.45f),
                                        ),
                                )
                                Text(
                                    text = if (focusState.isPomodoro) "Pomodoro" else "Regular",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF3F6F1),
                                )
                            }
                        }
                    }

                    val canStart = focusState.selectedDurationSeconds > 0L
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission && !askedNotificationOnStart) {
                                askedNotificationOnStart = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onStart()
                        },
                        enabled = canStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("focus_start_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = actionPillBg.copy(alpha = 0.94f),
                            contentColor = Color(0xFFF3F6F1),
                            disabledContainerColor = actionPillBg.copy(alpha = 0.38f),
                            disabledContentColor = Color(0xFFF3F6F1).copy(alpha = 0.50f),
                        ),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = if (canStart) "Start Session" else "Set a time to start",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }

            // Running Controls: Pause + Stop (or Skip break during BREAK_RUNNING)
            AnimatedVisibility(
                visible = isRunning,
                enter = fadeIn(tween(420, delayMillis = 100)) + slideInVertically(tween(420, delayMillis = 100)) { it / 2 },
                exit = fadeOut(tween(240)) + slideOutVertically(tween(240)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPause()
                        },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("focus_pause_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (isDarkSky) Color(0x881F2B23) else Color.Black.copy(alpha = 0.36f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Pause,
                                contentDescription = null,
                                tint = Color(0xFFF3F6F1),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Pause",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = Color(0xFFF3F6F1),
                            )
                        }
                    }

                    if (isBreakRunning) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipBreak()
                            },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("focus_skip_break_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkSky) Color(0x551F2B23) else Color.Black.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Skip break",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = Color(0xFFF3F6F1),
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                stopConfirmStep = 1
                            },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("focus_stop_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (isDarkSky) Color(0x551F2B23) else Color.Black.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Stop",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.3.sp,
                                    ),
                                    color = Color(0xFFF3F6F1),
                                )
                            }
                        }
                    }
                }
            }

            // Paused Controls: Resume + Stop (or Skip break)
            AnimatedVisibility(
                visible = isPaused,
                enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 },
                exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onResume()
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("focus_resume_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = actionPillBg.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFFF3F6F1),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Resume",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = Color(0xFFF3F6F1),
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (focusState.pausedFromBreak) onSkipBreak() else stopConfirmStep = 1
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag(if (focusState.pausedFromBreak) "focus_skip_break_button" else "focus_stop_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (isDarkSky) Color(0x551F2B23) else Color.Black.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (focusState.pausedFromBreak) "Skip break" else "Stop",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = Color(0xFFF3F6F1),
                            )
                        }
                    }
                }
            }

            // Serene Completion Controls
            AnimatedVisibility(
                visible = isCompleted,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 2 },
                exit = fadeOut(tween(240)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        focusState.completedBreak -> {
                            Button(
                                onClick = onStartNextRound,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("focus_start_next_round_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = actionPillBg,
                                    contentColor = Color(0xFFF3F6F1),
                                ),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text("Start next focus")
                            }
                        }
                        focusState.isPomodoro -> {
                            val nextBreakLong = focusState.isLongBreak || focusState.pendingLongBreak ||
                                (focusState.pomodoroRound.coerceAtLeast(1) % focusState.pomodoroRoundsBeforeLongBreak.coerceAtLeast(1) == 0)
                            val breakLabel = if (nextBreakLong) "Start long break" else "Start short break"
                            Button(
                                onClick = onStartBreak,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("focus_start_break_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = actionPillBg,
                                    contentColor = Color(0xFFF3F6F1),
                                ),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(breakLabel)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onDismissCompleted,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("focus_done_button"),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFF3F6F1)),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    if (showTimePickerSheet) {
        TimePickerWheelSheet(
            initialSeconds = focusState.selectedDurationSeconds,
            onDismiss = { showTimePickerSheet = false },
            onConfirmSeconds = onSetDurationSeconds,
        )
    }

    if (showSkySettingsSheet) {
        SkySettingsSheet(
            currentMode = skyMode,
            currentPhaseLabel = skyPhaseLabel(animatedSkyPhase),
            onSelectMode = onSetSkyMode,
            onDismiss = { showSkySettingsSheet = false },
        )
    }

    if (showPomodoroSettingsSheet) {
        PomodoroSettingsSheet(
            initialWorkSeconds = focusState.pomodoroWorkSeconds,
            initialShortBreakSeconds = focusState.pomodoroShortBreakSeconds,
            initialLongBreakSeconds = focusState.pomodoroLongBreakSeconds,
            initialRoundsBeforeLongBreak = focusState.pomodoroRoundsBeforeLongBreak,
            initialAutoAdvance = focusState.autoAdvancePomodoro,
            onSave = onUpdatePomodoroConfig,
            onDismiss = { showPomodoroSettingsSheet = false },
        )
    }

    if (showLabelSheet) {
        FocusLabelSheet(
            initialLabel = focusState.label,
            onSave = onUpdateLabel,
            onDismiss = { showLabelSheet = false },
        )
    }

    if (stopConfirmStep > 0 && isActiveSession) {
        TwoStepStopConfirmDialog(
            step = stopConfirmStep,
            isBreak = isBreakActive,
            onAdvanceStep = { stopConfirmStep = 2 },
            onConfirmStop = {
                stopConfirmStep = 0
                if (isBreakActive) onSkipBreak() else onEndEarly()
            },
            onDismiss = { stopConfirmStep = 0 },
        )
    }
}

@Composable
private fun GuardedAppsPill(
    guardedApps: List<GuardedAppEntity>,
    protectionEnabled: Boolean,
    pillColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag("focus_guard_pill"),
        shape = RoundedCornerShape(999.dp),
        color = pillColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (guardedApps.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    guardedApps.take(3).forEach { app ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1A201C))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = app.monogram.take(1).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color(0xFFECEFE9),
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(0.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (protectionEnabled) Color(0xFF9CD4B4) else Color.White.copy(alpha = 0.45f)),
                )
            }

            Text(
                text = when {
                    guardedApps.isEmpty() -> "Select apps"
                    guardedApps.size == 1 -> "1 app selected"
                    else -> "${guardedApps.size} apps selected"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = Color(0xFFF3F6F1),
                maxLines = 1,
            )
        }
    }
}
