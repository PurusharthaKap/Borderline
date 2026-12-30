package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CheckInRecordEntity
import com.example.data.FocusSessionEntity
import com.example.data.GatekeeperDecision
import com.example.data.todayDateKey
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.ThresholdGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class InsightsRange(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All"),
}

data class InsightsBarBucket(
    val key: String,
    val axisLabel: String,
    val fullLabel: String,
    val focusMinutes: Int,
    val passMinutes: Int,
    val checkIns: Int,
    val passes: Int,
    val holds: Int,
    val sessions: Int,
    val isCurrent: Boolean,
) {
    val minutes: Int get() = focusMinutes
}

private fun formatHoursMinutes(totalMinutes: Int): String = when {
    totalMinutes <= 0 -> "0m"
    totalMinutes < 60 -> "${totalMinutes}m"
    totalMinutes % 60 == 0 -> "${totalMinutes / 60}h"
    else -> "${totalMinutes / 60}h ${totalMinutes % 60}m"
}

@Composable
fun InsightsRangeSwitcher(
    selectedRange: InsightsRange,
    onSelectRange: (InsightsRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("insights_range_switcher"),
        shape = RoundedCornerShape(999.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            InsightsRange.entries.forEach { range ->
                val selected = range == selectedRange
                val bg by animateColorAsState(
                    targetValue = if (selected) Color(0xFF141915) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "range_bg",
                )
                val border by animateColorAsState(
                    targetValue = if (selected) GatekeeperInputBorder else Color.Transparent,
                    animationSpec = tween(220),
                    label = "range_border",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) GatekeeperAiText else GatekeeperMutedText,
                    animationSpec = tween(220),
                    label = "range_text",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(999.dp))
                        .clickable { onSelectRange(range) }
                        .testTag("insights_range_${range.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = range.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 13.5.sp,
                        ),
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun InsightsOverviewSection(
    range: InsightsRange,
    periodOffset: Int,
    recentCheckIns: List<CheckInRecordEntity>,
    recentFocusSessions: List<FocusSessionEntity>,
    onChangeRange: (InsightsRange) -> Unit,
    onStepPeriod: (Int) -> Unit,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis(),
) {
    val haptic = LocalHapticFeedback.current
    val todayKey = remember(nowMs) { todayDateKey(nowMs) }

    val (buckets, rangeLabel, comparisonText, comparisonIsHigher) = remember(
        range,
        periodOffset,
        recentCheckIns,
        recentFocusSessions,
        todayKey,
    ) {
        buildInsightsData(range, periodOffset, recentCheckIns, recentFocusSessions, nowMs, todayKey)
    }

    var selectedBarIdx by rememberSaveable(range, periodOffset) {
        val currentIdx = buckets.indexOfLast { it.isCurrent }.takeIf { it >= 0 } ?: buckets.lastIndex
        mutableIntStateOf(currentIdx.coerceAtLeast(0))
    }

    val safeSelectedIdx = selectedBarIdx.coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
    val selectedBucket = buckets.getOrNull(safeSelectedIdx)
    val totalFocusMinutes = buckets.sumOf { it.focusMinutes }
    val totalPassMinutes = buckets.sumOf { it.passMinutes }
    val totalCheckIns = buckets.sumOf { it.checkIns }
    val totalPasses = buckets.sumOf { it.passes }
    val totalHolds = buckets.sumOf { it.holds }
    val totalSessions = buckets.sumOf { it.sessions }
    val maxBarMinutes = (buckets.maxOfOrNull { it.focusMinutes } ?: 0).coerceAtLeast(30)

    val (streakCount, activeWeekDays) = remember(recentCheckIns, recentFocusSessions, todayKey) {
        computeStreak(recentCheckIns, recentFocusSessions, nowMs)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        InsightsRangeSwitcher(
            selectedRange = range,
            onSelectRange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChangeRange(it)
            },
        )

        // Hero total + prev/next navigation + date label
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AnimatedContent(
                    targetState = formatHoursMinutes(totalFocusMinutes),
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "insights_total",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 38.sp,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = GatekeeperAiText,
                    )
                }

                if (range != InsightsRange.ALL) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStepPeriod(-1)
                            },
                            modifier = Modifier.testTag("insights_prev_period"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous period",
                                tint = GatekeeperMutedText,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStepPeriod(1)
                            },
                            enabled = periodOffset < 0,
                            modifier = Modifier.testTag("insights_next_period"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next period",
                                tint = if (periodOffset < 0) GatekeeperMutedText else GatekeeperMutedText.copy(alpha = 0.28f),
                            )
                        }
                    }
                }
            }

            if (totalPassMinutes > 0) {
                Text(
                    text = "Focus time \u00B7 ${formatHoursMinutes(totalPassMinutes)} in claimed passes",
                    style = MaterialTheme.typography.labelSmall,
                    color = ThresholdGold,
                )
            }

            Text(
                text = comparisonText,
                style = MaterialTheme.typography.bodySmall,
                color = if (comparisonIsHigher) GatekeeperSageBubble else GatekeeperMutedText,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = rangeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = GatekeeperMutedText,
            )
        }

        // Interactive rounded bar chart card matching insights screenshot
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = GatekeeperAiBubble,
            border = BorderStroke(1.dp, GatekeeperInputBorder),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (selectedBucket != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val hasData = selectedBucket.focusMinutes > 0 || selectedBucket.passMinutes > 0 || selectedBucket.checkIns > 0
                        val headerText = if (hasData) {
                            buildString {
                                append(selectedBucket.fullLabel)
                                append(" \u00B7 ")
                                append(formatHoursMinutes(selectedBucket.focusMinutes))
                                append(" focus")
                                if (selectedBucket.passMinutes > 0) {
                                    append(" \u00B7 ")
                                    append(formatHoursMinutes(selectedBucket.passMinutes))
                                    append(" pass")
                                }
                            }
                        } else {
                            "Touch a bar to see the day"
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasData) {
                                GatekeeperAiText
                            } else {
                                GatekeeperMutedText
                            },
                        )
                        Text(
                            text = "focus mins",
                            style = MaterialTheme.typography.labelSmall,
                            color = GatekeeperMutedText.copy(alpha = 0.72f),
                        )
                    }
                }

                // Chart bars + faint horizontal gridlines
                val needsScroll = buckets.size > 12
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.05f)),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .then(if (needsScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                        horizontalArrangement = if (needsScroll) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        buckets.forEachIndexed { index, bucket ->
                            val isSelected = index == safeSelectedIdx
                            val targetRatio = if (bucket.focusMinutes <= 0) {
                                0.04f
                            } else {
                                (bucket.focusMinutes.toFloat() / maxBarMinutes.toFloat()).coerceIn(0.10f, 1f)
                            }
                            val animatedRatio by animateFloatAsState(
                                targetValue = targetRatio,
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessLow),
                                label = "insights_bar_$index",
                            )
                            val barColor by animateColorAsState(
                                targetValue = when {
                                    isSelected && (bucket.isCurrent || bucket.focusMinutes > 0) -> ThresholdGold
                                    isSelected -> ThresholdGold.copy(alpha = 0.65f)
                                    bucket.focusMinutes > 0 -> GatekeeperSageBubble.copy(alpha = 0.90f)
                                    else -> GatekeeperSageBubble.copy(alpha = 0.16f)
                                },
                                animationSpec = tween(220),
                                label = "insights_bar_color_$index",
                            )

                            Column(
                                modifier = Modifier
                                    .then(if (needsScroll) Modifier.width(42.dp) else Modifier.weight(1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedBarIdx = index
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (buckets.size <= 7) 26.dp else 14.dp)
                                        .height((118f * animatedRatio).dp)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(barColor),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = bucket.axisLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (isSelected) GatekeeperAiText else GatekeeperMutedText,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4-column stat strip matching `insights_1b415548.jpg`
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactStatTile(
                value = totalCheckIns,
                label = "Check Ins",
                dotColor = null,
                modifier = Modifier.weight(1f),
            )
            CompactStatTile(
                value = totalPasses,
                label = "Passes",
                dotColor = GatekeeperSageBubble,
                modifier = Modifier.weight(1f),
            )
            CompactStatTile(
                value = totalHolds,
                label = "Holds",
                dotColor = ThresholdGold,
                modifier = Modifier.weight(1f),
            )
            CompactStatTile(
                value = totalSessions,
                label = "Sessions",
                dotColor = null,
                modifier = Modifier.weight(1f),
            )
        }

        // Calm streak card with 7 day pill indicators
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = GatekeeperAiBubble,
            border = BorderStroke(1.dp, GatekeeperInputBorder),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = ThresholdGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (streakCount > 0) "$streakCount-day streak" else "Start your streak",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 24.sp,
                        ),
                        color = GatekeeperAiText,
                    )
                }

                val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dayLetters.forEachIndexed { idx, letter ->
                        val active = activeWeekDays.getOrElse(idx) { false }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .then(
                                        if (active) {
                                            Modifier.background(GatekeeperSageBubble)
                                        } else {
                                            Modifier.border(1.dp, GatekeeperMutedText.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                        },
                                    ),
                            )
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (active) GatekeeperAiText else GatekeeperMutedText,
                            )
                        }
                    }
                }

                if (streakCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = ThresholdGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Mindful rhythm: $streakCount active day${if (streakCount == 1) "" else "s"} in a row.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ThresholdGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStatTile(
    value: Int,
    label: String,
    dotColor: Color?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 26.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = GatekeeperAiText,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = GatekeeperMutedText,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class InsightsBundle(
    val buckets: List<InsightsBarBucket>,
    val rangeLabel: String,
    val comparisonText: String,
    val comparisonIsHigher: Boolean,
)

private fun buildInsightsData(
    range: InsightsRange,
    offset: Int,
    checkIns: List<CheckInRecordEntity>,
    sessions: List<FocusSessionEntity>,
    nowMs: Long,
    todayKey: String,
): InsightsBundle {
    val calKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val shortDayFmt = SimpleDateFormat("EEE", Locale.US)
    val fullDayFmt = SimpleDateFormat("MMM d", Locale.US)
    val monthFmt = SimpleDateFormat("MMM", Locale.US)
    val monthYearShortFmt = SimpleDateFormat("MMM yy", Locale.US)
    val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
    val yearFmt = SimpleDateFormat("yyyy", Locale.US)

    fun dayBucket(dateKey: String, axisLabel: String, fullLabel: String): InsightsBarBucket {
        val dayCheckIns = checkIns.filter { it.dateKey == dateKey }
        val daySessions = sessions.filter { it.dateKey == dateKey }
        val focusMins = daySessions.sumOf { it.completedMinutes }
        val passMins = dayCheckIns.filter { it.decision == GatekeeperDecision.PASS.name }.sumOf { it.passMinutes }
        return InsightsBarBucket(
            key = dateKey,
            axisLabel = axisLabel,
            fullLabel = fullLabel,
            focusMinutes = focusMins,
            passMinutes = passMins,
            checkIns = dayCheckIns.size,
            passes = dayCheckIns.count { it.decision == GatekeeperDecision.PASS.name },
            holds = dayCheckIns.count { it.decision == GatekeeperDecision.HOLD.name || it.decision == GatekeeperDecision.WAIT.name },
            sessions = daySessions.size,
            isCurrent = dateKey == todayKey,
        )
    }

    return when (range) {
        InsightsRange.WEEK -> {
            val start = Calendar.getInstance().apply {
                timeInMillis = nowMs
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.WEEK_OF_YEAR, offset)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diff = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
                add(Calendar.DAY_OF_YEAR, diff)
            }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
            val buckets = (0..6).map { i ->
                val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                dayBucket(
                    dateKey = calKeyFmt.format(day.time),
                    axisLabel = shortDayFmt.format(day.time),
                    fullLabel = fullDayFmt.format(day.time),
                )
            }
            val prevStart = (start.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -1) }
            val prevFocusTotal = (0..6).sumOf { i ->
                val key = calKeyFmt.format((prevStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }.time)
                sessions.filter { it.dateKey == key }.sumOf { it.completedMinutes }
            }
            val curFocusTotal = buckets.sumOf { it.focusMinutes }
            val diffPerDay = (curFocusTotal - prevFocusTotal) / 7
            val cmp = when {
                curFocusTotal == 0 && prevFocusTotal == 0 -> "Focus time recorded locally"
                diffPerDay > 0 -> "$diffPerDay min more focus per day than last week"
                diffPerDay < 0 -> "${-diffPerDay} min less focus per day than last week"
                else -> "Steady focus rhythm compared to last week"
            }
            InsightsBundle(
                buckets = buckets,
                rangeLabel = "${fullDayFmt.format(start.time)} \u2013 ${fullDayFmt.format(end.time)}",
                comparisonText = cmp,
                comparisonIsHigher = diffPerDay > 0,
            )
        }

        InsightsRange.MONTH -> {
            val targetMonth = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, offset)
            }
            val prefix = SimpleDateFormat("yyyy-MM", Locale.US).format(targetMonth.time)
            val daysInMonth = targetMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val buckets = (0..3).map { w ->
                val dStart = w * 7 + 1
                val dEnd = if (w == 3) daysInMonth else (w + 1) * 7
                val keys = (dStart..dEnd).map { d -> "$prefix-${d.toString().padStart(2, '0')}" }.toSet()
                val ci = checkIns.filter { it.dateKey in keys }
                val ss = sessions.filter { it.dateKey in keys }
                InsightsBarBucket(
                    key = "$prefix-w$w",
                    axisLabel = "W${w + 1}",
                    fullLabel = "${monthFmt.format(targetMonth.time)} $dStart\u2013$dEnd",
                    focusMinutes = ss.sumOf { it.completedMinutes },
                    passMinutes = ci.filter { it.decision == GatekeeperDecision.PASS.name }.sumOf { it.passMinutes },
                    checkIns = ci.size,
                    passes = ci.count { it.decision == GatekeeperDecision.PASS.name },
                    holds = ci.count { it.decision == GatekeeperDecision.HOLD.name || it.decision == GatekeeperDecision.WAIT.name },
                    sessions = ss.size,
                    isCurrent = todayKey in keys,
                )
            }
            InsightsBundle(
                buckets = buckets,
                rangeLabel = monthYearFmt.format(targetMonth.time),
                comparisonText = "Monthly focus summary",
                comparisonIsHigher = false,
            )
        }

        InsightsRange.YEAR -> {
            val targetYear = Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(Calendar.YEAR, offset)
            }
            val yr = targetYear.get(Calendar.YEAR)
            val curPrefix = todayKey.take(7)
            val buckets = (0..11).map { m ->
                val prefix = "$yr-${(m + 1).toString().padStart(2, '0')}"
                val ci = checkIns.filter { it.dateKey.startsWith(prefix) }
                val ss = sessions.filter { it.dateKey.startsWith(prefix) }
                val labelCal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.MONTH, m)
                }
                InsightsBarBucket(
                    key = prefix,
                    axisLabel = monthFmt.format(labelCal.time).take(1),
                    fullLabel = "${monthFmt.format(labelCal.time)} $yr",
                    focusMinutes = ss.sumOf { it.completedMinutes },
                    passMinutes = ci.filter { it.decision == GatekeeperDecision.PASS.name }.sumOf { it.passMinutes },
                    checkIns = ci.size,
                    passes = ci.count { it.decision == GatekeeperDecision.PASS.name },
                    holds = ci.count { it.decision == GatekeeperDecision.HOLD.name || it.decision == GatekeeperDecision.WAIT.name },
                    sessions = ss.size,
                    isCurrent = prefix == curPrefix,
                )
            }
            InsightsBundle(
                buckets = buckets,
                rangeLabel = yearFmt.format(targetYear.time),
                comparisonText = "Yearly focus summary",
                comparisonIsHigher = false,
            )
        }

        InsightsRange.ALL -> {
            val allKeys = (checkIns.map { it.dateKey } + sessions.map { it.dateKey })
                .filter { it.length >= 7 }
                .map { it.take(7) }
                .distinct()
                .sorted()
                .ifEmpty { listOf(todayKey.take(7)) }
            val spansMultipleYears = allKeys.map { it.take(4) }.distinct().size > 1
            val buckets = allKeys.map { prefix ->
                val ci = checkIns.filter { it.dateKey.startsWith(prefix) }
                val ss = sessions.filter { it.dateKey.startsWith(prefix) }
                val parsedYear = prefix.substring(0, 4).toIntOrNull()
                val parsedMonth = prefix.substring(5, 7).toIntOrNull()?.minus(1)
                val labelCal = if (parsedYear != null && parsedMonth != null && parsedMonth in 0..11) {
                    Calendar.getInstance().apply {
                        set(Calendar.YEAR, parsedYear)
                        set(Calendar.MONTH, parsedMonth)
                        set(Calendar.DAY_OF_MONTH, 1)
                    }
                } else {
                    null
                }
                val axisLabel = when {
                    labelCal == null -> prefix
                    spansMultipleYears -> monthYearShortFmt.format(labelCal.time)
                    else -> monthFmt.format(labelCal.time)
                }
                val fullLabel = if (labelCal != null) monthYearShortFmt.format(labelCal.time) else prefix
                InsightsBarBucket(
                    key = prefix,
                    axisLabel = axisLabel,
                    fullLabel = fullLabel,
                    focusMinutes = ss.sumOf { it.completedMinutes },
                    passMinutes = ci.filter { it.decision == GatekeeperDecision.PASS.name }.sumOf { it.passMinutes },
                    checkIns = ci.size,
                    passes = ci.count { it.decision == GatekeeperDecision.PASS.name },
                    holds = ci.count { it.decision == GatekeeperDecision.HOLD.name || it.decision == GatekeeperDecision.WAIT.name },
                    sessions = ss.size,
                    isCurrent = prefix == todayKey.take(7),
                )
            }
            InsightsBundle(
                buckets = buckets,
                rangeLabel = "All recorded history",
                comparisonText = "Stays on-device only",
                comparisonIsHigher = false,
            )
        }
    }
}

