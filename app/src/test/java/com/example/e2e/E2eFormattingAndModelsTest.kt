package com.example.e2e

import com.example.data.EmergencyDuration
import com.example.data.FocusSkyMode
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPersonality
import com.example.data.GatekeeperPreferences
import com.example.data.LIMIT_PRESETS_MINUTES
import com.example.data.buildMonogram
import com.example.data.formatClock
import com.example.data.formatDurationLong
import com.example.data.formatMinutesCompact
import com.example.data.strictnessDescription
import com.example.data.strictnessLabel
import com.example.data.todayDateKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * E2E Tier 1 & Tier 2 coverage for core models, formatting helpers,
 * preference window predicates, and date-key rollover.
 */
class E2eFormattingAndModelsTest {

    // --- Tier 1: Feature Coverage ---

    @Test
    fun `formatClock formats seconds, minutes, and hours accurately`() {
        assertEquals("00:00", formatClock(0L))
        assertEquals("00:09", formatClock(9L))
        assertEquals("01:00", formatClock(60L))
        assertEquals("25:00", formatClock(25 * 60L))
        assertEquals("59:59", formatClock(59 * 60L + 59L))
        assertEquals("1:00:00", formatClock(3600L))
        assertEquals("2:05:09", formatClock(2 * 3600L + 5 * 60L + 9L))
    }

    @Test
    fun `formatMinutesCompact formats compact hour and minute strings`() {
        assertEquals("0m", formatMinutesCompact(0))
        assertEquals("15m", formatMinutesCompact(15))
        assertEquals("45m", formatMinutesCompact(45))
        assertEquals("1h", formatMinutesCompact(60))
        assertEquals("1h 30m", formatMinutesCompact(90))
        assertEquals("2h", formatMinutesCompact(120))
        assertEquals("3h 5m", formatMinutesCompact(185))
    }

    @Test
    fun `formatDurationLong formats human-readable duration strings`() {
        assertEquals("0 min", formatDurationLong(0))
        assertEquals("1 min", formatDurationLong(1))
        assertEquals("25 min", formatDurationLong(25))
        assertEquals("1 hour", formatDurationLong(60))
        assertEquals("1 hr 30 min", formatDurationLong(90))
        assertEquals("2 hours", formatDurationLong(120))
        assertEquals("2 hr 15 min", formatDurationLong(135))
    }

    @Test
    fun `buildMonogram extracts up to two uppercase initials`() {
        assertEquals("Y", buildMonogram("YouTube"))
        assertEquals("FM", buildMonogram("Future Me"))
        assertEquals("IG", buildMonogram("Instagram Gram"))
        assertEquals("AP", buildMonogram(""))
        assertEquals("AP", buildMonogram("   "))
    }

    @Test
    fun `enum fromName resolves case-insensitively with safe defaults`() {
        assertEquals(GatekeeperPersonality.BLUNT, GatekeeperPersonality.fromName("blunt"))
        assertEquals(GatekeeperPersonality.WITTY, GatekeeperPersonality.fromName("WITTY"))
        assertEquals(GatekeeperPersonality.GENTLE, GatekeeperPersonality.fromName("unknown"))
        assertEquals(GatekeeperPersonality.GENTLE, GatekeeperPersonality.fromName(null))

        assertEquals(GatekeeperDecision.PASS, GatekeeperDecision.fromName("pass"))
        assertEquals(GatekeeperDecision.HOLD, GatekeeperDecision.fromName("HOLD"))
        assertEquals(GatekeeperDecision.WAIT, GatekeeperDecision.fromName("invalid"))
        assertEquals(GatekeeperDecision.WAIT, GatekeeperDecision.fromName(null))

        assertEquals(FocusSkyMode.DEVICE_CLOCK, FocusSkyMode.fromName("device_clock"))
        assertEquals(FocusSkyMode.SESSION_PROGRESS, FocusSkyMode.fromName("missing"))
        assertEquals(FocusSkyMode.SESSION_PROGRESS, FocusSkyMode.fromName(null))
    }

