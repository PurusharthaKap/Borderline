package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.data.InstalledAppInfo
import com.example.data.UsageStatsHelper
import com.example.data.formatMinutesCompact
import com.example.ui.components.AppMonogramBadge
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.ThresholdDoorwayGlyph
import com.example.ui.components.sereneForestBackdrop
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperHoldAccent
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.HorizontalDivider
import com.example.ui.components.ThresholdDarkMonogram
import com.example.ui.components.ThresholdSplitLogo
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThresholdGold
import com.example.ui.theme.ThresholdGoldDark
import com.example.ui.theme.ThresholdGoldMuted

@Composable
fun LimitsScreen(
    preferences: GatekeeperPreferences,
    apps: List<GuardedAppEntity>,
    installedApps: List<InstalledAppInfo>,
    deviceUsageMinutes: Map<String, Int>,
    hasUsageAccess: Boolean,
    hasOverlayPermission: Boolean,
    protectionEnabled: Boolean,
    nowMs: Long,
    onToggleProtection: (Boolean) -> Unit,
    onToggleGuarded: (String, Boolean) -> Unit,
    onUpdateDailyLimit: (String, Int) -> Unit,
    onAddInstalledApp: (InstalledAppInfo) -> Unit,
    onAddCustomApp: (String, String) -> Unit,
    onRemoveApp: (String) -> Unit,
    onOpenCheckIn: (String) -> Unit,
    onRefreshInstalledApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showAddSheet by remember { mutableStateOf(false) }
    var limitTargetApp by remember { mutableStateOf<GuardedAppEntity?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {},
    )

    val permissionsReady = hasOverlayPermission && hasUsageAccess

    Box(
        modifier = modifier
            .fillMaxSize()
            .sereneForestBackdrop(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 168.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Editorial Header matching `thresholds_a4087236.jpg` with warm gold + circle button
            item {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Apps",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 36.sp,
                                    letterSpacing = (-0.6).sp,
                                ),
                                color = GatekeeperAiText,
                            )
                            Text(
                                text = if (apps.isEmpty()) {
                                    "Set a daily timer or ask Gatekeeper first."
                                } else {
                                    "${apps.count { it.isGuarded }} guarded \u00B7 daily timer or check-in"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = GatekeeperMutedText,
                            )
                        }

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRefreshInstalledApps()
                                showAddSheet = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = ThresholdGold,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_app_fab"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add app",
                                    tint = ThresholdGoldDark,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Serene Pop-up Gatekeeper Permission Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = if (protectionEnabled && permissionsReady) {
                        Color(0xFF1A281E)
                    } else {
                        GatekeeperAiBubble
                    },
                    border = BorderStroke(
                        1.dp,
                        if (protectionEnabled && permissionsReady) {
                            GatekeeperSageBubble.copy(alpha = 0.42f)
                        } else {
                            GatekeeperInputBorder
                        },
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pop-up Gatekeeper",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = GatekeeperAiText,
                                )
                                Text(
                                    text = if (protectionEnabled && permissionsReady) {
                                        "Asks for permission before guarded apps open."
                                    } else {
                                        "Opens over guarded apps to ask your reason."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GatekeeperMutedText,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = protectionEnabled && permissionsReady,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    onToggleProtection(enabled)
                                },
                                colors = calmSwitchColors(),
                                modifier = Modifier.testTag("toggle_popup_protection"),
                            )
                        }

                        PermissionRow(
                            icon = Icons.Outlined.Layers,
                            title = "Display over other apps",
                            granted = hasOverlayPermission,
                            onClick = {
                                runCatching {
                                    context.startActivity(UsageStatsHelper.createOverlaySettingsIntent(context))
                                }
                            },
                            testTag = "permission_overlay_button",
                        )
                        PermissionRow(
                            icon = Icons.Outlined.Lock,
                            title = "Usage access",
                            granted = hasUsageAccess,
                            onClick = {
                                runCatching {
                                    context.startActivity(UsageStatsHelper.createUsageAccessSettingsIntent())
                                }
                            },
                            testTag = "permission_usage_button",
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !protectionEnabled) {
                            PermissionRow(
                                icon = Icons.Outlined.Notifications,
                                title = "Allow notification",
                                granted = false,
                                isOptional = true,
                                onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                testTag = "permission_notif_button",
                            )
                        }
                    }
                }
            }

            if (apps.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = GatekeeperAiBubble,
                        border = BorderStroke(1.dp, GatekeeperInputBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 38.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ThresholdSplitLogo(
                                modifier = Modifier.size(52.dp),
                            )
                            Text(
                                text = "No apps guarded yet",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                ),
                                color = GatekeeperAiText,
                            )
                            Text(
                                text = "Add apps you want behind your Gatekeeper. Set a daily timer or always ask before opening.",
                                style = MaterialTheme.typography.bodySmall,
                                color = GatekeeperMutedText,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Button(
                                onClick = {
                                    onRefreshInstalledApps()
                                    showAddSheet = true
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GatekeeperSageBubble,
                                    contentColor = GatekeeperSageInk,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("empty_add_app_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add app",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "GUARDED APPS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.4.sp,
                                    fontSize = 11.sp,
                                ),
                                color = GatekeeperMutedText,
                            )
                            Text(
                                text = "${apps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                ),
                                color = GatekeeperMutedText,
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = GatekeeperAiBubble,
                            border = BorderStroke(1.dp, GatekeeperInputBorder),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                apps.forEachIndexed { index, app ->
                                    val passActive = preferences.isPassActiveFor(app.packageName, nowMs)
                                    val remainingPassMins = if (passActive) {
                                        (((preferences.activePassExpiresAtMs - nowMs) + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                                    } else {
                                        0
                                    }
                                    val usedToday = deviceUsageMinutes[app.packageName] ?: 0
                                    val limitMins = app.dailyLimitMinutes
                                    val isLimitReached = limitMins > 0 && usedToday >= limitMins
                                    val usageRatio = if (limitMins > 0) (usedToday.toFloat() / limitMins.toFloat()).coerceIn(0f, 1f) else 0f
                                    val limitLabel = if (limitMins > 0) formatMinutesCompact(limitMins) else "Always ask"

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenCheckIn(app.packageName)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                            .testTag("limit_app_card_${app.displayName.lowercase()}"),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ThresholdDarkMonogram(
                                                monogram = app.monogram,
                                                size = 38.dp,
                                                cornerRadius = 11.dp,
                                                borderColor = when {
                                                    passActive -> GatekeeperSageBubble.copy(alpha = 0.45f)
                                                    isLimitReached -> GatekeeperHoldAccent.copy(alpha = 0.55f)
                                                    else -> GatekeeperInputBorder
                                                },
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = app.displayName,
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = 15.5.sp,
                                                    ),
                                                    color = GatekeeperAiText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = when {
                                                        !app.isGuarded -> "Paused"
                                                        passActive -> "Pass active \u00B7 ${formatMinutesCompact(remainingPassMins)} left"
                                                        limitMins <= 0 -> "Always ask Gatekeeper"
                                                        isLimitReached -> "Limit reached \u00B7 ${formatMinutesCompact(usedToday)} / $limitLabel"
                                                        else -> "${formatMinutesCompact(usedToday)} of $limitLabel today"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = if (app.isGuarded && (isLimitReached || !passActive)) FontWeight.Medium else FontWeight.Normal,
                                                    ),
                                                    color = when {
                                                        !app.isGuarded -> GatekeeperMutedText
                                                        passActive -> GatekeeperSageBubble
                                                        isLimitReached -> GatekeeperHoldAccent
                                                        limitMins <= 0 -> ThresholdGold
                                                        else -> GatekeeperMutedText
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            IconButton(onClick = { onRemoveApp(app.packageName) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Remove ${app.displayName}",
                                                    tint = GatekeeperMutedText,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            Switch(
                                                checked = app.isGuarded,
                                                onCheckedChange = { onToggleGuarded(app.packageName, it) },
                                                colors = calmSwitchColors(),
                                            )
                                        }

                                        if (app.isGuarded && limitMins > 0) {
                                            LinearProgressIndicator(
                                                progress = { usageRatio },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                                color = when {
                                                    passActive -> GatekeeperSageBubble
                                                    isLimitReached -> GatekeeperHoldAccent
                                                    usageRatio >= 0.8f -> ThresholdGold
                                                    else -> GatekeeperSageBubble.copy(alpha = 0.85f)
                                                },
                                                trackColor = GatekeeperInputBorder,
                                                strokeCap = StrokeCap.Round,
                                            )
                                        }

                                        if (app.isGuarded) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Surface(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        limitTargetApp = app
                                                    },
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = GatekeeperInputBg,
                                                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("timer_chip_${app.displayName.lowercase()}"),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Timer,
                                                            contentDescription = "Set daily timer for ${app.displayName}",
                                                            tint = ThresholdGold,
                                                            modifier = Modifier.size(15.dp),
                                                        )
                                                        Text(
                                                            text = if (limitMins > 0) "Timer: $limitLabel" else "Always ask",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Medium,
                                                            ),
                                                            color = GatekeeperAiText,
                                                        )
                                                    }
                                                }

                                                TextButton(
                                                    onClick = { onOpenCheckIn(app.packageName) },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("ask_ai_${app.displayName.lowercase()}"),
                                                ) {
                                                    Icon(
                                                        imageVector = if (passActive) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                                        contentDescription = null,
                                                        tint = if (passActive) GatekeeperSageBubble else ThresholdGold,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (passActive) "Extend" else "Check in",
                                                        color = if (passActive) GatekeeperSageBubble else ThresholdGold,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = GatekeeperInputBorder,
                                    )
                                }

                                // Quiet gold "+ Add guarded app" row matching `thresholds_a4087236.jpg`
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onRefreshInstalledApps()
                                            showAddSheet = true
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("inline_add_app_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(ThresholdGoldMuted),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = ThresholdGold,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Text(
                                        text = "Add guarded app",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = ThresholdGold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddAppSheet(
            installedApps = installedApps,
            existingPackages = apps.map { it.packageName }.toSet(),
            onDismiss = { showAddSheet = false },
            onPickInstalled = { info ->
                onAddInstalledApp(info)
                showAddSheet = false
            },
            onAddCustom = { name, pkg ->
                onAddCustomApp(name, pkg)
                showAddSheet = false
            },
        )
    }

    limitTargetApp?.let { target ->
        DailyLimitPickerSheet(
            app = target,
            usedTodayMinutes = deviceUsageMinutes[target.packageName] ?: 0,
            onDismiss = { limitTargetApp = null },
            onSave = { newMinutes ->
                onUpdateDailyLimit(target.packageName, newMinutes)
                limitTargetApp = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DailyLimitPickerSheet(
    app: GuardedAppEntity,
    usedTodayMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val presets = remember {
        listOf(
            0 to "Always ask",
            15 to "15m",
            30 to "30m",
            45 to "45m",
            60 to "1h",
            90 to "1h 30m",
            120 to "2h",
        )
    }
    var selectedMinutes by remember(app.packageName) { mutableStateOf(app.dailyLimitMinutes) }
    var customInput by remember(app.packageName) {
        mutableStateOf(if (app.dailyLimitMinutes > 0 && presets.none { it.first == app.dailyLimitMinutes }) app.dailyLimitMinutes.toString() else "")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${app.displayName} daily timer",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                    ),
                    color = GatekeeperAiText,
                )
                Text(
                    text = if (selectedMinutes <= 0) {
                        "Gatekeeper will ask every time you open ${app.displayName}."
                    } else {
                        "Opens freely for ${formatMinutesCompact(selectedMinutes)}/day (${formatMinutesCompact(usedTodayMinutes)} used today), then Gatekeeper appears."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = GatekeeperMutedText,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (mins, label) ->
                    val isSelected = customInput.isBlank() && selectedMinutes == mins
                    Surface(
                        onClick = {
                            customInput = ""
                            selectedMinutes = mins
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) ThresholdGold else GatekeeperAiBubble,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ThresholdGold else GatekeeperInputBorder,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("limit_preset_${mins}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (isSelected) ThresholdGoldDark else GatekeeperAiText,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = customInput,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(3)
                    customInput = digits
                    digits.toIntOrNull()?.let { parsed ->
                        selectedMinutes = parsed.coerceIn(0, 360)
                    }
                },
                label = { Text("Custom minutes (1–360)", color = GatekeeperMutedText) },
                placeholder = { Text("e.g. 45", color = GatekeeperMutedText.copy(alpha = 0.6f)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GatekeeperInputBg,
                    unfocusedContainerColor = GatekeeperInputBg,
                    focusedBorderColor = ThresholdGold,
                    unfocusedBorderColor = GatekeeperInputBorder,
                    focusedTextColor = GatekeeperAiText,
                    unfocusedTextColor = GatekeeperAiText,
                    cursorColor = ThresholdGold,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_limit_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Cancel", color = GatekeeperMutedText)
                }
                Button(
                    onClick = { onSave(selectedMinutes.coerceIn(0, 360)) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                    ),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(50.dp)
                        .testTag("save_daily_limit_button"),
                ) {
                    Text(
                        text = if (selectedMinutes <= 0) "Always ask" else "Save ${formatMinutesCompact(selectedMinutes)}",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun calmSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = GatekeeperSageInk,
    checkedTrackColor = GatekeeperSageBubble,
    uncheckedThumbColor = GatekeeperMutedText,
    uncheckedTrackColor = Color(0xFF283029),
    uncheckedBorderColor = GatekeeperInputBorder,
)

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    isOptional: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (granted) Color(0xFF1F3124) else GatekeeperInputBg,
        border = BorderStroke(
            1.dp,
            if (granted) GatekeeperSageBubble.copy(alpha = 0.25f) else GatekeeperInputBorder,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) GatekeeperSageBubble else GatekeeperMutedText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isOptional) "$title (optional)" else title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = GatekeeperAiText,
                modifier = Modifier.weight(1f),
            )
            if (!granted) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open settings",
                    tint = GatekeeperSageBubble,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Text(
                    text = "Ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = GatekeeperSageBubble,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAppSheet(
    installedApps: List<InstalledAppInfo>,
    existingPackages: Set<String>,
    onDismiss: () -> Unit,
    onPickInstalled: (InstalledAppInfo) -> Unit,
    onAddCustom: (String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    var customMode by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customPkg by remember { mutableStateOf("") }

    val availableApps = remember(installedApps, existingPackages, search) {
        installedApps
            .filter { it.packageName !in existingPackages }
            .filter {
                search.isBlank() ||
                    it.displayName.contains(search, ignoreCase = true) ||
                    it.packageName.contains(search, ignoreCase = true)
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Add app",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                    )
                    Text(
                        text = "AI Gatekeeper controls access",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
                TextButton(
                    onClick = { customMode = !customMode },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(
                        text = if (customMode) "Installed apps" else "Custom",
                        color = GatekeeperSageBubble,
                    )
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = GatekeeperInputBg,
                unfocusedContainerColor = GatekeeperInputBg,
                focusedBorderColor = GatekeeperSageBubble,
                unfocusedBorderColor = GatekeeperInputBorder,
                focusedTextColor = GatekeeperAiText,
                unfocusedTextColor = GatekeeperAiText,
                cursorColor = GatekeeperSageBubble,
            )

            if (customMode) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("App name", color = GatekeeperMutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = customPkg,
                    onValueChange = { customPkg = it },
                    label = { Text("Package name (optional)", color = GatekeeperMutedText) },
                    placeholder = { Text("com.example.app", color = GatekeeperMutedText.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onAddCustom(customName, customPkg) },
                    enabled = customName.trim().isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("guard_custom_app_button"),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Guard app", fontWeight = FontWeight.SemiBold)
                }
            } else {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = GatekeeperMutedText) },
                    placeholder = { Text("Search installed apps", color = GatekeeperMutedText.copy(alpha = 0.7f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (availableApps.isEmpty()) {
                    Text(
                        text = "No matching installed apps found. Switch to Custom to add by name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(availableApps, key = { it.packageName }) { info ->
                            Surface(
                                onClick = { onPickInstalled(info) },
                                shape = RoundedCornerShape(18.dp),
                                color = GatekeeperAiBubble,
                                border = BorderStroke(1.dp, GatekeeperInputBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppMonogramBadge(monogram = info.monogram, accentHex = info.accentHex, size = 40.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(info.displayName, style = MaterialTheme.typography.titleSmall, color = GatekeeperAiText)
                                        Text(
                                            text = info.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GatekeeperMutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(Icons.Rounded.Add, contentDescription = "Guard ${info.displayName}", tint = GatekeeperSageBubble)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
