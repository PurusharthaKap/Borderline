package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UsageStatsHelper
import com.example.ui.components.ThresholdSplitLogo
import com.example.ui.components.sereneForestBackdrop
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperCloseBg
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.ThresholdGold
import com.example.ui.theme.ThresholdGoldMuted

private enum class OnboardingStep { WELCOME, PERMISSIONS }

@Composable
fun OnboardingScreen(
    hasUsageAccess: Boolean,
    hasOverlayPermission: Boolean,
    hasIgnoringBatteryOptimizations: Boolean,
    hasNotificationPermission: Boolean,
    onRefreshPermissions: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableStateOf(OnboardingStep.WELCOME) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .sereneForestBackdrop(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState == OnboardingStep.PERMISSIONS
                (fadeIn(tween(280)) + slideInHorizontally(
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetX = { if (forward) it / 4 else -it / 4 },
                )) togetherWith (fadeOut(tween(180)) + slideOutHorizontally(
                    animationSpec = tween(220),
                    targetOffsetX = { if (forward) -it / 5 else it / 5 },
                ))
            },
            label = "onboarding_step",
            modifier = Modifier.fillMaxSize(),
        ) { currentStep ->
            when (currentStep) {
                OnboardingStep.WELCOME -> WelcomeIntroStep(
                    onGetStarted = { step = OnboardingStep.PERMISSIONS },
                )
                OnboardingStep.PERMISSIONS -> PermissionsSetupStep(
                    hasUsageAccess = hasUsageAccess,
                    hasOverlayPermission = hasOverlayPermission,
                    hasIgnoringBatteryOptimizations = hasIgnoringBatteryOptimizations,
                    hasNotificationPermission = hasNotificationPermission,
                    onBack = { step = OnboardingStep.WELCOME },
                    onRefreshPermissions = onRefreshPermissions,
                    onComplete = onComplete,
                )
            }
        }
    }
}

@Composable
private fun WelcomeIntroStep(
    onGetStarted: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle ambient aura behind the brand mark
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
                .size(260.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ThresholdGold.copy(alpha = 0.08f),
                            GatekeeperSageBubble.copy(alpha = 0.05f),
                            Color.Transparent,
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1.1f))

            ThresholdSplitLogo(
                modifier = Modifier.size(72.dp),
            )

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "Borderline",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 44.sp,
                    letterSpacing = (-1.1).sp,
                ),
                color = GatekeeperAiText,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Draw the line before you scroll.",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                ),
                color = GatekeeperMutedText,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(44.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                IntroFeatureRow(
                    icon = Icons.Outlined.Timer,
                    title = "Per-app daily timers",
                    subtitle = "Use apps freely until your limit hits — or always ask.",
                )
                IntroFeatureRow(
                    icon = Icons.Outlined.Tune,
                    title = "A calm Gatekeeper",
                    subtitle = "Instant check-ins that grant passes or hold scroll traps.",
                )
                IntroFeatureRow(
                    icon = Icons.Outlined.Shield,
                    title = "Private & always ready",
                    subtitle = "Runs quietly on-device with zero accounts or cloud logs.",
                )
            }

            Spacer(modifier = Modifier.weight(1.3f))

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onGetStarted()
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GatekeeperSageBubble,
                    contentColor = GatekeeperSageInk,
                ),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("onboarding_get_started_button"),
            ) {
                Text(
                    text = "Get started",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Takes less than a minute to set up",
                style = MaterialTheme.typography.labelSmall,
                color = GatekeeperMutedText.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun IntroFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GatekeeperAiBubble),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ThresholdGold,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                ),
                color = GatekeeperAiText,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    lineHeight = 18.sp,
                ),
                color = GatekeeperMutedText,
            )
        }
    }
}