    @Test
    fun `strictness labels and descriptions cover levels 1 through 5`() {
        val expectedLabels = mapOf(
            1 to "Lenient",
            2 to "Easy",
            3 to "Balanced",
            4 to "Guarded",
            5 to "Firm",
        )
        expectedLabels.forEach { (level, label) ->
            assertEquals(label, strictnessLabel(level))
            assertTrue("Description for level $level must be non-blank", strictnessDescription(level).isNotBlank())
        }
    }

    @Test
    fun `emergency durations and limit presets contain expected values`() {
        assertEquals(listOf(30, 60, 1440), EmergencyDuration.entries.map { it.minutes })
        assertEquals(listOf(15, 30, 45, 60, 90, 120, 180), LIMIT_PRESETS_MINUTES)
    }

    // --- Tier 2: Boundary & Corner Cases ---

    @Test
    fun `formatClock clamps negative seconds to zero and handles 24h+`() {
        assertEquals("00:00", formatClock(-1L))
        assertEquals("00:00", formatClock(-9999L))
        assertEquals("24:00:00", formatClock(24 * 3600L))
        assertEquals("100:00:00", formatClock(100 * 3600L))
    }

    @Test
    fun `formatMinutesCompact clamps negative values to 0m`() {
        assertEquals("0m", formatMinutesCompact(-1))
        assertEquals("0m", formatMinutesCompact(-120))
    }

    @Test
    fun `strictnessLabel and strictnessDescription clamp out-of-range levels`() {
        assertEquals("Lenient", strictnessLabel(-5))
        assertEquals("Lenient", strictnessLabel(0))
        assertEquals("Firm", strictnessLabel(6))
        assertEquals("Firm", strictnessLabel(99))
        assertEquals(strictnessDescription(1), strictnessDescription(0))
        assertEquals(strictnessDescription(5), strictnessDescription(42))
    }

    @Test
    fun `buildMonogram handles whitespace, special chars, and multi-word names`() {
        assertEquals("AS", buildMonogram("  App   Store  "))
        assertEquals("AB", buildMonogram("Alpha Beta Gamma Delta"))
        assertEquals("12", buildMonogram("1 2 3"))
        assertEquals("!", buildMonogram("!"))
    }

    @Test
    fun `GatekeeperPreferences predicates obey exact millisecond boundaries`() {
        val now = 1_700_000_000_000L
        val prefs = GatekeeperPreferences(
            emergencyExpiresAtMs = now + 1000L,
            activePassPackage = "com.example.social",
            activePassAppName = "Social",
            activePassExpiresAtMs = now + 5000L,
            focusBlockActive = true,
            focusEndsAtMs = now + 10_000L,
        )

        // Emergency pass boundary
        assertTrue(prefs.isEmergencyActive(now))
        assertTrue(prefs.isEmergencyActive(now + 999L))
        assertFalse(prefs.isEmergencyActive(now + 1000L))
        assertFalse(prefs.isEmergencyActive(now + 2000L))

        // Active app pass boundary & package scoping
        assertTrue(prefs.isPassActive(now))
        assertTrue(prefs.isPassActiveFor("com.example.social", now + 4999L))
        assertFalse(prefs.isPassActiveFor("com.example.social", now + 5000L))
        assertFalse(prefs.isPassActiveFor("com.other.app", now))

        // Blank appName makes isPassActive return false even before expiry
        val blankNamePrefs = prefs.copy(activePassAppName = "")
        assertFalse(blankNamePrefs.isPassActive(now))

        // Focus block boundary requires both flag AND future expiry
        assertTrue(prefs.isFocusBlockActive(now))
        assertTrue(prefs.isFocusBlockActive(now + 9999L))
        assertFalse(prefs.isFocusBlockActive(now + 10_000L))
        assertFalse(prefs.copy(focusBlockActive = false).isFocusBlockActive(now))
    }

    @Test
    fun `todayDateKey rolls over accurately at midnight and year boundary`() {
        val dec31Late = Calendar.getInstance().apply {
            set(2025, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        val jan1Early = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("2025-12-31", todayDateKey(dec31Late))
        assertEquals("2026-01-01", todayDateKey(jan1Early))
    }
}
