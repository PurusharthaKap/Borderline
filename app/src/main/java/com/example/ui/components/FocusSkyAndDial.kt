package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.MAX_FOCUS_SECONDS
import com.example.ui.theme.MistForestDark
import com.example.ui.theme.MistHillFar
import com.example.ui.theme.MistHillMid
import com.example.ui.theme.MistHillNear
import com.example.ui.theme.MistSkyHorizon
import com.example.ui.theme.MistSkyMid
import com.example.ui.theme.MistSkyTop
import com.example.ui.theme.MistSunGlow
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SkyKeyframe(
    val phase: Float,
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val sunColor: Color,
    val hillFar: Color,
    val hillMid: Color,
    val hillNear: Color,
    val forestDark: Color,
    val mistAlpha: Float,
    val horizonLineAlpha: Float,
)

private val SKY_KEYFRAMES = listOf(
    // 0.00 — Sunrise / Dawn: pale dusty-blue zenith, warm cream horizon, soft lavender-peach ridges
    SkyKeyframe(
        phase = 0.00f,
        skyTop = Color(0xFF9CB4C9),
        skyMid = Color(0xFFD5D4D0),
        skyHorizon = Color(0xFFF0D5BE),
        sunColor = Color(0xFFFFF0D2),
        hillFar = Color(0xFFC2ABB6),
        hillMid = Color(0xFFA79EB1),
        hillNear = Color(0xFF838490),
        forestDark = Color(0xFF5D666A),
        mistAlpha = 0.50f,
        horizonLineAlpha = 0.28f,
    ),
    // 0.26 — Morning: serene misty sage-lavender daylight
    SkyKeyframe(
        phase = 0.26f,
        skyTop = Color(0xFF8EA7B3),
        skyMid = Color(0xFFC3CCC8),
        skyHorizon = Color(0xFFE1DACB),
        sunColor = MistSunGlow,
        hillFar = Color(0xFFA8AEB2),
        hillMid = Color(0xFF899592),
        hillNear = Color(0xFF63736B),
        forestDark = Color(0xFF42524B),
        mistAlpha = 0.44f,
        horizonLineAlpha = 0.24f,
    ),
    // 0.50 — Afternoon: crisp open dusty teal-sage clarity
    SkyKeyframe(
        phase = 0.50f,
        skyTop = Color(0xFF7EA0A4),
        skyMid = Color(0xFFA9C3BD),
        skyHorizon = Color(0xFFD5DFD2),
        sunColor = Color(0xFFFCF3DB),
        hillFar = Color(0xFF93ACA8),
        hillMid = Color(0xFF708B84),
        hillNear = Color(0xFF4D665D),
        forestDark = Color(0xFF31443D),
        mistAlpha = 0.32f,
        horizonLineAlpha = 0.25f,
    ),
    // 0.78 — Sunset / Golden Hour: muted amber-terracotta horizon, plum-sage sky
    SkyKeyframe(
        phase = 0.78f,
        skyTop = Color(0xFF3E454E),
        skyMid = Color(0xFF7B6765),
        skyHorizon = Color(0xFFD39570),
        sunColor = Color(0xFFFFC88D),
        hillFar = Color(0xFF635B5D),
        hillMid = Color(0xFF464645),
        hillNear = Color(0xFF2E3530),
        forestDark = Color(0xFF1A221D),
        mistAlpha = 0.26f,
        horizonLineAlpha = 0.14f,
    ),
    // 1.00 — Twilight / Night: calm deep forest-obsidian, quiet moonlight
    SkyKeyframe(
        phase = 1.00f,
        skyTop = Color(0xFF0E1816),
        skyMid = Color(0xFF182622),
        skyHorizon = Color(0xFF263830),
        sunColor = Color(0xFFDFE8DC),
        hillFar = Color(0xFF21312A),
        hillMid = Color(0xFF182620),
        hillNear = Color(0xFF111B16),
        forestDark = Color(0xFF0A110D),
        mistAlpha = 0.14f,
        horizonLineAlpha = 0.06f,
    ),
)

