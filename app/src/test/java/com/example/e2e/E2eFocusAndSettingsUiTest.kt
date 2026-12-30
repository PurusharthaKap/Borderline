package com.example.e2e

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.data.FocusSkyMode
import com.example.data.GatekeeperPreferences
import com.example.data.GuardedAppEntity
import com.example.ui.FocusPhase
import com.example.ui.FocusUiState
import com.example.ui.GatekeeperChatUiState
import com.example.ui.screens.CheckInScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.GatekeeperScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * E2E Compose UI tests covering key M2 & M4 flows and regressions:
 * FocusScreen phases (PAUSED, RUNNING, BREAK_RUNNING, COMPLETED),
 * GatekeeperScreen custom name population (B6) & 24/7 Protection toggle (B8),
 * and CheckInScreen live reason label update across focus expiry (B16).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class E2eFocusAndSettingsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderFocusScreen(focusState: FocusUiState) {
        composeRule.setContent {
            MaterialTheme {
                FocusScreen(
                    focusState = focusState,
                    skyMode = FocusSkyMode.SESSION_PROGRESS,
                    guardedApps = emptyList(),
                    protectionEnabled = true,
                    nowMs = 1_700_000_000_000L,
                    onSetDurationSeconds = {},
                    onSetSkyMode = {},
                    onTogglePomodoro = {},
                    onStart = {},
                    onEndEarly = {},
                    onStartBreak = {},
                    onReset = {},
                    onOpenApps = {},
                    onOpenGatekeeperSettings = {},
                )
            }
        }
    }

    @Test
    fun `FocusScreen PAUSED phase keeps Resume and Stop controls visible`() {
        renderFocusScreen(
            FocusUiState(
                phase = FocusPhase.PAUSED,
                isPomodoro = true,
                totalSeconds = 25 * 60L,
                remainingSeconds = 15 * 60L,
                pausedFromBreak = false,
                phaseLabel = "Focus \u00B7 1/4",
            ),
        )

        composeRule.onNodeWithTag("focus_resume_button").assertIsDisplayed()
        composeRule.onNodeWithText("Resume").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_stop_button").assertIsDisplayed()
        composeRule.onNodeWithText("Stop").assertIsDisplayed()
    }

    @Test
    fun `FocusScreen RUNNING phase displays Pomodoro round label and Pause button`() {
        renderFocusScreen(
            FocusUiState(
                phase = FocusPhase.RUNNING,
                isPomodoro = true,
                pomodoroRound = 2,
                pomodoroRoundsBeforeLongBreak = 4,
                totalSeconds = 25 * 60L,
                remainingSeconds = 20 * 60L,
                phaseLabel = "Focus \u00B7 2/4",
            ),
        )

        composeRule.onNodeWithTag("focus_phase_pill").assertIsDisplayed()
        composeRule.onNodeWithText("Focus \u00B7 2/4").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_pause_button").assertIsDisplayed()
        composeRule.onNodeWithText("Pause").assertIsDisplayed()
    }

    @Test
    fun `FocusScreen BREAK_RUNNING phase displays break label and Skip break button`() {
        renderFocusScreen(
            FocusUiState(
                phase = FocusPhase.BREAK_RUNNING,
                isPomodoro = true,
                isLongBreak = false,
                totalSeconds = 5 * 60L,
                remainingSeconds = 4 * 60L,
                phaseLabel = "Short break",
            ),
        )

        composeRule.onNodeWithTag("focus_phase_pill").assertIsDisplayed()
        composeRule.onNodeWithText("Short break").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_skip_break_button").assertIsDisplayed()
        composeRule.onNodeWithText("Skip break").assertIsDisplayed()
    }

    @Test
    fun `FocusScreen COMPLETED phase formats 90m as 1h 30m and offers Start long break on round 4 of 4`() {
        renderFocusScreen(
            FocusUiState(
                phase = FocusPhase.COMPLETED,
                isPomodoro = true,
                pomodoroRound = 4,
                pomodoroRoundsBeforeLongBreak = 4,
                completedFocusMinutes = 90,
                completedBreak = false,
                pendingLongBreak = true,
                totalSeconds = 90 * 60L,
                remainingSeconds = 0L,
            ),
        )

        composeRule.onNodeWithText("1h 30m").assertIsDisplayed()
        composeRule.onNodeWithText("90m").assertDoesNotExist()
        composeRule.onNodeWithTag("focus_start_break_button").assertIsDisplayed()
        composeRule.onNodeWithText("Start long break").assertIsDisplayed()
    }

    @Test
    fun `GatekeeperScreen populates saved custom name instead of sticking on Future Me (regression B6)`() {
        var prefs by mutableStateOf(GatekeeperPreferences(gatekeeperName = "Future Me"))
        composeRule.setContent {
            MaterialTheme {
                GatekeeperScreen(
                    preferences = prefs,
                    recentEmergencyLogs = emptyList(),
                    nowMs = 1_700_000_000_000L,
                    onSetName = {},
                    onSetPersonality = {},
                    onSetStrictness = {},
                    onSetShareSingleAppLimit = {},
                    onActivateEmergencyPass = {},
                    onEndEmergencyPass = {},
                    onClearLocalHistory = {},
                )
            }
        }

        // Simulate async DataStore emission updating the saved custom name
        composeRule.runOnIdle {
            prefs = prefs.copy(gatekeeperName = "Atlas")
        }
        composeRule.waitForIdle()

        // Scroll vertical LazyColumn (not the HorizontalPager) to the name input field
        composeRule.onNode(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange,
            ),
        ).performScrollToNode(hasTestTag("gatekeeper_name_input"))
        composeRule.onNodeWithTag("gatekeeper_name_input").assertTextEquals("Atlas")
    }

    @Test
    fun `GatekeeperScreen displays 24_7 Protection toggle (regression B8)`() {
        composeRule.setContent {
            MaterialTheme {
                GatekeeperScreen(
                    preferences = GatekeeperPreferences(protectionEnabled = true),
                    recentEmergencyLogs = emptyList(),
                    nowMs = 1_700_000_000_000L,
                    onSetName = {},
                    onSetPersonality = {},
                    onSetStrictness = {},
                    onSetShareSingleAppLimit = {},
                    onActivateEmergencyPass = {},
                    onEndEmergencyPass = {},
                    onClearLocalHistory = {},
                    hasRequiredPermissions = true,
                    onSetProtectionEnabled = {},
                )
            }
        }

        composeRule.onNodeWithTag("protection_toggle_card").assertIsDisplayed()
        composeRule.onNodeWithTag("protection_toggle_switch").assertIsDisplayed()
        composeRule.onNodeWithText("24/7 Protection").assertIsDisplayed()
    }

    @Test
    fun `CheckInScreen updates reason label when nowMs advances past focusEndsAtMs (regression B16)`() {
        val baseTimeMs = 1_700_000_000_000L
        val focusEndsAtMs = baseTimeMs + 60_000L
        var nowMs by mutableLongStateOf(baseTimeMs)

        val app = GuardedAppEntity(
            packageName = "com.example.social",
            displayName = "Social",
            category = "Social",
            monogram = "S",
            accentHex = 0xFF5B8A72L,
            dailyLimitMinutes = 30,
            isGuarded = true,
        )
        val prefs = GatekeeperPreferences(
            focusBlockActive = true,
            focusEndsAtMs = focusEndsAtMs,
        )

        composeRule.setContent {
            MaterialTheme {
                CheckInScreen(
                    preferences = prefs,
                    apps = listOf(app),
                    selectedPackageName = app.packageName,
                    chatState = GatekeeperChatUiState(),
                    usedMinutesProvider = { 0 },
                    onSelectApp = {},
                    onSendMessage = { _, _ -> },
                    onRetryMessage = { _, _ -> },
                    onClaimPass = { _, _ -> },
                    onAcceptMindfulPassAfterWait = {},
                    onStartQuickFocus = {},
                    onOpenEmergencySheet = {},
                    onOpenWithPass = {},
                    onBack = {},
                    nowMs = nowMs,
                )
            }
        }

        composeRule.onNodeWithText("Focus session active \u00B7", substring = true).assertIsDisplayed()

        // Advance time past focusEndsAtMs
        composeRule.runOnIdle {
            nowMs = focusEndsAtMs + 1_000L
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Focus session active", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Permission required \u00B7", substring = true).assertIsDisplayed()
    }
}
