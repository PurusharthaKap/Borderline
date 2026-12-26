package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgBottom
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperBgTop
import com.example.ui.theme.GatekeeperDoorGlyph
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.GatekeeperTicketCream
import com.example.ui.theme.GatekeeperTicketInk
import com.example.ui.theme.GatekeeperTicketMuted
import com.example.ui.theme.GatekeeperTicketStubCircle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Minimal thin line-art doorway/threshold glyph matching the serene gate screen.
 */
@Composable
fun ThresholdDoorwayGlyph(
    modifier: Modifier = Modifier,
    color: Color = GatekeeperDoorGlyph,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.9.dp.toPx()
        val doorWidth = size.width * 0.56f
        val doorHeight = size.height * 0.72f
        val left = (size.width - doorWidth) / 2f
        val top = size.height * 0.14f
        val baseY = top + doorHeight

        val framePath = Path().apply {
            moveTo(left, baseY)
            lineTo(left, top)
            lineTo(left + doorWidth, top)
            lineTo(left + doorWidth, baseY)
        }
        drawPath(
            path = framePath,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.08f, baseY),
            end = Offset(size.width * 0.92f, baseY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Calm dark forest-moss "You've reached your Threshold." gate screen shown when
 * a guarded app hits its daily limit or during an active Focus Session.
 */
@Composable
fun ThresholdReachedGate(
    appName: String,
    reasonLabel: String,
    onCheckIn: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val pulse = rememberInfiniteTransition(label = "gate_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_scale",
    )
    val ringAlpha by pulse.animateFloat(
        initialValue = 0.36f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        GatekeeperBgMid,
                        GatekeeperBgBottom,
                        GatekeeperBgBottom,
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
    ) {
        // Gentle upper moss glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            GatekeeperBgTop.copy(alpha = 0.42f),
                            Color.Transparent,
                        )
                    )
                )
        )

        // Centered doorway + calm copy
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-24).dp)
                .widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ThresholdDoorwayGlyph(
                modifier = Modifier.size(width = 86.dp, height = 74.dp),
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "You\u2019ve reached your Threshold.",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                ),
                color = GatekeeperAiText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Take a breath. Check in\nbefore continuing.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 22.sp,
                ),
                color = GatekeeperMutedText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "$appName \u00B7 $reasonLabel",
                style = MaterialTheme.typography.labelSmall,
                color = GatekeeperMutedText.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
        }

        // Bottom sage pill "Check In" + quiet "Not now"
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 230.dp, height = 58.dp)
                        .scale(ringScale)
                        .alpha(ringAlpha)
                        .border(1.5.dp, GatekeeperSageBubble, RoundedCornerShape(999.dp))
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckIn()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("threshold_gate_checkin_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = GatekeeperSageBubble,
                    contentColor = GatekeeperSageInk,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Check In",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNotNow()
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("threshold_gate_not_now_button"),
            ) {
                Text(
                    text = "Not now",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GatekeeperMutedText,
                )
            }
        }
    }
}

/**
 * Custom rounded ticket shape with a crisp semicircular notch on the left edge,
 * inspired by classic transit passes.
 */
