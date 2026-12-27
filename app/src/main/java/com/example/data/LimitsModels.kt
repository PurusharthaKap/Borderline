package com.example.data

import java.util.Calendar
import java.util.Locale

/**
 * Day-of-week bitmask using Monday = bit 0 .. Sunday = bit 6.
 */
object DaysMask {
    const val MON = 1 shl 0
    const val TUE = 1 shl 1
    const val WED = 1 shl 2
    const val THU = 1 shl 3
    const val FRI = 1 shl 4
    const val SAT = 1 shl 5
    const val SUN = 1 shl 6

    const val WEEKDAYS = MON or TUE or WED or THU or FRI
    const val WEEKENDS = SAT or SUN
    const val EVERY_DAY = WEEKDAYS or WEEKENDS

    val orderedLabels: List<Pair<Int, String>> = listOf(
        MON to "M",
        TUE to "T",
        WED to "W",
        THU to "T",
        FRI to "F",
        SAT to "S",
        SUN to "S",
    )

    private val shortNames = mapOf(
        MON to "Mon",
        TUE to "Tue",
        WED to "Wed",
        THU to "Thu",
        FRI to "Fri",
        SAT to "Sat",
        SUN to "Sun",
    )

    fun bitForCalendarDay(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> MON
        Calendar.TUESDAY -> TUE
        Calendar.WEDNESDAY -> WED
        Calendar.THURSDAY -> THU
        Calendar.FRIDAY -> FRI
        Calendar.SATURDAY -> SAT
        Calendar.SUNDAY -> SUN
        else -> MON
    }

    fun includesToday(daysMask: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val effective = if (daysMask == 0) EVERY_DAY else daysMask
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayBit = bitForCalendarDay(cal.get(Calendar.DAY_OF_WEEK))
        return (effective and todayBit) != 0
    }

    fun includesYesterday(daysMask: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val effective = if (daysMask == 0) EVERY_DAY else daysMask
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayBit = bitForCalendarDay(cal.get(Calendar.DAY_OF_WEEK))
        return (effective and yesterdayBit) != 0
    }

    fun formatSummary(daysMask: Int): String {
        val effective = if (daysMask == 0) EVERY_DAY else daysMask
        return when (effective) {
            EVERY_DAY -> "Every day"
            WEEKDAYS -> "Weekdays"
            WEEKENDS -> "Weekends"
            else -> orderedLabels
                .filter { (bit, _) -> (effective and bit) != 0 }
                .joinToString(", ") { (bit, _) -> shortNames[bit].orEmpty() }
                .ifBlank { "Every day" }
        }
    }
}

fun encodePackageList(packages: List<String>): String =
    packages.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(",")

fun decodePackageList(raw: String): List<String> =
    raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

fun formatTimeOfDay(totalMinutes: Int): String {
    val safe = ((totalMinutes % 1440) + 1440) % 1440
    val hour24 = safe / 60
    val min = safe % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }
    return if (min == 0) "$hour12 $suffix" else String.format(Locale.US, "%d:%02d %s", hour12, min, suffix)
}

fun formatTimeRange(startMinutes: Int, endMinutes: Int): String =
    "${formatTimeOfDay(startMinutes)} – ${formatTimeOfDay(endMinutes)}"

/**
 * Checks whether a schedule is active at [nowMs], supporting overnight windows (e.g. 22:00 – 07:00).
 */
fun isScheduleActiveNow(
    enabled: Boolean,
    startMinutes: Int,
    endMinutes: Int,
    daysMask: Int,
    nowMs: Long = System.currentTimeMillis(),
): Boolean {
    if (!enabled) return false
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val start = ((startMinutes % 1440) + 1440) % 1440
    val end = ((endMinutes % 1440) + 1440) % 1440

    return if (start == end) {
        // Full 24h window on matching days
        DaysMask.includesToday(daysMask, nowMs)
    } else if (start < end) {
        // Same-day window (e.g. 09:00 – 17:00)
        DaysMask.includesToday(daysMask, nowMs) && currentMinute in start until end
    } else {
        // Overnight window (e.g. 22:00 – 07:00)
        (DaysMask.includesToday(daysMask, nowMs) && currentMinute >= start) ||
            (DaysMask.includesYesterday(daysMask, nowMs) && currentMinute < end)
    }
}

/**
 * Preset schedule templates for quick creation (no preloaded DB rows).
 */
data class ScheduleTemplate(
    val key: String,
    val name: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val daysMask: Int,
)

val SCHEDULE_TEMPLATES = listOf(
    ScheduleTemplate("morning", "Mornings", 6 * 60 + 30, 9 * 60, DaysMask.EVERY_DAY),
    ScheduleTemplate("work", "Work", 9 * 60, 17 * 60, DaysMask.WEEKDAYS),
    ScheduleTemplate("wind_down", "Winding down", 22 * 60, 7 * 60, DaysMask.EVERY_DAY),
)