@Composable
private fun PermissionsSetupStep(
    hasUsageAccess: Boolean,
    hasOverlayPermission: Boolean,
    hasIgnoringBatteryOptimizations: Boolean,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onComplete: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onRefreshPermissions() },
    )

    val requiredReady = hasOverlayPermission && hasUsageAccess
    val grantedCount = listOf(
        hasOverlayPermission,
        hasUsageAccess,
        hasIgnoringBatteryOptimizations,
        hasNotificationPermission,
    ).count { it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            // Minimal top navigation row with back arrow and progress pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("onboarding_back_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GatekeeperCloseBg.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = GatekeeperAiText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (grantedCount == 4) Color(0xFF1F3124) else ThresholdGoldMuted,
                    border = BorderStroke(
                        1.dp,
                        if (grantedCount == 4) GatekeeperSageBubble.copy(alpha = 0.35f) else ThresholdGold.copy(alpha = 0.25f),
                    ),
                ) {
                    Text(
                        text = "$grantedCount of 4 ready",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (grantedCount == 4) GatekeeperSageBubble else ThresholdGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Allow Borderline\nto guard 24/7",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 33.sp,
                        lineHeight = 39.sp,
                        letterSpacing = (-0.6).sp,
                    ),
                    color = GatekeeperAiText,
                )

                Text(
                    text = "Grant these once so Gatekeeper can pop up every time a guarded app opens — even after locking your phone.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineHeight = 21.sp,
                    ),
                    color = GatekeeperMutedText,
                )

                Spacer(modifier = Modifier.height(6.dp))

                OnboardingPermissionRow(
                    icon = Icons.Outlined.Layers,
                    title = "Display over other apps",
                    subtitle = "Required to pop up Gatekeeper over guarded apps",
                    granted = hasOverlayPermission,
                    onClick = {
                        runCatching {
                            context.startActivity(UsageStatsHelper.createOverlaySettingsIntent(context))
                        }
                    },
                    testTag = "onboarding_permission_overlay",
                )

                OnboardingPermissionRow(
                    icon = Icons.Outlined.Lock,
                    title = "Usage access",
                    subtitle = "Detects guarded app launches & tracks daily timers",
                    granted = hasUsageAccess,
                    onClick = {
                        runCatching {
                            context.startActivity(UsageStatsHelper.createUsageAccessSettingsIntent())
                        }
                    },
                    testTag = "onboarding_permission_usage",
                )

                OnboardingPermissionRow(
                    icon = Icons.Outlined.BatteryChargingFull,
                    title = "Run in background (no battery limits)",
                    subtitle = "Keeps Borderline active 24/7 without getting killed",
                    granted = hasIgnoringBatteryOptimizations,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                UsageStatsHelper.createRequestIgnoreBatteryOptimizationsIntent(context)
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(UsageStatsHelper.createBatteryOptimizationSettingsIntent())
                            }.onFailure {
                                runCatching {
                                    context.startActivity(UsageStatsHelper.createAppDetailsSettingsIntent(context))
                                }
                            }
                        }
                    },
                    testTag = "onboarding_permission_battery",
                )

                OnboardingPermissionRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Allow notifications",
                    subtitle = "Keeps Android's 24/7 guard service prioritized",
                    granted = hasNotificationPermission,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            runCatching {
                                context.startActivity(UsageStatsHelper.createAppDetailsSettingsIntent(context))
                            }
                        }
                    },
                    testTag = "onboarding_permission_notifications",
                )

                OnboardingPermissionRow(
                    icon = Icons.Outlined.Settings,
                    title = "Optional · Autostart & background pop-up",
                    subtitle = "Recommended extra step on Xiaomi, Redmi, Oppo, Vivo & Samsung",
                    granted = false,
                    actionLabel = "Open",
                    onClick = {
                        runCatching {
                            context.startActivity(UsageStatsHelper.createOemBackgroundSettingsIntent(context))
                        }.onFailure {
                            runCatching {
                                context.startActivity(UsageStatsHelper.createAppDetailsSettingsIntent(context))
                            }
                        }
                    },
                    testTag = "onboarding_permission_autostart",
                )
            }

            // Bottom pinned CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onComplete()
                    },
                    enabled = requiredReady,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                        disabledContainerColor = GatekeeperAiBubble,
                        disabledContentColor = GatekeeperMutedText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("onboarding_continue_button"),
                ) {
                    Text(
                        text = if (requiredReady) "Continue to Borderline" else "Grant required permissions",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp,
                        ),
                    )
                }

                if (!requiredReady) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onComplete()
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = "Skip for now",
                            style = MaterialTheme.typography.labelLarge,
                            color = GatekeeperMutedText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = if (granted) Color(0xFF1F3124) else GatekeeperAiBubble,
        border = BorderStroke(
            1.dp,
            if (granted) GatekeeperSageBubble.copy(alpha = 0.35f) else GatekeeperInputBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (granted) GatekeeperSageBubble.copy(alpha = 0.14f) else GatekeeperInputBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (granted) GatekeeperSageBubble else ThresholdGold,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.5.sp,
                    ),
                    color = GatekeeperAiText,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                    ),
                    color = GatekeeperMutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            when {
                granted -> {
                    Text(
                        text = "Ready",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = GatekeeperSageBubble,
                    )
                }
                actionLabel != null -> {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ThresholdGold,
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open settings",
                        tint = GatekeeperSageBubble,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