private fun leftNotchTicketShape(notchRadiusPx: Float, cornerRadiusPx: Float) = GenericShape { size, _ ->
    val r = cornerRadiusPx.coerceAtMost(size.minDimension / 2f)
    val nr = notchRadiusPx.coerceAtMost(size.height * 0.25f)
    val midY = size.height / 2f

    // Start at top-left after corner arc
    moveTo(r, 0f)
    lineTo(size.width - r, 0f)
    arcTo(
        rect = Rect(size.width - 2 * r, 0f, size.width, 2 * r),
        startAngleDegrees = -90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(size.width, size.height - r)
    arcTo(
        rect = Rect(size.width - 2 * r, size.height - 2 * r, size.width, size.height),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(r, size.height)
    arcTo(
        rect = Rect(0f, size.height - 2 * r, 2 * r, size.height),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    lineTo(0f, midY + nr)
    // Semicircular inward notch on the left edge
    arcTo(
        rect = Rect(-nr, midY - nr, nr, midY + nr),
        startAngleDegrees = 90f,
        sweepAngleDegrees = -180f,
        forceMoveTo = false,
    )
    lineTo(0f, r)
    arcTo(
        rect = Rect(0f, 0f, 2 * r, 2 * r),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false,
    )
    close()
}

/**
 * Interactive cream/ivory perforated PASS ticket matching the uploaded video:
 * - Freshly granted: shows `PASS`, app name, duration (e.g., `15 min` or `2 hr`),
 *   vertical dashed perforation, and tactile right-hand `PULL →` stub that gently nudges.
 * - Dragging right or down (or tapping): stretches with subtle haptics and micro-tilt;
 *   crossing the tear threshold snaps the stub cleanly away off-screen while the ticket
 *   expands smoothly across the full row.
 * - Immediately after tearing off: triggers `onClaim()` to start the real pass timer,
 *   morphs the giant serif readout live from `15 min` → `14:59` → `14:58`…, and shrinks
 *   a thin olive progress bar across the bottom of the ticket in real time.
 */
@Composable
fun PerforatedPassTicket(
    appName: String,
    minutes: Int,
    isClaimed: Boolean,
    claimedExpiresAtMs: Long = 0L,
    isSuperseded: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val notchRadiusPx = with(density) { 10.dp.toPx() }
    val cornerRadiusPx = with(density) { 16.dp.toPx() }
    val dragThresholdPx = with(density) { 58.dp.toPx() }

    val stubOffsetX = remember { Animatable(0f) }
    val stubOffsetY = remember { Animatable(0f) }
    val stubAlphaAnim = remember { Animatable(if (isClaimed) 0f else 1f) }
    val stubWidthFraction = remember { Animatable(if (isClaimed) 0f else 1f) }
    val bodyRecoilX = remember { Animatable(0f) }

    var tickedHalfway by remember { mutableStateOf(false) }
    var tornOff by remember { mutableStateOf(isClaimed) }
    var localClaimStartMs by remember { mutableStateOf(0L) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    // Synchronize if item comes back already claimed (e.g., state update from ViewModel)
    androidx.compose.runtime.LaunchedEffect(isClaimed) {
        if (isClaimed && !tornOff) {
            tornOff = true
            stubAlphaAnim.snapTo(0f)
            stubWidthFraction.snapTo(0f)
        }
    }

    // Gentle idle breathing pull cue while the stub awaits tearing
    val idleTransition = rememberInfiniteTransition(label = "stub_idle_hint")
    val idleNudgePx by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stub_nudge",
    )

    val totalSeconds = (minutes.coerceAtLeast(1)) * 60L
    val activeExpiryMs = when {
        claimedExpiresAtMs > 0L -> claimedExpiresAtMs
        localClaimStartMs > 0L -> localClaimStartMs + totalSeconds * 1000L
        else -> 0L
    }

    // Live 1-second tick starting the exact instant the stub is torn off
    androidx.compose.runtime.LaunchedEffect(tornOff, activeExpiryMs) {
        if (!tornOff) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        while (activeExpiryMs <= 0L || System.currentTimeMillis() < activeExpiryMs + 1000L) {
            delay(250L)
            nowMs = System.currentTimeMillis()
        }
    }

    val remainingSeconds = if (tornOff && activeExpiryMs > 0L) {
        ((activeExpiryMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
    } else if (tornOff) {
        totalSeconds
    } else {
        totalSeconds
    }
    val remainingFraction = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedBarFraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (tornOff) remainingFraction else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "ticket_progress_bar",
    )

    val mainShape = remember(notchRadiusPx, cornerRadiusPx) {
        leftNotchTicketShape(notchRadiusPx, cornerRadiusPx)
    }
    val stubShape = remember { RoundedCornerShape(16.dp) }

    val interactive = !tornOff && !isSuperseded
    val visualAlpha = when {
        isSuperseded && !tornOff -> 0.42f
        else -> 1f
    }

    val performTearOff: () -> Unit = {
        if (interactive) {
            tornOff = true
            localClaimStartMs = System.currentTimeMillis()
            nowMs = localClaimStartMs
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            // Start the real pass timer immediately as the user pulls the ticket!
            onClaim()

            scope.launch {
                // Soft paper recoil on the main body
                launch {
                    bodyRecoilX.animateTo(
                        targetValue = with(density) { (-6).dp.toPx() },
                        animationSpec = tween(90),
                    )
                    bodyRecoilX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
                    )
                }
                // Stub detaches cleanly outward, tilts, and fades away
                launch {
                    stubOffsetX.animateTo(
                        targetValue = with(density) { 170.dp.toPx() },
                        animationSpec = tween(360, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    stubOffsetY.animateTo(
                        targetValue = with(density) { 58.dp.toPx() },
                        animationSpec = tween(360, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    stubAlphaAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(290),
                    )
                }
                // Smoothly expand main ticket body to full width after stub clears
                delay(140L)
                stubWidthFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                )
            }
        }
    }

    val dragProgress = (hypot(stubOffsetX.value, stubOffsetY.value) / dragThresholdPx).coerceIn(0f, 1f)
    val stubRotation = (stubOffsetX.value * 0.08f + stubOffsetY.value * 0.06f).coerceIn(-12f, 22f)
    val isDragging = stubOffsetX.value > 0.5f || stubOffsetY.value > 0.5f
    val displayNudgePx = if (interactive && !isDragging) {
        with(density) { idleNudgePx.dp.toPx() }
    } else {
        0f
    }

    val formattedUnclaimed = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} hr"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
    val formattedCountdown = remember(remainingSeconds, tornOff, formattedUnclaimed) {
        if (!tornOff) {
            formattedUnclaimed
        } else {
            val hrs = remainingSeconds / 3600L
            val mins = (remainingSeconds % 3600L) / 60L
            val secs = remainingSeconds % 60L
            if (hrs > 0) {
                String.format(java.util.Locale.US, "%d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
            }
        }
    }
    val ticketFinished = tornOff && remainingSeconds <= 0L

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .alpha(visualAlpha)
            .testTag("pass_ticket_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(x = bodyRecoilX.value.roundToInt(), y = 0) },
        ) {
            // Left main cream ticket body (smoothly expands to full width once stub detaches)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(mainShape)
                    .background(GatekeeperTicketCream)
                    .padding(start = 26.dp, end = 22.dp, top = 16.dp, bottom = 16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                isSuperseded && !tornOff -> "UPDATED"
                                ticketFinished -> "EXPIRED"
                                else -> "PASS"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.6.sp,
                                fontSize = 10.5.sp,
                            ),
                            color = GatekeeperTicketMuted,
                        )
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Normal,
                            ),
                            color = GatekeeperTicketMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedContent(
                            targetState = formattedCountdown,
                            transitionSpec = {
                                if (tornOff) {
                                    // Crisp subtle vertical clock tick
                                    (fadeIn(tween(150)) + slideInVertically(tween(150)) { it / 5 }) togetherWith
                                        (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 5 })
                                } else {
                                    (fadeIn(tween(220)) + slideInVertically { it / 3 }) togetherWith
                                        (fadeOut(tween(150)) + slideOutVertically { -it / 3 })
                                }
                            },
                            label = "ticket_countdown",
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = when {
                                        text.length >= 7 -> 38.sp
                                        else -> 46.sp
                                    },
                                    letterSpacing = (-1.2).sp,
                                    lineHeight = 48.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (ticketFinished) GatekeeperTicketMuted else GatekeeperTicketInk,
                                maxLines = 1,
                            )
                        }

                        // Thin olive countdown progress bar appears cleanly when the ticket is pulled
                        androidx.compose.animation.AnimatedVisibility(
                            visible = tornOff,
                            enter = fadeIn(tween(300)),
                            exit = fadeOut(tween(180)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(GatekeeperTicketInk.copy(alpha = 0.14f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedBarFraction)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFF42523D)),
                                )
                            }
                        }
                    }
                }

                // Vertical dashed perforation along right tear edge (dissolves cleanly once torn)
                if (stubWidthFraction.value > 0.05f) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 22.dp)
                            .fillMaxHeight()
                            .width(2.dp)
                            .alpha(stubWidthFraction.value * (1f - dragProgress * 0.4f)),
                    ) {
                        drawLine(
                            color = GatekeeperTicketMuted.copy(alpha = 0.44f),
                            start = Offset(0f, 10.dp.toPx()),
                            end = Offset(0f, size.height - 10.dp.toPx()),
                            strokeWidth = 1.3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        )
                    }
                }
            }

            // Gap + Right tear-off stub ("PULL →"), collapsing smoothly to 0 after tearing away
            if (stubWidthFraction.value > 0.01f) {
                Spacer(modifier = Modifier.width((6.dp * stubWidthFraction.value)))

                Box(
                    modifier = Modifier
                        .width((92.dp * stubWidthFraction.value))
                        .fillMaxHeight()
                        .offset {
                            IntOffset(
                                x = (stubOffsetX.value + displayNudgePx).roundToInt(),
                                y = stubOffsetY.value.roundToInt(),
                            )
                        }
                        .rotate(stubRotation)
                        .alpha(stubAlphaAnim.value)
                        .clip(stubShape)
                        .background(GatekeeperTicketCream)
                        .pointerInput(interactive) {
                            if (!interactive) return@pointerInput
                            detectDragGestures(
                                onDragEnd = {
                                    val dist = hypot(stubOffsetX.value, stubOffsetY.value)
                                    if (dist >= dragThresholdPx) {
                                        performTearOff()
                                    } else {
                                        tickedHalfway = false
                                        scope.launch {
                                            launch {
                                                stubOffsetX.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                                                )
                                            }
                                            launch {
                                                stubOffsetY.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    tickedHalfway = false
                                    scope.launch {
                                        launch { stubOffsetX.animateTo(0f, spring(dampingRatio = 0.7f)) }
                                        launch { stubOffsetY.animateTo(0f, spring(dampingRatio = 0.7f)) }
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val nextX = (stubOffsetX.value + dragAmount.x).coerceIn(-6f, 200f)
                                    val nextY = (stubOffsetY.value + dragAmount.y).coerceIn(-12f, 160f)
                                    scope.launch {
                                        stubOffsetX.snapTo(nextX)
                                        stubOffsetY.snapTo(nextY)
                                    }
                                    val dist = hypot(nextX, nextY)
                                    if (dist >= dragThresholdPx * 0.50f && !tickedHalfway) {
                                        tickedHalfway = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                            )
                        }
                        .clickable(enabled = interactive) { performTearOff() }
                        .testTag("pass_ticket_pull_stub"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "PULL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                                fontSize = 10.sp,
                            ),
                            color = GatekeeperTicketMuted,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (dragProgress > 0.30f) {
                                        GatekeeperSageBubble
                                    } else {
                                        GatekeeperTicketStubCircle.copy(alpha = 0.80f)
                                    },
                                )
                                .border(
                                    width = 1.dp,
                                    color = GatekeeperTicketInk.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Pull to start pass",
                                tint = GatekeeperTicketInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
