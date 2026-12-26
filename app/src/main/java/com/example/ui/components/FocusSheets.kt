package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.FocusSkyMode
import com.example.ui.MAX_FOCUS_SECONDS
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import java.util.Locale

private val WHEEL_ITEM_HEIGHT = 44.dp

/**
 * Serene dark forest-moss sheet opened by tapping the big Focus timer digits.
 * Lets the user either slide scrollable Hours / Minutes / Seconds drum wheels
 * or switch to direct numeric typing, clamping cleanly to 00:00:00..24:00:00.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerWheelSheet(
    initialSeconds: Long,
    onDismiss: () -> Unit,
    onConfirmSeconds: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    val clampedInit = initialSeconds.coerceIn(0L, MAX_FOCUS_SECONDS)
    var hours by remember { mutableIntStateOf((clampedInit / 3600L).toInt()) }
    var minutes by remember { mutableIntStateOf(((clampedInit % 3600L) / 60L).toInt()) }
    var seconds by remember { mutableIntStateOf((clampedInit % 60L).toInt()) }

    var typingMode by remember { mutableStateOf(false) }
    var hoursText by remember { mutableStateOf(hours.toString().padStart(2, '0')) }
    var minutesText by remember { mutableStateOf(minutes.toString().padStart(2, '0')) }
    var secondsText by remember { mutableStateOf(seconds.toString().padStart(2, '0')) }

    // Clamp minutes/seconds to 00 when hours reaches 24
    val effectiveTotalSeconds = if (typingMode) {
        val h = (hoursText.toIntOrNull() ?: 0).coerceIn(0, 24)
        val m = if (h == 24) 0 else (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
        val s = if (h == 24) 0 else (secondsText.toIntOrNull() ?: 0).coerceIn(0, 59)
        (h * 3600L + m * 60L + s).coerceIn(0L, MAX_FOCUS_SECONDS)
    } else {
        val m = if (hours == 24) 0 else minutes
        val s = if (hours == 24) 0 else seconds
        (hours * 3600L + m * 60L + s).coerceIn(0L, MAX_FOCUS_SECONDS)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(GatekeeperMutedText.copy(alpha = 0.38f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Set duration",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                    )
                    Text(
                        text = if (typingMode) "Type hours, minutes, and seconds" else "Scroll up to 24 hours",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }

                // Switch between scrollable wheels and direct numeric typing
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!typingMode) {
                            hoursText = hours.toString().padStart(2, '0')
                            minutesText = (if (hours == 24) 0 else minutes).toString().padStart(2, '0')
                            secondsText = (if (hours == 24) 0 else seconds).toString().padStart(2, '0')
                        } else {
                            hours = (hoursText.toIntOrNull() ?: 0).coerceIn(0, 24)
                            minutes = if (hours == 24) 0 else (minutesText.toIntOrNull() ?: 0).coerceIn(0, 59)
                            seconds = if (hours == 24) 0 else (secondsText.toIntOrNull() ?: 0).coerceIn(0, 59)
                        }
                        typingMode = !typingMode
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("time_picker_mode_toggle"),
                    shape = RoundedCornerShape(999.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (typingMode) Icons.Outlined.Schedule else Icons.Outlined.Keyboard,
                            contentDescription = if (typingMode) "Switch to scroll wheels" else "Switch to typing",
                            tint = GatekeeperSageBubble,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (typingMode) "Wheels" else "Type",
                            style = MaterialTheme.typography.labelMedium,
                            color = GatekeeperAiText,
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = typingMode,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "time_picker_content",
            ) { isTyping ->
                if (!isTyping) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(WHEEL_ITEM_HEIGHT * 3 + 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Subtle center selection highlight bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(WHEEL_ITEM_HEIGHT)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GatekeeperAiBubble)
                                .border(1.dp, GatekeeperInputBorder, RoundedCornerShape(14.dp)),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DurationWheelColumn(
                                label = "h",
                                range = 0..24,
                                value = hours,
                                onValueChange = { newH ->
                                    hours = newH
                                    if (newH == 24) {
                                        minutes = 0
                                        seconds = 0
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FrauncesFontFamily,
                                ),
                                color = GatekeeperMutedText,
                            )
                            DurationWheelColumn(
                                label = "m",
                                range = 0..59,
                                value = if (hours == 24) 0 else minutes,
                                onValueChange = { newM ->
                                    if (hours < 24) minutes = newM
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FrauncesFontFamily,
                                ),
                                color = GatekeeperMutedText,
                            )
                            DurationWheelColumn(
                                label = "s",
                                range = 0..59,
                                value = if (hours == 24) 0 else seconds,
                                onValueChange = { newS ->
                                    if (hours < 24) seconds = newS
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NumericTimeField(
                            value = hoursText,
                            label = "hours",
                            maxVal = 24,
                            onValueChange = { raw ->
                                hoursText = raw
                                if ((raw.toIntOrNull() ?: 0) >= 24) {
                                    minutesText = "00"
                                    secondsText = "00"
                                }
                            },
                            testTag = "time_input_hours",
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FrauncesFontFamily),
                            color = GatekeeperMutedText,
                        )
                        NumericTimeField(
                            value = minutesText,
                            label = "min",
                            maxVal = 59,
                            enabled = (hoursText.toIntOrNull() ?: 0) < 24,
                            onValueChange = { minutesText = it },
                            testTag = "time_input_minutes",
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FrauncesFontFamily),
                            color = GatekeeperMutedText,
                        )
                        NumericTimeField(
                            value = secondsText,
                            label = "sec",
                            maxVal = 59,
                            enabled = (hoursText.toIntOrNull() ?: 0) < 24,
                            onValueChange = { secondsText = it },
                            testTag = "time_input_seconds",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("time_picker_cancel"),
                ) {
                    Text("Cancel", color = GatekeeperMutedText)
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirmSeconds(effectiveTotalSeconds)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("time_picker_confirm"),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                    ),
                ) {
                    Text(
                        text = if (effectiveTotalSeconds == 0L) "Set 00:00" else "Set time",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun DurationWheelColumn(
    label: String,
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val items = remember(range) { range.toList() }
    val initialIndex = (value - range.first).coerceIn(0, items.lastIndex)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: initialIndex
        }
    }

    LaunchedEffect(centerIndex) {
        val nextVal = items.getOrNull(centerIndex) ?: return@LaunchedEffect
        if (nextVal != value) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValueChange(nextVal)
        }
    }

    // Keep wheel synced if parent clamps (e.g., hours hits 24 → minutes/seconds snap to 0)
    LaunchedEffect(value) {
        val targetIdx = (value - range.first).coerceIn(0, items.lastIndex)
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != targetIdx) {
            listState.animateScrollToItem(targetIdx)
        }
    }

    Box(
        modifier = modifier.height(WHEEL_ITEM_HEIGHT * 3),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT),
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(count = items.size, key = { items[it] }) { idx ->
                val num = items[idx]
                val isSelected = idx == centerIndex
                Row(
                    modifier = Modifier
                        .height(WHEEL_ITEM_HEIGHT)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = String.format(Locale.US, "%02d", num),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontSize = if (isSelected) 28.sp else 20.sp,
                            fontWeight = FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isSelected) GatekeeperAiText else GatekeeperMutedText.copy(alpha = 0.44f),
                        textAlign = TextAlign.Center,
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = GatekeeperSageBubble,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumericTimeField(
    value: String,
    label: String,
    maxVal: Int,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(16.dp),
            color = GatekeeperInputBg.copy(alpha = if (enabled) 1f else 0.45f),
            border = BorderStroke(1.dp, GatekeeperInputBorder),
        ) {
            Box(contentAlignment = Alignment.Center) {
                BasicTextField(
                    value = value,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        val clamped = digits.toIntOrNull()?.coerceAtMost(maxVal)?.toString() ?: digits
                        onValueChange(if (digits.length == 2 && (digits.toIntOrNull() ?: 0) <= maxVal) digits else clamped)
                    },
                    enabled = enabled,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontFamily = FrauncesFontFamily,
                        fontSize = 30.sp,
                        fontFeatureSettings = "tnum",
                        color = if (enabled) GatekeeperAiText else GatekeeperMutedText.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(GatekeeperSageBubble),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag(testTag),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GatekeeperMutedText,
        )
    }
}

/**
 * Minimal settings sheet beside the Gatekeeper button on the Focus screen,
 * letting the user choose whether the animated sky tracks the session timer
 * (default) or the device clock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkySettingsSheet(
    currentMode: FocusSkyMode,
    currentPhaseLabel: String,
    onSelectMode: (FocusSkyMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(GatekeeperMutedText.copy(alpha = 0.38f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sky mood",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                    )
                    Text(
                        text = "Controls sunrise, afternoon, and sunset motion",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WbTwilight,
                            contentDescription = null,
                            tint = GatekeeperSageBubble,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = currentPhaseLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = GatekeeperAiText,
                        )
                    }
                }
            }

            FocusSkyMode.entries.forEach { mode ->
                val selected = mode == currentMode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                            onDismiss()
                        }
                        .testTag("sky_mode_${mode.name.lowercase(Locale.US)}"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) GatekeeperSageBubble.copy(alpha = 0.14f) else GatekeeperAiBubble,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) GatekeeperSageBubble.copy(alpha = 0.72f) else GatekeeperInputBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = GatekeeperAiText,
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = GatekeeperMutedText,
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(GatekeeperSageBubble),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = GatekeeperSageInk,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm two-step confirmation dialog before actually stopping an active focus timer.
 * Step 1: "Leave this session?" -> Continue stopping / Keep focusing
 * Step 2: "Stop timer now?" -> Stop timer / Stay focused
 */