private fun interpolateSky(phase: Float): SkyKeyframe {
    val p = phase.coerceIn(0f, 1f)
    for (i in 0 until SKY_KEYFRAMES.lastIndex) {
        val a = SKY_KEYFRAMES[i]
        val b = SKY_KEYFRAMES[i + 1]
        if (p <= b.phase) {
            val t = ((p - a.phase) / (b.phase - a.phase)).coerceIn(0f, 1f)
            return SkyKeyframe(
                phase = p,
                skyTop = lerp(a.skyTop, b.skyTop, t),
                skyMid = lerp(a.skyMid, b.skyMid, t),
                skyHorizon = lerp(a.skyHorizon, b.skyHorizon, t),
                sunColor = lerp(a.sunColor, b.sunColor, t),
                hillFar = lerp(a.hillFar, b.hillFar, t),
                hillMid = lerp(a.hillMid, b.hillMid, t),
                hillNear = lerp(a.hillNear, b.hillNear, t),
                forestDark = lerp(a.forestDark, b.forestDark, t),
                mistAlpha = a.mistAlpha + (b.mistAlpha - a.mistAlpha) * t,
                horizonLineAlpha = a.horizonLineAlpha + (b.horizonLineAlpha - a.horizonLineAlpha) * t,
            )
        }
    }
    return SKY_KEYFRAMES.last()
}

fun skyPhaseLabel(phase: Float): String {
    val p = phase.coerceIn(0f, 1f)
    return when {
        p < 0.14f -> "Sunrise"
        p < 0.38f -> "Morning"
        p < 0.64f -> "Afternoon"
        p < 0.87f -> "Sunset"
        else -> "Twilight"
    }
}

fun skyIsDark(phase: Float): Boolean = phase.coerceIn(0f, 1f) >= 0.67f

/**
 * Maps local wall-clock time to the day-cycle phase `[0f..1f]`:
 * 05:00 → Sunrise (0.00), 09:00 → Morning (0.26), 13:30 → Afternoon (0.50),
 * 18:30 → Sunset (0.78), 21:00–04:30 → Twilight (0.94..1.00).
 */
