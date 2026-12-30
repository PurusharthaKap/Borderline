package com.example.e2e

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DaysMask
import com.example.data.InstalledAppInfo
import com.example.data.SCHEDULE_TEMPLATES
import com.example.data.ScheduleEntity
import com.example.data.ThresholdDatabase
import com.example.data.ThresholdLocalRepository
import com.example.data.decodePackageList
import com.example.data.encodePackageList
import com.example.data.formatTimeOfDay
import com.example.data.formatTimeRange
import com.example.data.isScheduleActiveNow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * E2E Tier 1, Tier 2 & Tier 3 coverage for DaysMask, schedule time windows,
 * package list encoding, LimitGroup persistence, and regressions for B1 and B15.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class E2eLimitsAndSchedulesTest {

    private lateinit var db: ThresholdDatabase
    private lateinit var repo: ThresholdLocalRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ThresholdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ThresholdLocalRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun timestampFor(dayOfWeek: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 5, hour, minute, 0) // 2026-01-05 is Monday
            set(Calendar.MILLISECOND, 0)
            while (get(Calendar.DAY_OF_WEEK) != dayOfWeek) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    // --- Tier 1: Feature Coverage ---

    @Test
    fun `DaysMask formatSummary produces expected human labels`() {
        assertEquals("Every day", DaysMask.formatSummary(DaysMask.EVERY_DAY))
        assertEquals("Every day", DaysMask.formatSummary(0))
        assertEquals("Weekdays", DaysMask.formatSummary(DaysMask.WEEKDAYS))
        assertEquals("Weekends", DaysMask.formatSummary(DaysMask.WEEKENDS))
        assertEquals("Mon, Wed, Fri", DaysMask.formatSummary(DaysMask.MON or DaysMask.WED or DaysMask.FRI))
        assertEquals("Sun", DaysMask.formatSummary(DaysMask.SUN))
    }

    @Test
    fun `DaysMask includesToday and includesYesterday match calendar days`() {
        val mondayNoon = timestampFor(Calendar.MONDAY, 12, 0)
        val sundayNoon = timestampFor(Calendar.SUNDAY, 12, 0)

        assertTrue(DaysMask.includesToday(DaysMask.MON, mondayNoon))
        assertFalse(DaysMask.includesToday(DaysMask.TUE, mondayNoon))
        assertTrue(DaysMask.includesYesterday(DaysMask.SUN, mondayNoon))
        assertFalse(DaysMask.includesYesterday(DaysMask.SAT, mondayNoon))

        assertTrue(DaysMask.includesToday(DaysMask.WEEKENDS, sundayNoon))
        assertTrue(DaysMask.includesYesterday(DaysMask.SAT, sundayNoon))
    }

    @Test
    fun `encodePackageList and decodePackageList round-trip cleanly`() {
        val raw = listOf("com.a", " com.b ", "", "   ", "com.a", "com.c")
        val encoded = encodePackageList(raw)
        assertEquals("com.a,com.b,com.c", encoded)
        assertEquals(listOf("com.a", "com.b", "com.c"), decodePackageList(encoded))
    }

    @Test
    fun `formatTimeOfDay and formatTimeRange format 12h clock ranges`() {
        assertEquals("12 AM", formatTimeOfDay(0))
        assertEquals("9 AM", formatTimeOfDay(9 * 60))
        assertEquals("12 PM", formatTimeOfDay(12 * 60))
        assertEquals("10:30 PM", formatTimeOfDay(22 * 60 + 30))
        assertEquals("9 AM – 5 PM", formatTimeRange(9 * 60, 17 * 60))
        assertEquals("10 PM – 7 AM", formatTimeRange(22 * 60, 7 * 60))
    }

    @Test
    fun `saveLimitGroup persists multi-app shared pool and single-app limits`() = runTest {
        val ig = InstalledAppInfo("com.instagram.android", "Instagram", "I", 0xFFD96F56)
        val tt = InstalledAppInfo("com.zhiliaoapp.musically", "TikTok", "TT", 0xFF1F5E58)

        repo.saveLimitGroup(
            label = "Social Pool",
            selectedApps = listOf(ig, tt),
            limitMinutes = 45,
            isShared = true,
            daysMask = DaysMask.WEEKDAYS,
            isEnabled = true,
        )

        val groups = repo.limitGroups.first()
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals("Social Pool", group.label)
        assertEquals(45, group.limitMinutes)
        assertTrue(group.isShared)
        assertEquals(DaysMask.WEEKDAYS, group.daysMask)
        assertEquals(listOf("com.instagram.android", "com.zhiliaoapp.musically"), group.packages())
    }

    @Test
    fun `saveSchedule persists schedule templates and retrieves packages`() = runTest {
        val windDown = SCHEDULE_TEMPLATES.first { it.key == "wind_down" }
        val yt = InstalledAppInfo("com.google.android.youtube", "YouTube", "Y", 0xFFD96F56)

        repo.saveSchedule(
            name = windDown.name,
            startMinutes = windDown.startMinutes,
            endMinutes = windDown.endMinutes,
            daysMask = windDown.daysMask,
            selectedApps = listOf(yt),
            isEnabled = true,
            templateKey = windDown.key,
        )

        val saved = repo.schedules.first().single()
        assertEquals("Winding down", saved.name)
        assertEquals(22 * 60, saved.startMinutes)
        assertEquals(7 * 60, saved.endMinutes)
        assertEquals(listOf("com.google.android.youtube"), saved.packages())
    }

    // --- Tier 2: Boundary & Corner Cases ---

    @Test
    fun `isScheduleActiveNow respects same-day window exclusive end minute`() {
        val start = 9 * 60
        val end = 17 * 60
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.MONDAY, 8, 59)))
        assertTrue(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.MONDAY, 9, 0)))
        assertTrue(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.MONDAY, 16, 59)))
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.MONDAY, 17, 0)))
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.SATURDAY, 12, 0)))
    }

    @Test
    fun `isScheduleActiveNow handles overnight window crossing midnight and day mask`() {
        val start = 22 * 60
        val end = 7 * 60
        // Weekday overnight (Mon-Fri 22:00 - 07:00)
        // Friday 23:30 -> active (started Friday)
        assertTrue(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.FRIDAY, 23, 30)))
        // Saturday 06:59 -> active (yesterday was Friday)
        assertTrue(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.SATURDAY, 6, 59)))
        // Saturday 07:00 -> inactive
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.SATURDAY, 7, 0)))
        // Saturday 23:30 -> inactive (Saturday not in WEEKDAYS)
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.SATURDAY, 23, 30)))
        // Monday 06:30 -> inactive (yesterday was Sunday, not in WEEKDAYS)
        assertFalse(isScheduleActiveNow(true, start, end, DaysMask.WEEKDAYS, timestampFor(Calendar.MONDAY, 6, 30)))
    }

    @Test
    fun `isScheduleActiveNow treats start equal to end as full 24h window`() {
        val t = 12 * 60
        assertTrue(isScheduleActiveNow(true, t, t, DaysMask.WEEKDAYS, timestampFor(Calendar.WEDNESDAY, 0, 0)))
        assertTrue(isScheduleActiveNow(true, t, t, DaysMask.WEEKDAYS, timestampFor(Calendar.WEDNESDAY, 12, 0)))
        assertTrue(isScheduleActiveNow(true, t, t, DaysMask.WEEKDAYS, timestampFor(Calendar.WEDNESDAY, 23, 59)))
        assertFalse(isScheduleActiveNow(true, t, t, DaysMask.WEEKDAYS, timestampFor(Calendar.SUNDAY, 12, 0)))
    }

    @Test
    fun `isScheduleActiveNow returns false when disabled regardless of time`() {
        assertFalse(isScheduleActiveNow(false, 0, 0, DaysMask.EVERY_DAY, timestampFor(Calendar.MONDAY, 12, 0)))
    }

    @Test
    fun `formatTimeOfDay wraps negative and over-1440 minute inputs safely`() {
        assertEquals("12 AM", formatTimeOfDay(1440))
        assertEquals("11:59 PM", formatTimeOfDay(-1))
        assertEquals("1 AM", formatTimeOfDay(1500))
    }

    @Test
    fun `saveLimitGroup sanitizes limitMinutes boundaries (B15)`() = runTest {
        val app = InstalledAppInfo("com.test.boundary", "Boundary", "B", 0xFF1F5E58)

        // Negative becomes 0 (Always ask)
        repo.saveLimitGroup(label = "Neg", selectedApps = listOf(app), limitMinutes = -10, isShared = false, daysMask = DaysMask.EVERY_DAY)
        assertEquals(0, repo.limitGroups.first().last().limitMinutes)

        // Zero stays 0 (Always ask)
        repo.saveLimitGroup(label = "Zero", selectedApps = listOf(app), limitMinutes = 0, isShared = false, daysMask = DaysMask.EVERY_DAY)
        assertEquals(0, repo.limitGroups.first().last().limitMinutes)

        // Over 360 clamps to 360
        repo.saveLimitGroup(label = "Over", selectedApps = listOf(app), limitMinutes = 999, isShared = false, daysMask = DaysMask.EVERY_DAY)
        assertEquals(360, repo.limitGroups.first().last().limitMinutes)
    }

    @Test
    fun `saveLimitGroup ignores empty selectedApps and forces single-app isShared to false`() = runTest {
        repo.saveLimitGroup(label = "Empty", selectedApps = emptyList(), limitMinutes = 30, isShared = true, daysMask = DaysMask.EVERY_DAY)
        assertTrue(repo.limitGroups.first().isEmpty())

        val single = InstalledAppInfo("com.single.app", "Single", "S", 0xFF1F5E58)
        repo.saveLimitGroup(label = "Single", selectedApps = listOf(single), limitMinutes = 30, isShared = true, daysMask = DaysMask.EVERY_DAY)
        assertFalse(repo.limitGroups.first().single().isShared)
    }

    // --- Tier 3: Cross-Feature Regression Tests (B1) ---

    @Test
    fun `disabling a limit group removes app from guarded snapshot (regression B1)`() = runTest {
        val app = InstalledAppInfo("com.social.demo", "SocialDemo", "SD", 0xFF1F5E58)
        repo.saveLimitGroup(
            label = "Social",
            selectedApps = listOf(app),
            limitMinutes = 30,
            isShared = false,
            daysMask = DaysMask.EVERY_DAY,
            isEnabled = true,
        )
        val groupId = repo.limitGroups.first().single().id

        // Disable the only limit group referencing com.social.demo
        repo.setLimitGroupEnabled(groupId, false)

        // Enabled groups must be empty AND guarded snapshot must not leave the app silently blocked
        assertTrue(repo.getEnabledLimitGroupsSnapshot().isEmpty())
        val stillGuarded = repo.getGuardedAppsSnapshot().any { it.packageName == app.packageName }
        assertFalse("Disabled limit group must not leave app guarded/blocked (B1)", stillGuarded)
    }

    @Test
    fun `deleting a limit group removes app from guarded snapshot (regression B1)`() = runTest {
        val app = InstalledAppInfo("com.video.demo", "VideoDemo", "VD", 0xFF1F5E58)
        repo.saveLimitGroup(
            label = "Video",
            selectedApps = listOf(app),
            limitMinutes = 20,
            isShared = false,
            daysMask = DaysMask.EVERY_DAY,
            isEnabled = true,
        )
        val groupId = repo.limitGroups.first().single().id

        repo.deleteLimitGroup(groupId)

        assertTrue(repo.limitGroups.first().isEmpty())
        val stillGuarded = repo.getGuardedAppsSnapshot().any { it.packageName == app.packageName }
        assertFalse("Deleted limit group must not leave app guarded/blocked (B1)", stillGuarded)
    }

    @Test
    fun `ScheduleEntity with empty package list represents all guarded apps`() {
        val schedule = ScheduleEntity(
            name = "Deep Work",
            startMinutes = 9 * 60,
            endMinutes = 12 * 60,
            daysMask = DaysMask.WEEKDAYS,
            packageNamesCsv = "",
            isEnabled = true,
        )
        assertTrue(schedule.packages().isEmpty())
    }
}