@Composable
fun TwoStepStopConfirmDialog(
    step: Int,
    onAdvanceStep: () -> Unit,
    onConfirmStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = GatekeeperBgMid,
            border = BorderStroke(1.dp, GatekeeperInputBorder),
            tonalElevation = 0.dp,
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically { it / 6 }) togetherWith
                        (fadeOut(tween(160)) + slideOutVertically { -it / 6 })
                },
                label = "stop_confirm_step",
            ) { currentStep ->
                val isFinalStep = currentStep >= 2
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Subtle step dots (1 of 2 / 2 of 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = if (!isFinalStep) 18.dp else 6.dp, height = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(GatekeeperSageBubble),
                        )
                        Box(
                            modifier = Modifier
                                .size(width = if (isFinalStep) 18.dp else 6.dp, height = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isFinalStep) Color(0xFFE09F87) else GatekeeperMutedText.copy(alpha = 0.3f),
                                ),
                        )
                    }

                    Text(
                        text = if (!isFinalStep) "Leave this session?" else "Stop timer now?",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = if (!isFinalStep) {
                            "Take a breath. You're still inside your focus window."
                        } else {
                            "Confirm once more to end this session and return to the dial."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = GatekeeperMutedText,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag(if (!isFinalStep) "stop_dialog_keep_focusing" else "stop_dialog_stay_focused"),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GatekeeperSageBubble,
                            contentColor = GatekeeperSageInk,
                        ),
                    ) {
                        Text(
                            text = if (!isFinalStep) "Keep focusing" else "Stay focused",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }

                    TextButton(
                        onClick = {
                            if (!isFinalStep) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdvanceStep()
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onConfirmStop()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (!isFinalStep) "stop_dialog_continue" else "stop_dialog_confirm_stop"),
                    ) {
                        Text(
                            text = if (!isFinalStep) "Continue stopping" else "Stop timer",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = if (isFinalStep) Color(0xFFE09F87) else GatekeeperMutedText,
                        )
                    }
                }
            }
        }
    }
}