fun computeDeviceClockSkyPhase(nowMs: Long): Float {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val hourFloat = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
    return when {
        hourFloat < 4.5f -> 0.98f
        hourFloat < 5.5f -> lerpFloat(0.98f, 0.02f, (hourFloat - 4.5f) / 1.0f).coerceIn(0f, 1f)
        hourFloat < 9.0f -> lerpFloat(0.02f, 0.26f, (hourFloat - 5.5f) / 3.5f)
        hourFloat < 13.5f -> lerpFloat(0.26f, 0.50f, (hourFloat - 9.0f) / 4.5f)
        hourFloat < 18.5f -> lerpFloat(0.50f, 0.78f, (hourFloat - 13.5f) / 5.0f)
        hourFloat < 21.0f -> lerpFloat(0.78f, 0.96f, (hourFloat - 18.5f) / 2.5f)
        else -> lerpFloat(0.96f, 1.00f, (hourFloat - 21.0f) / 3.0f)
    }.coerceIn(0f, 1f)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

private data class StarSpec(val xFrac: Float, val yFrac: Float, val radiusDp: Float, val baseAlpha: Float)

private val NIGHT_STARS = listOf(
    StarSpec(0.12f, 0.11f, 1.3f, 0.75f),
    StarSpec(0.24f, 0.07f, 0.9f, 0.50f),
    StarSpec(0.36f, 0.16f, 1.1f, 0.65f),
    StarSpec(0.49f, 0.09f, 1.4f, 0.80f),
    StarSpec(0.61f, 0.14f, 0.9f, 0.55f),
    StarSpec(0.74f, 0.08f, 1.2f, 0.70f),
    StarSpec(0.86f, 0.13f, 1.0f, 0.60f),
    StarSpec(0.18f, 0.22f, 0.8f, 0.45f),
    StarSpec(0.31f, 0.28f, 1.0f, 0.52f),
    StarSpec(0.44f, 0.24f, 0.8f, 0.40f),
    StarSpec(0.66f, 0.25f, 1.1f, 0.58f),
    StarSpec(0.80f, 0.21f, 0.9f, 0.48f),
    StarSpec(0.92f, 0.26f, 1.0f, 0.55f),
    StarSpec(0.08f, 0.31f, 0.8f, 0.42f),
    StarSpec(0.54f, 0.30f, 0.9f, 0.44f),
    StarSpec(0.72f, 0.34f, 0.8f, 0.38f),
)

/**
 * Procedural living landscape that interpolates smoothly across Sunrise → Morning →
 * Afternoon → Sunset → Twilight with moving sun/moon arc, fading stars, and mist ridges.
 */
@Composable
fun AnimatedDayCycleLandscape(
    skyPhase: Float,
    sunPulse: Float,
    modifier: Modifier = Modifier,
) {
    val stars = remember { NIGHT_STARS }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sky = interpolateSky(skyPhase)
        val p = sky.phase

        // Sky vertical gradient
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to sky.skyTop,
                    0.44f to sky.skyMid,
                    0.66f to sky.skyHorizon,
                    1.0f to sky.forestDark,
                ),
            ),
            size = size,
        )

        // Pinpoint stars smoothly emerging during late sunset / twilight
        val starVisibility = ((p - 0.72f) / 0.24f).coerceIn(0f, 1f)
        if (starVisibility > 0.01f) {
            stars.forEach { star ->
                val twinkle = 0.85f + 0.15f * sin((sunPulse - 1f) * 28f + star.xFrac * 18f)
                drawCircle(
                    color = Color(0xFFF1F5EE).copy(alpha = star.baseAlpha * starVisibility * twinkle),
                    radius = star.radiusDp.dp.toPx(),
                    center = Offset(w * star.xFrac, h * star.yFrac),
                )
            }
        }

        // Sun moving smoothly along a serene daytime arch (0.0 → 0.88)
        val sunArcT = (p / 0.88f).coerceIn(0f, 1f)
        val sunVisibility = (1f - ((p - 0.80f) / 0.12f).coerceIn(0f, 1f))
        if (sunVisibility > 0.01f) {
            val sunX = w * (0.14f + 0.72f * sunArcT)
            val sunY = h * (0.58f - 0.38f * sin(sunArcT * PI.toFloat()))
            val sunCenter = Offset(sunX, sunY)
            val haloRadius = w * 0.44f * sunPulse

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sky.sunColor.copy(alpha = 0.56f * sunVisibility),
                        sky.sunColor.copy(alpha = 0.18f * sunVisibility),
                        Color.Transparent,
                    ),
                    center = sunCenter,
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = sunCenter,
            )
            drawCircle(
                color = sky.sunColor.copy(alpha = 0.88f * sunVisibility),
                radius = w * 0.052f,
                center = sunCenter,
            )
        }

        // Quiet pale moon fading in during twilight
        val moonVisibility = ((p - 0.80f) / 0.18f).coerceIn(0f, 1f)
        if (moonVisibility > 0.01f) {
            val moonCenter = Offset(w * (0.76f - 0.18f * moonVisibility), h * (0.24f - 0.05f * moonVisibility))
            val moonHaloRadius = w * 0.28f * sunPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFDDE8DE).copy(alpha = 0.24f * moonVisibility),
                        Color(0xFFDDE8DE).copy(alpha = 0.06f * moonVisibility),
                        Color.Transparent,
                    ),
                    center = moonCenter,
                    radius = moonHaloRadius,
                ),
                radius = moonHaloRadius,
                center = moonCenter,
            )
            drawCircle(
                color = Color(0xFFEAF0E8).copy(alpha = 0.85f * moonVisibility),
                radius = w * 0.036f,
                center = moonCenter,
            )
            // Soft crescent cutout matching upper twilight sky
            drawCircle(
                color = sky.skyTop.copy(alpha = 0.92f * moonVisibility),
                radius = w * 0.031f,
                center = Offset(moonCenter.x - w * 0.014f, moonCenter.y - w * 0.008f),
            )
        }

        // Soft warm horizon glow near sunrise & sunset
        val goldenGlow = (1f - ((p - 0.04f).let { kotlin.math.abs(it) } / 0.18f)).coerceIn(0f, 1f) +
            (1f - ((p - 0.78f).let { kotlin.math.abs(it) } / 0.16f)).coerceIn(0f, 1f)
        if (goldenGlow > 0.01f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        sky.skyHorizon.copy(alpha = (0.34f * goldenGlow).coerceAtMost(0.42f)),
                        Color.Transparent,
                    ),
                    startY = h * 0.42f,
                    endY = h * 0.68f,
                ),
                topLeft = Offset(0f, h * 0.42f),
                size = Size(w, h * 0.26f),
            )
        }

        // Distant misty mountain ridge
        val farPath = Path().apply {
            moveTo(0f, h * 0.62f)
            quadraticTo(w * 0.16f, h * 0.54f, w * 0.34f, h * 0.60f)
            quadraticTo(w * 0.56f, h * 0.51f, w * 0.78f, h * 0.58f)
            quadraticTo(w * 0.90f, h * 0.55f, w, h * 0.59f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = farPath, color = sky.hillFar.copy(alpha = 0.66f))

        // Mid ridge softly veiled in fog
        val midPath = Path().apply {
            moveTo(0f, h * 0.67f)
            quadraticTo(w * 0.25f, h * 0.63f, w * 0.48f, h * 0.68f)
            quadraticTo(w * 0.72f, h * 0.62f, w, h * 0.66f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            brush = Brush.verticalGradient(
                colors = listOf(sky.hillMid.copy(alpha = 0.68f), sky.hillMid),
                startY = h * 0.62f,
                endY = h * 0.86f,
            ),
            path = midPath,
        )

        // Horizontal valley mist band
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    sky.skyHorizon.copy(alpha = sky.mistAlpha),
                    Color.Transparent,
                ),
                startY = h * 0.62f,
                endY = h * 0.75f,
            ),
            topLeft = Offset(0f, h * 0.62f),
            size = Size(w, h * 0.13f),
        )

        // Near valley slope
        val nearPath = Path().apply {
            moveTo(0f, h * 0.75f)
            quadraticTo(w * 0.30f, h * 0.72f, w * 0.58f, h * 0.76f)
            quadraticTo(w * 0.82f, h * 0.73f, w, h * 0.77f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            brush = Brush.verticalGradient(
                colors = listOf(sky.hillNear.copy(alpha = 0.90f), sky.forestDark),
                startY = h * 0.72f,
                endY = h,
            ),
            path = nearPath,
        )

        // Foreground forest silhouette
        val forePath = Path().apply {
            moveTo(0f, h * 0.89f)
            quadraticTo(w * 0.22f, h * 0.85f, w * 0.46f, h * 0.90f)
            quadraticTo(w * 0.74f, h * 0.84f, w, h * 0.89f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = forePath, color = sky.forestDark.copy(alpha = 0.94f))

        // Delicate high sky horizon lines (fade smoothly at night)
        if (sky.horizonLineAlpha > 0.01f) {
            drawLine(
                color = Color.White.copy(alpha = sky.horizonLineAlpha),
                start = Offset(w * 0.08f, h * 0.31f),
                end = Offset(w * 0.40f, h * 0.31f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = sky.horizonLineAlpha * 0.82f),
                start = Offset(w * 0.60f, h * 0.27f),
                end = Offset(w * 0.92f, h * 0.27f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Multi-turn circular timer dial where 1 full 360° loop = 1 hour (3,600 seconds),
 * supporting continuous dragging smoothly from `00:00` up to `24:00:00`.
 * While running, the drag thumb and setup tick marks smoothly dissolve away,
 * leaving only a serene progress ring around the centered clock.
 */
@Composable
fun CircularMultiTurnDial(
    durationSeconds: Long,
    isRunning: Boolean,
    isCompleted: Boolean,
    runningProgress: Float,
    inkColor: Color,
    knobColor: Color,
    onDurationChangeSeconds: (Long) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentDurationRef by rememberUpdatedState(durationSeconds)
    val currentCallbackRef by rememberUpdatedState(onDurationChangeSeconds)
    val currentDraggingRef by rememberUpdatedState(onDraggingChange)
    val isInteractive = !isRunning && !isCompleted

    var isDragging by remember { mutableStateOf(false) }
    var dragDisplaySeconds by remember { mutableFloatStateOf(durationSeconds.toFloat()) }

    val setupVisibility by animateFloatAsState(
        targetValue = if (isInteractive) 1f else 0f,
        animationSpec = tween(durationMillis = 480),
        label = "dial_setup_chrome",
    )
    val activeTrackAlpha by animateFloatAsState(
        targetValue = when {
            isRunning -> 0.82f
            isCompleted -> 0.90f
            isDragging -> 0.95f
            else -> 0.78f
        },
        animationSpec = tween(durationMillis = 360),
        label = "dial_arc_alpha",
    )

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val dialSize = minOf(maxWidth, maxHeight, 326.dp)
        val strokeWidthPx = with(density) { (if (isDragging) 4.dp else 3.dp).toPx() }
        val hitSlopPx = with(density) { 48.dp.toPx() }

        val effectiveSeconds = if (isDragging) dragDisplaySeconds else durationSeconds.toFloat()
        val fullHours = (effectiveSeconds / 3600f).toInt().coerceIn(0, 24)
        val loopFraction = when {
            effectiveSeconds <= 0f -> 0f
            effectiveSeconds >= MAX_FOCUS_SECONDS.toFloat() -> 1f
            effectiveSeconds % 3600f == 0f && effectiveSeconds > 0f -> 1f
            else -> (effectiveSeconds % 3600f) / 3600f
        }
        val sweepDegrees = when {
            isCompleted -> 360f
            isRunning -> (runningProgress * 360f).coerceIn(0f, 360f)
            else -> loopFraction * 360f
        }

        Box(
            modifier = Modifier
                .size(dialSize)
                .semantics {
                    contentDescription = "Circular focus duration dial, draggable up to 24 hours"
                }
                .then(
                    if (isInteractive) {
                        Modifier.pointerInput(Unit) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val ringRadius = (minOf(size.width, size.height) / 2f) - with(density) { 18.dp.toPx() }

                            var active = false
                            var lastAngleDeg = 0f
                            var accumulatedSec = 0f
                            var lastEmittedMin = -1L
                            var lastEmittedHour = -1L

                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val dist = hypot(startOffset.x - center.x, startOffset.y - center.y)
                                    // Keep the center area free for tapping the digits
                                    if (dist >= ringRadius * 0.62f && dist <= ringRadius + hitSlopPx) {
                                        active = true
                                        isDragging = true
                                        currentDraggingRef(true)
                                        lastAngleDeg = Math.toDegrees(
                                            atan2(
                                                (startOffset.y - center.y).toDouble(),
                                                (startOffset.x - center.x).toDouble(),
                                            ),
                                        ).toFloat()
                                        accumulatedSec = currentDurationRef.toFloat()
                                        dragDisplaySeconds = accumulatedSec
                                        lastEmittedMin = (accumulatedSec / 60f).roundToInt().toLong()
                                        lastEmittedHour = lastEmittedMin / 60L
                                    } else {
                                        active = false
                                    }
                                },
                                onDrag = { change, _ ->
                                    if (!active) return@detectDragGestures
                                    change.consume()
                                    val newAngleDeg = Math.toDegrees(
                                        atan2(
                                            (change.position.y - center.y).toDouble(),
                                            (change.position.x - center.x).toDouble(),
                                        ),
                                    ).toFloat()
                                    var deltaDeg = newAngleDeg - lastAngleDeg
                                    if (deltaDeg > 180f) deltaDeg -= 360f
                                    if (deltaDeg < -180f) deltaDeg += 360f
                                    lastAngleDeg = newAngleDeg

                                    // 1 full 360° clockwise turn = 1 hour (3,600s)
                                    accumulatedSec = (accumulatedSec + (deltaDeg / 360f) * 3600f)
                                        .coerceIn(0f, MAX_FOCUS_SECONDS.toFloat())
                                    dragDisplaySeconds = accumulatedSec

                                    val snappedMin = (accumulatedSec / 60f).roundToInt().toLong()
                                        .coerceIn(0L, MAX_FOCUS_SECONDS / 60L)
                                    if (snappedMin != lastEmittedMin) {
                                        val newHour = snappedMin / 60L
                                        if (newHour != lastEmittedHour && lastEmittedHour >= 0L) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } else {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastEmittedMin = snappedMin
                                        lastEmittedHour = newHour
                                        currentCallbackRef(snappedMin * 60L)
                                    }
                                },
                                onDragEnd = {
                                    if (active) {
                                        active = false
                                        isDragging = false
                                        currentDraggingRef(false)
                                    }
                                },
                                onDragCancel = {
                                    if (active) {
                                        active = false
                                        isDragging = false
                                        currentDraggingRef(false)
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = (minOf(size.width, size.height) / 2f) - 18.dp.toPx()
                val arcSize = Size(radius * 2f, radius * 2f)
                val topLeft = Offset(center.x - radius, center.y - radius)

                // Soft multi-hour halo ring when dial has wrapped past 1+ full hours
                if (isInteractive && fullHours > 0) {
                    val haloAlpha = (0.14f + (fullHours / 24f) * 0.22f) * setupVisibility
                    drawCircle(
                        color = inkColor.copy(alpha = haloAlpha),
                        radius = radius + 9.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }

                // Hairline base circular track
                drawCircle(
                    color = inkColor.copy(alpha = if (isRunning) 0.14f else 0.18f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Delicate 12-interval clock tick marks (dissolve smoothly while running)
                if (setupVisibility > 0.01f) {
                    for (i in 0 until 60) {
                        val isMajor = i % 15 == 0
                        val isMedium = i % 5 == 0
                        if (!isMedium) continue
                        val angleRad = Math.toRadians((i * 6f - 90f).toDouble())
                        val innerOffset = if (isMajor) 12.dp.toPx() else 7.dp.toPx()
                        val startR = radius - innerOffset
                        val endR = radius - 3.dp.toPx()
                        drawLine(
                            color = inkColor.copy(
                                alpha = (if (isMajor) 0.34f else 0.18f) * setupVisibility,
                            ),
                            start = Offset(
                                center.x + (startR * cos(angleRad)).toFloat(),
                                center.y + (startR * sin(angleRad)).toFloat(),
                            ),
                            end = Offset(
                                center.x + (endR * cos(angleRad)).toFloat(),
                                center.y + (endR * sin(angleRad)).toFloat(),
                            ),
                            strokeWidth = (if (isMajor) 1.6.dp else 1.dp).toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Active progress / selected-loop arc
                if (sweepDegrees > 0.5f) {
                    drawArc(
                        color = inkColor.copy(alpha = activeTrackAlpha),
                        startAngle = -90f,
                        sweepAngle = sweepDegrees,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
                    )
                }

                // Smooth drag thumb handle (fades away completely during active running session)
                if (setupVisibility > 0.01f) {
                    val thumbAngleRad = Math.toRadians((sweepDegrees - 90f).toDouble())
                    val thumbCenter = Offset(
                        center.x + (radius * cos(thumbAngleRad)).toFloat(),
                        center.y + (radius * sin(thumbAngleRad)).toFloat(),
                    )
                    // Soft glow behind thumb while dragging
                    if (isDragging) {
                        drawCircle(
                            color = inkColor.copy(alpha = 0.22f * setupVisibility),
                            radius = 18.dp.toPx(),
                            center = thumbCenter,
                        )
                    }
                    // Outer ring shadow/rim
                    drawCircle(
                        color = knobColor.copy(alpha = setupVisibility),
                        radius = (if (isDragging) 11.dp else 9.dp).toPx(),
                        center = thumbCenter,
                    )
                    drawCircle(
                        color = inkColor.copy(alpha = 0.85f * setupVisibility),
                        radius = (if (isDragging) 11.dp else 9.dp).toPx(),
                        center = thumbCenter,
                        style = Stroke(width = 1.6.dp.toPx()),
                    )
                }
            }

            // Centered tappable digits slot
            centerContent()
        }
    }
}
