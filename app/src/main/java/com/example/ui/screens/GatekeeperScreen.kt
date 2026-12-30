package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.data.EmergencyDuration
import com.example.data.EmergencyPassLogEntity
import com.example.data.GatekeeperPersonality
import com.example.data.GatekeeperPreferences
import com.example.data.formatClock
import com.example.data.strictnessDescription
import com.example.data.strictnessLabel
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.ThresholdOrbAvatar
import com.example.ui.components.sereneForestBackdrop
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private val NAME_PRESETS = listOf("Future Me", "Gatekeeper", "Sage", "Coach")

@Composable
fun GatekeeperScreen(
    preferences: GatekeeperPreferences,
    recentEmergencyLogs: List<EmergencyPassLogEntity>,
    nowMs: Long,
    onSetName: (String) -> Unit,
    onSetPersonality: (GatekeeperPersonality) -> Unit,
    onSetStrictness: (Int) -> Unit,
    onSetShareSingleAppLimit: (Boolean) -> Unit,
    onActivateEmergencyPass: (EmergencyDuration) -> Unit,
    onEndEmergencyPass: () -> Unit,
    onClearLocalHistory: () -> Unit,
    modifier: Modifier = Modifier,
    hasRequiredPermissions: Boolean = true,
    onSetProtectionEnabled: (Boolean) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var draftName by rememberSaveable { mutableStateOf(preferences.gatekeeperName) }
    var hasEditedName by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    val personalities = GatekeeperPersonality.entries
    val pagerState = rememberPagerState(
        initialPage = personalities.indexOf(preferences.personality).coerceAtLeast(0),
        pageCount = { personalities.size },
    )

    LaunchedEffect(preferences.personality) {
        val target = personalities.indexOf(preferences.personality).coerceAtLeast(0)
        if (pagerState.settledPage != target && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val swiped = personalities[pagerState.settledPage]
        if (swiped != preferences.personality) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSetPersonality(swiped)
        }
    }

    LaunchedEffect(preferences.gatekeeperName) {
        if (!hasEditedName) {
            draftName = preferences.gatekeeperName
        }
    }

    val emergencyActive = preferences.isEmergencyActive(nowMs)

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
            contentPadding = PaddingValues(top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Editorial Header
            item {
                StaggeredEntrance(
                    index = 0,
                    modifier = Modifier.padding(horizontal = 22.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Gatekeeper",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = FrauncesFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 36.sp,
                                letterSpacing = (-0.6).sp,
                            ),
                            color = GatekeeperAiText,
                        )
                        Text(
                            text = "Voice, strictness & emergency pass.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GatekeeperMutedText,
                        )
                    }
                }
            }

            // Serene Identity Hero Card
            item {
                StaggeredEntrance(
                    index = 1,
                    modifier = Modifier.padding(horizontal = 22.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xFF1A281E),
                        border = BorderStroke(1.dp, GatekeeperSageBubble.copy(alpha = 0.28f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ThresholdOrbAvatar(size = 62.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = GatekeeperSageBubble,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    AnimatedContent(
                                        targetState = "${preferences.personality.displayName} \u00B7 Level ${preferences.strictness} (${strictnessLabel(preferences.strictness)})",
                                        label = "persona_badge",
                                    ) { badge ->
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GatekeeperSageBubble,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = preferences.gatekeeperName,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = FrauncesFontFamily,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                    color = GatekeeperAiText,
                                )
                            }
                        }
                    }
                }
            }

            // 24/7 Protection Toggle Card
            item {
                val isProtected = preferences.protectionEnabled && hasRequiredPermissions
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .testTag("protection_toggle_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = if (isProtected) Color(0xFF1A281E) else GatekeeperAiBubble,
                    border = BorderStroke(
                        1.dp,
                        if (isProtected) GatekeeperSageBubble.copy(alpha = 0.35f) else GatekeeperInputBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = if (isProtected) GatekeeperSageBubble else GatekeeperMutedText,
                                modifier = Modifier.size(21.dp),
                            )
                            Column {
                                Text(
                                    text = "24/7 Protection",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GatekeeperAiText,
                                )
                                Text(
                                    text = when {
                                        !hasRequiredPermissions -> "Grant overlay & usage permissions to enable."
                                        preferences.protectionEnabled -> "Actively guarding your apps in the background."
                                        else -> "Paused. Guarded apps will open without check-ins."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GatekeeperMutedText,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = preferences.protectionEnabled && hasRequiredPermissions,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetProtectionEnabled(enabled)
                            },
                            modifier = Modifier.testTag("protection_toggle_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GatekeeperSageInk,
                                checkedTrackColor = GatekeeperSageBubble,
                                uncheckedThumbColor = GatekeeperMutedText,
                                uncheckedTrackColor = Color(0xFF283029),
                                uncheckedBorderColor = GatekeeperInputBorder,
                            ),
                        )
                    }
                }
            }

            // Swipeable Personality Carousel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.gatekeeper_personality_label),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FrauncesFontFamily,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = GatekeeperAiText,
                        )
                        Text(
                            text = "Swipe",
                            style = MaterialTheme.typography.labelSmall,
                            color = GatekeeperMutedText,
                        )
                    }

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        pageSpacing = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("personality_carousel"),
                    ) { page ->
                        val personality = personalities[page]
                        val selected = preferences.personality == personality
                        val pageOffset = (
                            (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).absoluteValue.coerceIn(0f, 1f)
                        val scale = lerp(1f, 0.91f, pageOffset)
                        val alpha = lerp(1f, 0.58f, pageOffset)

                        Surface(
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(page) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
                                .testTag("personality_${personality.name.lowercase()}"),
                            shape = RoundedCornerShape(26.dp),
                            color = if (selected) Color(0xFF1D2A20) else GatekeeperAiBubble,
                            border = BorderStroke(
                                width = if (selected) 1.4.dp else 1.dp,
                                color = if (selected) {
                                    GatekeeperSageBubble.copy(alpha = 0.72f)
                                } else {
                                    GatekeeperInputBorder
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = personality.displayName,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = FrauncesFontFamily,
                                                fontWeight = FontWeight.Normal,
                                            ),
                                            color = GatekeeperAiText,
                                        )
                                        Text(
                                            text = personality.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GatekeeperMutedText,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = GatekeeperSageBubble,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Black.copy(alpha = 0.24f),
                                ) {
                                    Text(
                                        text = "\"${personality.sampleQuote}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GatekeeperAiText.copy(alpha = 0.92f),
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Smooth Animated Dot Indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        personalities.forEachIndexed { index, _ ->
                            val isActive = pagerState.currentPage == index
                            val dotWidth by animateDpAsState(
                                targetValue = if (isActive) 22.dp else 7.dp,
                                animationSpec = spring(dampingRatio = 0.72f),
                                label = "dot_width_$index",
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    GatekeeperSageBubble
                                } else {
                                    GatekeeperInputBorder
                                },
                                label = "dot_color_$index",
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .height(7.dp)
                                    .width(dotWidth)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            )
                        }
                    }
                }
            }

            // Name Editor Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.gatekeeper_name_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = GatekeeperAiText,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = draftName,
                                onValueChange = {
                                    hasEditedName = true
                                    draftName = it.take(28)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(999.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = GatekeeperInputBg,
                                    unfocusedContainerColor = GatekeeperInputBg,
                                    focusedBorderColor = GatekeeperSageBubble,
                                    unfocusedBorderColor = GatekeeperInputBorder,
                                    focusedTextColor = GatekeeperAiText,
                                    unfocusedTextColor = GatekeeperAiText,
                                    cursorColor = GatekeeperSageBubble,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gatekeeper_name_input"),
                                placeholder = { Text("Future Me", color = GatekeeperMutedText) },
                            )
                            Button(
                                onClick = {
                                    hasEditedName = false
                                    onSetName(draftName)
                                },
                                enabled = draftName.trim().isNotBlank() && draftName.trim() != preferences.gatekeeperName,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GatekeeperSageBubble,
                                    contentColor = GatekeeperSageInk,
                                    disabledContainerColor = Color(0xFF283029),
                                    disabledContentColor = GatekeeperMutedText,
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("gatekeeper_name_save"),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text("Save", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NAME_PRESETS.forEach { preset ->
                                val active = preferences.gatekeeperName == preset
                                Surface(
                                    onClick = {
                                        hasEditedName = false
                                        draftName = preset
                                        onSetName(preset)
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) GatekeeperSageBubble else GatekeeperInputBg,
                                    border = if (active) null else BorderStroke(1.dp, GatekeeperInputBorder),
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (active) GatekeeperSageInk else GatekeeperMutedText,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Strictness Slider with Animated Intensity Bars
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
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
                            Text(
                                text = stringResource(R.string.gatekeeper_strictness_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = GatekeeperAiText,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF223326),
                            ) {
                                Text(
                                    text = "${preferences.strictness} \u00B7 ${strictnessLabel(preferences.strictness)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = GatekeeperSageBubble,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            for (level in 1..5) {
                                val active = level <= preferences.strictness
                                val barHeight by animateDpAsState(
                                    targetValue = (8 + level * 3.6f).dp,
                                    animationSpec = spring(dampingRatio = 0.7f),
                                    label = "bar_h_$level",
                                )
                                val barColor by animateColorAsState(
                                    targetValue = if (active) {
                                        if (preferences.strictness >= 4) Color(0xFFDDC594) else GatekeeperSageBubble
                                    } else {
                                        Color.White.copy(alpha = 0.08f)
                                    },
                                    label = "bar_c_$level",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(barHeight)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(barColor)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSetStrictness(level)
                                        }
                                )
                            }
                        }

                        Slider(
                            value = preferences.strictness.toFloat(),
                            onValueChange = { onSetStrictness(it.roundToInt()) },
                            valueRange = 1f..5f,
                            steps = 3,
                            colors = SliderDefaults.colors(
                                thumbColor = GatekeeperSageBubble,
                                activeTrackColor = GatekeeperSageBubble,
                                inactiveTrackColor = Color.White.copy(alpha = 0.12f),
                            ),
                            modifier = Modifier.testTag("strictness_slider"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("1 \u00B7 Lenient", style = MaterialTheme.typography.labelSmall, color = GatekeeperMutedText)
                            Text("5 \u00B7 Firm", style = MaterialTheme.typography.labelSmall, color = GatekeeperMutedText)
                        }
                        Text(
                            text = strictnessDescription(preferences.strictness),
                            style = MaterialTheme.typography.bodySmall,
                            color = GatekeeperMutedText,
                        )
                    }
                }
            }

            // Emergency Pass Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = if (emergencyActive) Color(0xFF332B1D) else GatekeeperAiBubble,
                    border = BorderStroke(
                        1.dp,
                        if (emergencyActive) Color(0xFFDDC594).copy(alpha = 0.5f) else GatekeeperInputBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = Color(0xFFDDC594),
                                modifier = Modifier.size(21.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.emergency_pass_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GatekeeperAiText,
                                )
                                Text(
                                    text = stringResource(R.string.emergency_pass_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GatekeeperMutedText,
                                )
                            }
                        }

                        if (emergencyActive) {
                            val remainingSecs = ((preferences.emergencyExpiresAtMs - nowMs) / 1000L).coerceAtLeast(0L)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = formatClock(remainingSecs),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = FrauncesFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = Color(0xFFDDC594),
                                )
                                Button(
                                    onClick = onEndEmergencyPass,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFDDC594),
                                        contentColor = Color(0xFF1D170E),
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(stringResource(R.string.emergency_end_early), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EmergencyDuration.entries.forEach { duration ->
                                    OutlinedButton(
                                        onClick = { onActivateEmergencyPass(duration) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_emergency_${duration.minutes}"),
                                        border = BorderStroke(1.dp, Color(0xFFDDC594).copy(alpha = 0.42f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDDC594)),
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                    ) {
                                        Text(
                                            text = duration.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        if (recentEmergencyLogs.isNotEmpty()) {
                            val last = recentEmergencyLogs.first()
                            val dateText = remember(last.startedAtMs) {
                                SimpleDateFormat("MMM d \u00B7 h:mm a", Locale.US).format(Date(last.startedAtMs))
                            }
                            Text(
                                text = "Last used: ${last.label} on $dateText",
                                style = MaterialTheme.typography.labelSmall,
                                color = GatekeeperMutedText,
                            )
                        }
                    }
                }
            }

            // On-Device Privacy Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = GatekeeperSageBubble,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = stringResource(R.string.privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = GatekeeperAiText,
                            )
                        }
                        Text(
                            text = stringResource(R.string.privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = GatekeeperMutedText,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include single app limit",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GatekeeperAiText,
                                )
                                Text(
                                    text = "Share remaining minutes only for the app you check into.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GatekeeperMutedText,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = preferences.shareAppLimitContext,
                                onCheckedChange = onSetShareSingleAppLimit,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = GatekeeperSageInk,
                                    checkedTrackColor = GatekeeperSageBubble,
                                    uncheckedThumbColor = GatekeeperMutedText,
                                    uncheckedTrackColor = Color(0xFF283029),
                                    uncheckedBorderColor = GatekeeperInputBorder,
                                ),
                            )
                        }
                        TextButton(
                            onClick = { showClearDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFE6A295)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_local_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.clear_local_history))
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = GatekeeperBgMid,
            titleContentColor = GatekeeperAiText,
            textContentColor = GatekeeperMutedText,
            title = {
                Text(
                    text = "Clear local history?",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.Normal,
                    ),
                )
            },
            text = {
                Text("This removes all on-device check-in logs, focus history, and emergency pass logs from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLocalHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD98778),
                        contentColor = Color(0xFF24100C),
                    ),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = GatekeeperSageBubble)
                }
            },
        )
    }
}
