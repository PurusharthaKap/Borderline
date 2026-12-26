package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GatekeeperPersonality(
    val displayName: String,
    val subtitle: String,
    val sampleQuote: String,
    val promptGuidance: String,
) {
    GENTLE(
        displayName = "Gentle",
        subtitle = "Warm and calm",
        sampleQuote = "Take one breath. What do you need here?",
        promptGuidance = "Be warm, empathetic, calm, and supportive. Never scold or shame. Gently reflect the user's real goal back to them."
    ),
    BLUNT(
        displayName = "Blunt",
        subtitle = "Direct and honest",
        sampleQuote = "Worth the detour right now?",
        promptGuidance = "Be concise, direct, honest, and grounded. Skip filler and sugarcoating without being cruel. Cut straight to whether this aligns with their intention."
    ),
    PLAYFUL(
        displayName = "Playful",
        subtitle = "Light and encouraging",
        sampleQuote = "Quick mission or rabbit hole?",
        promptGuidance = "Be upbeat, light, warm, and playfully encouraging. Use subtle humor to break automatic muscle memory without mocking the user."
    ),
    WITTY(
        displayName = "Witty",
        subtitle = "Sharp and clever",
        sampleQuote = "Another 'five-minute' check?",
        promptGuidance = "Be clever, dryly observant, and crisp. Offer a memorable, lightly ironic observation that snaps the user out of autopilot while staying helpful."
    );

    companion object {
        fun fromName(value: String?): GatekeeperPersonality =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GENTLE
    }
}

enum class GatekeeperDecision(val label: String) {
    PASS("Pass granted"),
    WAIT("Wait"),
    HOLD("On hold");

    companion object {
        fun fromName(value: String?): GatekeeperDecision =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WAIT
    }
}

enum class EmergencyDuration(val minutes: Int, val label: String, val caption: String) {
    THIRTY_MIN(30, "30 min", "Short pause"),
    ONE_HOUR(60, "1 hour", "Handle what matters"),
    TWENTY_FOUR_HOURS(24 * 60, "24 hours", "Full day");
}

enum class FocusSkyMode(val label: String, val subtitle: String) {
    SESSION_PROGRESS("Session timer", "Sunrise at start, sunset near end"),
    DEVICE_CLOCK("Device clock", "Follows real time of day");

    companion object {
        fun fromName(value: String?): FocusSkyMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SESSION_PROGRESS
    }
}

fun strictnessLabel(level: Int): String = when (level.coerceIn(1, 5)) {
    1 -> "Lenient"
    2 -> "Easy"
    3 -> "Balanced"
    4 -> "Guarded"
    else -> "Firm"
}

fun strictnessDescription(level: Int): String = when (level.coerceIn(1, 5)) {
    1 -> "Grants passes easily."
    2 -> "Light nudge before opening."
    3 -> "Short passes for clear reasons, brief waits for vague urges."
    4 -> "Pushes back on boredom scrolling."
    else -> "Only purposeful tasks pass."
}

data class GatekeeperPreferences(
    val gatekeeperName: String = "Future Me",
    val personality: GatekeeperPersonality = GatekeeperPersonality.GENTLE,
    val strictness: Int = 3,
    val emergencyExpiresAtMs: Long = 0L,
    val emergencyDurationLabel: String = "",
    val activePassPackage: String = "",
    val activePassAppName: String = "",
    val activePassExpiresAtMs: Long = 0L,
    val activePassTotalMinutes: Int = 0,
    val shareAppLimitContext: Boolean = true,
    val protectionEnabled: Boolean = false,
    val focusBlockActive: Boolean = false,
    val focusEndsAtMs: Long = 0L,
    val focusSkyMode: FocusSkyMode = FocusSkyMode.SESSION_PROGRESS,
) {
    fun isEmergencyActive(nowMs: Long): Boolean = emergencyExpiresAtMs > nowMs
    fun isPassActive(nowMs: Long): Boolean = activePassExpiresAtMs > nowMs && activePassAppName.isNotBlank()
    fun isPassActiveFor(packageName: String, nowMs: Long): Boolean =
        activePassExpiresAtMs > nowMs && activePassPackage == packageName
    fun isFocusBlockActive(nowMs: Long): Boolean = focusBlockActive && focusEndsAtMs > nowMs
}

data class GatekeeperAiResult(
    val decision: GatekeeperDecision,
    val message: String,
    val passMinutes: Int,
    val waitSeconds: Int,
    val alternativeSuggestion: String,
    val followUpQuestion: String,
)

data class InstalledAppInfo(
    val packageName: String,
    val displayName: String,
    val monogram: String,
    val accentHex: Long,
)

val LIMIT_PRESETS_MINUTES = listOf(15, 30, 45, 60, 90, 120, 180)

fun buildMonogram(name: String): String {
    val clean = name.trim()
    if (clean.isBlank()) return "AP"
    return clean.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { clean.take(2).uppercase() }
        .take(2)
}

fun formatMinutesCompact(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun formatDurationLong(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 && m > 0 -> "$h hr $m min"
        h == 1 -> "1 hour"
        h > 1 -> "$h hours"
        else -> "$m min"
    }
}

fun formatClock(remainingSeconds: Long): String {
    val safe = remainingSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date(nowMs))
}
