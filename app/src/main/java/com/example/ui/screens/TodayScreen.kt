package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLimitGroupEntity
import com.example.data.CheckInRecordEntity
import com.example.data.DaysMask
import com.example.data.FocusSessionEntity
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.data.formatClock
import com.example.data.todayDateKey
import com.example.ui.components.DecisionPill
import com.example.ui.components.InsightsOverviewSection
import com.example.ui.components.InsightsRange
import com.example.ui.components.SectionHeader
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.ThresholdHeroMeter
import com.example.ui.components.sereneForestBackdrop
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.GatekeeperTicketCream
import com.example.ui.theme.GatekeeperTicketInk
import com.example.ui.theme.GatekeeperTicketMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThresholdGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(
    preferences: GatekeeperPreferences,
    apps: List<GuardedAppEntity>,
    deviceUsageMinutes: Map<String, Int>,
    recentCheckIns: List<CheckInRecordEntity>,
    recentFocusSessions: List<FocusSessionEntity>,
    nowMs: Long,
    onOpenEmergencySheet: () -> Unit,
    onEndEmergencyPass: () -> Unit,
    onEndAppPass: () -> Unit,
    onNavigateApps: () -> Unit,
    modifier: Modifier = Modifier,
    limitGroups: List<AppLimitGroupEntity> = emptyList(),
) {
    val todayKey = remember(nowMs) { todayDateKey(nowMs) }
    val todayLabel = remember(todayKey) {
        SimpleDateFormat("EEEE, MMMM d", Locale.US).format(Date(nowMs))
    }

    var selectedRange by rememberSaveable { mutableStateOf(InsightsRange.WEEK) }
    var periodOffset by rememberSaveable { mutableIntStateOf(0) }

    val guardedApps = remember(apps) { apps.filter { it.isGuarded } }
    val guardedUsageToday = remember(guardedApps, deviceUsageMinutes) {
        guardedApps.sumOf { deviceUsageMinutes[it.packageName] ?: 0 }
    }
    val totalDailyLimit = remember(guardedApps, limitGroups, todayKey) {
        val groupedPackages = limitGroups.flatMap { it.packages() }.toSet()
        val activeGroupLimit = limitGroups
            .filter { it.isEnabled && it.limitMinutes > 0 && DaysMask.includesToday(it.daysMask, nowMs) }
            .sumOf { group ->
                if (group.isShared) {
                    group.limitMinutes
                } else {
                    group.limitMinutes * group.packages().size
                }
            }
        val standaloneLimit = guardedApps
            .filter { it.packageName !in groupedPackages && it.dailyLimitMinutes > 0 }
            .sumOf { it.dailyLimitMinutes }
        activeGroupLimit + standaloneLimit
    }
    val focusMinutesToday = remember(recentFocusSessions, todayKey) {
        recentFocusSessions.filter { it.dateKey == todayKey }.sumOf { it.completedMinutes }
    }
    val useLimitMode = totalDailyLimit > 0
    val heroTotalMinutes = if (useLimitMode || guardedUsageToday > 0) guardedUsageToday else focusMinutesToday
    val heroGoalMinutes = if (useLimitMode) totalDailyLimit else 60
    val isOverLimit = useLimitMode && guardedUsageToday >= totalDailyLimit
    val heroSubtitle = when {
        useLimitMode && isOverLimit -> "limit reached"
        useLimitMode -> "of ${com.example.data.formatMinutesCompact(totalDailyLimit)} limit"
        guardedUsageToday > 0 -> "guarded time"
        focusMinutesToday > 0 -> "focused today"
        guardedApps.isEmpty() -> "add apps to track"
        else -> "quiet day"
    }

    val emergencyActive = preferences.isEmergencyActive(nowMs)
    val passActive = preferences.isPassActive(nowMs)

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
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                StaggeredEntrance(index = 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Insights",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 36.sp,
                                    letterSpacing = (-0.6).sp,
                                ),
                                color = GatekeeperAiText,
                            )
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GatekeeperMutedText,
                            )
                        }
                        Surface(
                            onClick = onOpenEmergencySheet,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("today_emergency_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (emergencyActive) Color(0xFF332B1D) else GatekeeperAiBubble,
                            border = BorderStroke(
                                1.dp,
                                if (emergencyActive) ThresholdGold.copy(alpha = 0.55f) else GatekeeperInputBorder,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ThresholdGold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "SOS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GatekeeperAiText,
                                )
                            }
                        }
                    }
                }
            }

            if (emergencyActive) {
                item {
                    val remainingSecs = ((preferences.emergencyExpiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                    AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFF332B1D),
                            border = BorderStroke(1.dp, ThresholdGold.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ThresholdGold)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Emergency pass", style = MaterialTheme.typography.titleSmall, color = GatekeeperAiText)
                                    Text(
                                        text = formatClock(remainingSecs),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = FrauncesFontFamily,
                                            fontWeight = FontWeight.Normal,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = ThresholdGold,
                                    )
                                }
                                TextButton(
                                    onClick = onEndEmergencyPass,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("End", color = GatekeeperAiText)
                                }
                            }
                        }
                    }
                }
            }

            if (passActive) {
                item {
                    val remainingSecs = ((preferences.activePassExpiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = GatekeeperTicketCream,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "ACTIVE PASS \u00B7 ${preferences.activePassAppName.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.2.sp,
                                        fontSize = 10.sp,
                                    ),
                                    color = GatekeeperTicketMuted,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatClock(remainingSecs),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = FrauncesFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = GatekeeperTicketInk,
                                )
                            }
                            TextButton(
                                onClick = onEndAppPass,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(
                                    text = "End",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = GatekeeperTicketInk,
                                )
                            }
                        }
                    }
                }
            }

            // Clean minimal circular daily meter
            item {
                StaggeredEntrance(index = 1) {
                    ThresholdHeroMeter(
                        totalMinutes = heroTotalMinutes,
                        subtitle = heroSubtitle,
                        referenceGoalMinutes = heroGoalMinutes,
                        isOverLimit = isOverLimit,
                    )
                }
            }

            // Full Week / Month / Year / All Insights chart, 4-tile summary & streak card
            item {
                InsightsOverviewSection(
                    range = selectedRange,
                    periodOffset = periodOffset,
                    recentCheckIns = recentCheckIns,
                    recentFocusSessions = recentFocusSessions,
                    onChangeRange = {
                        selectedRange = it
                        periodOffset = 0
                    },
                    onStepPeriod = { delta ->
                        periodOffset = (periodOffset + delta).coerceAtMost(0)
                    },
                    nowMs = nowMs,
                )
            }

            item {
                SectionHeader(title = "Focus History")
            }

            if (recentFocusSessions.isEmpty()) {
                item {
                    EmptyCard("No focus sessions yet.")
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = GatekeeperAiBubble,
                        border = BorderStroke(1.dp, GatekeeperInputBorder),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val shown = recentFocusSessions.take(6)
                            shown.forEachIndexed { index, session ->
                                val timeText = remember(session.timestampMs) {
                                    SimpleDateFormat("MMM d \u00B7 h:mm a", Locale.US).format(Date(session.timestampMs))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (session.completed) GatekeeperSageBubble else ThresholdGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = GatekeeperAiText,
                                        )
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GatekeeperMutedText,
                                        )
                                    }
                                    Text(
                                        text = "${session.completedMinutes}m",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                        color = GatekeeperSageBubble,
                                    )
                                }
                                if (index < shown.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = GatekeeperInputBorder,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Check-In Log",
                    actionLabel = if (guardedApps.isEmpty()) "Add apps" else null,
                    onActionClick = if (guardedApps.isEmpty()) onNavigateApps else null,
                )
            }

            if (recentCheckIns.isEmpty()) {
                item {
                    EmptyCard("No check-ins recorded yet.")
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = GatekeeperAiBubble,
                        border = BorderStroke(1.dp, GatekeeperInputBorder),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val shown = recentCheckIns.take(8)
                            shown.forEachIndexed { index, record ->
                                CheckInHistoryRow(record = record)
                                if (index < shown.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = GatekeeperInputBorder,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = GatekeeperMutedText,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = GatekeeperMutedText,
            )
        }
    }
}

@Composable
private fun CheckInHistoryRow(record: CheckInRecordEntity) {
    val decision = GatekeeperDecision.fromName(record.decision)
    val timeLabel = remember(record.timestampMs) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(record.timestampMs))
    }
    val pillLabel = when (decision) {
        GatekeeperDecision.PASS -> if (record.passMinutes > 0) "${record.passMinutes}m pass" else decision.label
        GatekeeperDecision.WAIT -> if (record.waitSeconds > 0) "${record.waitSeconds}s wait" else decision.label
        GatekeeperDecision.HOLD -> "Hold"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = record.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = GatekeeperAiText,
                )
                Text(
                    text = "\u00B7 $timeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = GatekeeperMutedText,
                )
            }
            DecisionPill(decision = decision, customLabel = pillLabel)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = record.aiMessage,
            style = MaterialTheme.typography.bodySmall,
            color = GatekeeperMutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
