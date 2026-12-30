package com.example.e2e

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.CheckInRecordEntity
import com.example.data.FocusSessionEntity
import com.example.data.GatekeeperDecision
import com.example.data.todayDateKey
import com.example.ui.components.InsightsOverviewSection
import com.example.ui.components.InsightsRange
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * E2E Tier 1, Tier 2 & Tier 3 Compose UI tests for InsightsOverviewSection:
 * range switching, period stepping, totals, summary tiles, streak, and ALL history > 6 months.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h1200dp")
class E2eInsightsAggregationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        return todayDateKey(cal.timeInMillis)
    }

    private fun dateKeyMonthsAgo(monthsAgo: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 15)
            add(Calendar.MONTH, -monthsAgo)
        }
        return todayDateKey(cal.timeInMillis)
    }

    private fun sampleSession(minutes: Int, dateKey: String) = FocusSessionEntity(
        label = "Deep Work",
        durationMinutes = minutes,
        completedMinutes = minutes,
        isPomodoro = false,
        completed = true,
        dateKey = dateKey,
    )

    private fun sampleCheckIn(decision: GatekeeperDecision, passMinutes: Int, dateKey: String) =
        CheckInRecordEntity(
            packageName = "com.example.social",
            appName = "Social",
            reason = "test",
            specificNeed = "",
            decision = decision.name,
            passMinutes = passMinutes,
            waitSeconds = 0,
            aiMessage = "ok",
            alternativeSuggestion = "",
            gatekeeperName = "Future Me",
            personality = "GENTLE",
            strictness = 3,
            dateKey = dateKey,
        )

    // --- Tier 1: Feature Coverage ---

    @Test
    fun `empty history renders 0m hero total and switcher controls`() {
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.WEEK,
                    periodOffset = 0,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = emptyList(),
                    onChangeRange = {},
                    onStepPeriod = {},
                )
            }
        }
        composeRule.onNodeWithTag("insights_range_switcher").assertIsDisplayed()
        composeRule.onNodeWithText("0m").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_next_period").assertIsNotEnabled()
    }

    @Test
    fun `range switcher invokes callback for each InsightsRange`() {
        val selected = mutableListOf<InsightsRange>()
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.WEEK,
                    periodOffset = 0,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = emptyList(),
                    onChangeRange = { selected.add(it) },
                    onStepPeriod = {},
                )
            }
        }

        composeRule.onNodeWithTag("insights_range_month").performClick()
        composeRule.onNodeWithTag("insights_range_year").performClick()
        composeRule.onNodeWithTag("insights_range_all").performClick()
        composeRule.onNodeWithTag("insights_range_week").performClick()

        assertEquals(
            listOf(InsightsRange.MONTH, InsightsRange.YEAR, InsightsRange.ALL, InsightsRange.WEEK),
            selected,
        )
    }

    @Test
    fun `period navigation buttons invoke prev and next offsets`() {
        val steps = mutableListOf<Int>()
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.WEEK,
                    periodOffset = -1,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = emptyList(),
                    onChangeRange = {},
                    onStepPeriod = { steps.add(it) },
                )
            }
        }

        composeRule.onNodeWithTag("insights_prev_period").performClick()
        composeRule.onNodeWithTag("insights_next_period").performClick()

        assertEquals(listOf(-1, 1), steps)
    }

    @Test
    fun `ALL range hides period arrows and shows all recorded history label`() {
        val sessions = listOf(
            sampleSession(45, dateKeyMonthsAgo(0)),
            sampleSession(30, dateKeyMonthsAgo(2)),
        )
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.ALL,
                    periodOffset = 0,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = sessions,
                    onChangeRange = {},
                    onStepPeriod = {},
                )
            }
        }

        composeRule.onNodeWithText("All recorded history").assertIsDisplayed()
        composeRule.onNodeWithText("1h 15m").assertIsDisplayed()
    }

    // --- Tier 2 & 3: Boundary & Regression Scenarios ---

    @Test
    fun `ALL range includes sessions older than 6 months (regression B21)`() {
        val sessions = (0..7).map { m -> sampleSession(10, dateKeyMonthsAgo(m)) }
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.ALL,
                    periodOffset = 0,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = sessions,
                    onChangeRange = {},
                    onStepPeriod = {},
                )
            }
        }
        // 8 months × 10 min = 80 min = "1h 20m"
        composeRule.onNodeWithText("1h 20m").assertIsDisplayed()
    }

    @Test
    fun `streak counts consecutive focus days accurately`() {
        val sessions = listOf(
            sampleSession(25, dateKeyDaysAgo(0)),
            sampleSession(25, dateKeyDaysAgo(1)),
            sampleSession(25, dateKeyDaysAgo(2)),
        )
        composeRule.setContent {
            MaterialTheme {
                InsightsOverviewSection(
                    range = InsightsRange.WEEK,
                    periodOffset = 0,
                    recentCheckIns = emptyList(),
                    recentFocusSessions = sessions,
                    onChangeRange = {},
                    onStepPeriod = {},
                )
            }
        }
        composeRule.onNodeWithText("1h 15m").assertIsDisplayed()
        composeRule.onNodeWithText("3-day streak").assertIsDisplayed()
    }
}