private fun computeStreak(
    checkIns: List<CheckInRecordEntity>,
    sessions: List<FocusSessionEntity>,
    nowMs: Long,
): Pair<Int, List<Boolean>> {
    val activeDates = buildSet {
        checkIns.forEach {
            if (it.decision == GatekeeperDecision.PASS.name) {
                add(it.dateKey)
            }
        }
        sessions.forEach {
            if (it.completedMinutes > 0) {
                add(it.dateKey)
            }
        }
    }
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    var streak = 0
    val probe = Calendar.getInstance().apply { timeInMillis = nowMs }
    while (streak < 365) {
        val key = fmt.format(probe.time)
        if (key in activeDates) {
            streak++
            probe.add(Calendar.DAY_OF_YEAR, -1)
        } else if (streak == 0) {
            // Allow continuing yesterday's streak even before today's first entry
            probe.add(Calendar.DAY_OF_YEAR, -1)
            val yKey = fmt.format(probe.time)
            if (yKey in activeDates) {
                streak++
                probe.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        } else {
            break
        }
    }

    val weekStart = Calendar.getInstance().apply {
        timeInMillis = nowMs
        firstDayOfWeek = Calendar.MONDAY
        val dow = get(Calendar.DAY_OF_WEEK)
        val diff = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
        add(Calendar.DAY_OF_YEAR, diff)
    }
    val activeWeekDays = (0..6).map { i ->
        val key = fmt.format((weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }.time)
        key in activeDates
    }
    return streak to activeWeekDays
}
