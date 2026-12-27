package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLimitGroupEntity
import com.example.data.DaysMask
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.data.InstalledAppInfo
import com.example.data.ScheduleEntity
import com.example.data.buildMonogram
import com.example.data.formatMinutesCompact
import com.example.data.formatTimeRange
import com.example.data.isScheduleActiveNow
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.ThresholdDarkMonogram
import com.example.ui.components.sereneForestBackdrop
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThresholdGold
import com.example.ui.theme.ThresholdGoldDark
import com.example.ui.theme.ThresholdGoldMuted

@Composable
fun LimitsScreen(
    preferences: GatekeeperPreferences,
    apps: List<GuardedAppEntity>,
    limitGroups: List<AppLimitGroupEntity>,
    schedules: List<ScheduleEntity>,
    installedApps: List<InstalledAppInfo>,
    deviceUsageMinutes: Map<String, Int>,
    nowMs: Long,
    onSaveLimitGroup: (
        id: Long,
        label: String,
        selectedApps: List<InstalledAppInfo>,
        limitMinutes: Int,
        isShared: Boolean,
        daysMask: Int,
        isEnabled: Boolean,
    ) -> Unit,
    onDeleteLimitGroup: (Long) -> Unit,
    onSaveSchedule: (
        id: Long,
        name: String,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
        selectedApps: List<InstalledAppInfo>,
        isEnabled: Boolean,
        templateKey: String,
    ) -> Unit,
    onToggleScheduleEnabled: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onOpenCheckIn: (String) -> Unit,
    onRefreshInstalledApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var showLimitSheet by remember { mutableStateOf(false) }
    var editingLimit by remember { mutableStateOf<AppLimitGroupEntity?>(null) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    val appLookup = remember(apps, installedApps) {
        buildMap<String, InstalledAppInfo> {
            installedApps.forEach { put(it.packageName, it) }
            apps.forEach {
                put(
                    it.packageName,
                    InstalledAppInfo(it.packageName, it.displayName, it.monogram, it.accentHex),
                )
            }
        }
    }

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 168.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Editorial Header with warm gold + circle button
            item {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                                text = "Limits for apps or groups, and schedules that matter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = GatekeeperMutedText,
                            )
                        }

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRefreshInstalledApps()
                                editingLimit = null
                                showLimitSheet = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = ThresholdGold,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("add_limit_fab"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New limit",
                                    tint = ThresholdGoldDark,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            // LIMITS Section matching reference screenshot
            item {
                StaggeredEntrance(index = 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(title = "LIMITS", count = limitGroups.size)

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = GatekeeperAiBubble,
                            border = BorderStroke(1.dp, GatekeeperInputBorder),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (limitGroups.isEmpty()) {
                                    Text(
                                        text = "Give an app a daily limit, or group apps that pull hardest into a shared pool.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GatekeeperMutedText,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = GatekeeperInputBorder,
                                    )
                                } else {
                                    limitGroups.forEachIndexed { index, group ->
                                        LimitGroupRow(
                                            group = group,
                                            appLookup = appLookup,
                                            deviceUsageMinutes = deviceUsageMinutes,
                                            preferences = preferences,
                                            nowMs = nowMs,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRefreshInstalledApps()
                                                editingLimit = group
                                                showLimitSheet = true
                                            },
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = GatekeeperInputBorder,
                                        )
                                    }
                                }

                                // Gold "+ New limit" row
                                GoldActionRow(
                                    label = "New limit",
                                    testTag = "inline_new_limit_row",
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRefreshInstalledApps()
                                        editingLimit = null
                                        showLimitSheet = true
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // SCHEDULES Section matching reference screenshot
            item {
                StaggeredEntrance(index = 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(title = "SCHEDULES", count = schedules.size)

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = GatekeeperAiBubble,
                            border = BorderStroke(1.dp, GatekeeperInputBorder),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (schedules.isEmpty()) {
                                    Text(
                                        text = "Keep schedules for mornings, work, or winding down.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GatekeeperMutedText,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = GatekeeperInputBorder,
                                    )
                                } else {
                                    schedules.forEachIndexed { _, schedule ->
                                        ScheduleRow(
                                            schedule = schedule,
                                            appLookup = appLookup,
                                            nowMs = nowMs,
                                            onToggle = { enabled ->
                                                onToggleScheduleEnabled(schedule.id, enabled)
                                            },
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRefreshInstalledApps()
                                                editingSchedule = schedule
                                                showScheduleSheet = true
                                            },
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = GatekeeperInputBorder,
                                        )
                                    }
                                }

                                // Gold "+ New schedule" row
                                GoldActionRow(
                                    label = "New schedule",
                                    testTag = "inline_new_schedule_row",
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRefreshInstalledApps()
                                        editingSchedule = null
                                        showScheduleSheet = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLimitSheet) {
        LimitEditorSheet(
            existing = editingLimit,
            guardedApps = apps,
            installedApps = installedApps,
            onDismiss = {
                showLimitSheet = false
                editingLimit = null
            },
            onSave = { id, label, selected, mins, isShared, daysMask, isEnabled ->
                onSaveLimitGroup(id, label, selected, mins, isShared, daysMask, isEnabled)
                showLimitSheet = false
                editingLimit = null
            },
            onDelete = { id ->
                onDeleteLimitGroup(id)
                showLimitSheet = false
                editingLimit = null
            },
            onOpenCheckIn = onOpenCheckIn,
        )
    }

    if (showScheduleSheet) {
        ScheduleEditorSheet(
            existing = editingSchedule,
            guardedApps = apps,
            installedApps = installedApps,
            onDismiss = {
                showScheduleSheet = false
                editingSchedule = null
            },
            onSave = { id, name, startMins, endMins, daysMask, selected, isEnabled, templateKey ->
                onSaveSchedule(id, name, startMins, endMins, daysMask, selected, isEnabled, templateKey)
                showScheduleSheet = false
                editingSchedule = null
            },
            onDelete = { id ->
                onDeleteSchedule(id)
                showScheduleSheet = false
                editingSchedule = null
            },
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp,
                fontSize = 11.5.sp,
            ),
            color = GatekeeperMutedText,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
            ),
            color = GatekeeperMutedText,
        )
    }
}

@Composable
private fun LimitGroupRow(
    group: AppLimitGroupEntity,
    appLookup: Map<String, InstalledAppInfo>,
    deviceUsageMinutes: Map<String, Int>,
    preferences: GatekeeperPreferences,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val pkgs = group.packages()
    val resolvedApps = remember(pkgs, appLookup) {
        pkgs.map { pkg ->
            appLookup[pkg] ?: InstalledAppInfo(
                packageName = pkg,
                displayName = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                monogram = buildMonogram(pkg.substringAfterLast('.')),
                accentHex = 0xFF1A544E,
            )
        }
    }

    val isMulti = resolvedApps.size > 1
    val isSharedEffective = isMulti && group.isShared
    val limitMins = group.limitMinutes
    val anyPassActive = pkgs.any { preferences.isPassActiveFor(it, nowMs) }

    val totalGroupUsed = pkgs.sumOf { deviceUsageMinutes[it] ?: 0 }
    val reachedCount = if (limitMins > 0) {
        pkgs.count { (deviceUsageMinutes[it] ?: 0) >= limitMins }
    } else {
        pkgs.size
    }
    val sharedReached = limitMins > 0 && totalGroupUsed >= limitMins
    val singleRemaining = (limitMins - (pkgs.firstOrNull()?.let { deviceUsageMinutes[it] ?: 0 } ?: 0)).coerceAtLeast(0)
    val sharedRemaining = (limitMins - totalGroupUsed).coerceAtLeast(0)

    val durationText = if (limitMins <= 0) "Always" else formatMinutesCompact(limitMins)
    val modeAndDays = buildString {
        append(if (isSharedEffective) "shared" else "per app")
        append(" \u00B7 ")
        append(DaysMask.formatSummary(group.daysMask))
    }

    val statusText: String
    val statusColor: Color
    when {
        !group.isEnabled -> {
            statusText = "Paused"
            statusColor = GatekeeperMutedText
        }
        anyPassActive -> {
            statusText = "Pass active"
            statusColor = GatekeeperSageBubble
        }
        limitMins <= 0 -> {
            statusText = "Always ask"
            statusColor = ThresholdGold
        }
        isSharedEffective && sharedReached -> {
            statusText = "Limit reached"
            statusColor = ThresholdGold
        }
        isSharedEffective -> {
            statusText = "${formatMinutesCompact(sharedRemaining)} left"
            statusColor = GatekeeperMutedText
        }
        isMulti && reachedCount > 0 -> {
            statusText = "$reachedCount of ${resolvedApps.size} reached"
            statusColor = ThresholdGold
        }
        !isMulti && reachedCount >= 1 -> {
            statusText = "Limit reached"
            statusColor = ThresholdGold
        }
        !isMulti -> {
            statusText = "${formatMinutesCompact(singleRemaining)} left"
            statusColor = GatekeeperMutedText
        }
        else -> {
            statusText = "Within limit"
            statusColor = GatekeeperMutedText
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .alpha(if (group.isEnabled) 1f else 0.58f)
            .padding(start = 16.dp, end = 10.dp, top = 16.dp, bottom = 16.dp)
            .testTag("limit_group_row_${group.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: stacked dark rounded-square badges + app names (up to 3, then "+N more")
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            resolvedApps.take(3).forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThresholdDarkMonogram(
                        monogram = app.monogram,
                        size = 32.dp,
                        cornerRadius = 9.dp,
                        backgroundColor = Color(0xFF282D28),
                    )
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
                }
            }
            if (resolvedApps.size > 3) {
                Text(
                    text = "+${resolvedApps.size - 3} more",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = GatekeeperMutedText,
                    modifier = Modifier.padding(start = 44.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right: serif duration, mode · days, status line + subtle chevron
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = durationText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 23.sp,
                    lineHeight = 26.sp,
                ),
                color = GatekeeperAiText,
                textAlign = TextAlign.End,
            )
            Text(
                text = modeAndDays,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = GatekeeperMutedText,
                textAlign = TextAlign.End,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = if (statusColor == ThresholdGold) FontWeight.Medium else FontWeight.Normal,
                ),
                color = statusColor,
                textAlign = TextAlign.End,
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Edit limit",
            tint = GatekeeperMutedText.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ScheduleRow(
    schedule: ScheduleEntity,
    appLookup: Map<String, InstalledAppInfo>,
    nowMs: Long,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val activeNow = isScheduleActiveNow(
        enabled = schedule.isEnabled,
        startMinutes = schedule.startMinutes,
        endMinutes = schedule.endMinutes,
        daysMask = schedule.daysMask,
        nowMs = nowMs,
    )
    val pkgs = schedule.packages()
    val appSummary = if (pkgs.isEmpty()) {
        "All guarded apps"
    } else {
        val names = pkgs.map { appLookup[it]?.displayName ?: it.substringAfterLast('.') }
        if (names.size <= 2) names.joinToString(", ") else "${names.take(2).joinToString(", ")} +${names.size - 2} more"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .alpha(if (schedule.isEnabled) 1f else 0.58f)
            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            .testTag("schedule_row_${schedule.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (activeNow) ThresholdGoldMuted else Color(0xFF282D28)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = scheduleIconFor(schedule.templateKey),
                contentDescription = null,
                tint = if (activeNow) ThresholdGold else GatekeeperMutedText,
                modifier = Modifier.size(19.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = schedule.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.5.sp,
                    ),
                    color = GatekeeperAiText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (activeNow) {
                    Text(
                        text = "Active now",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = ThresholdGold,
                    )
                }
            }
            Text(
                text = "${formatTimeRange(schedule.startMinutes, schedule.endMinutes)} \u00B7 ${DaysMask.formatSummary(schedule.daysMask)}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = GatekeeperMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = appSummary,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = GatekeeperMutedText.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Switch(
            checked = schedule.isEnabled,
            onCheckedChange = onToggle,
            colors = borderlineSwitchColors(),
        )

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Edit schedule",
            tint = GatekeeperMutedText.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun GoldActionRow(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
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
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
            ),
            color = ThresholdGold,
        )
    }
}
