package com.example.e2e

import com.example.data.ChatTurn
import com.example.data.GatekeeperDecision
import com.example.data.GatekeeperPersonality
import com.example.data.LocalGatekeeperEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * E2E Tier 1, Tier 2 & Tier 3 coverage for LocalGatekeeperEngine:
 * all 4 personalities × strictness 1–5, all intent tiers, late-night bedtime holds,
 * over-daily-limit holds, focus-block escalation, negotiation, and pushback after hold.
 */
class E2eGatekeeperEngineTest {

    private fun isCurrentlyLateNight(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 5
    }

    // --- Tier 1: Feature Coverage (All Intent Tiers) ---

    @Test
    fun `urgent request grants pass immediately across all personalities and strictness`() {
        for (personality in GatekeeperPersonality.entries) {
            for (strictness in 1..5) {
                val result = LocalGatekeeperEngine.evaluate(
                    appName = "WhatsApp",
                    latestUserMessage = "Urgent call from mom about hospital pickup",
                    history = emptyList(),
                    personality = personality,
                    strictness = strictness,
                    usedMinutesToday = 120,
                    isFocusBlockActive = true,
                    dailyLimitMinutes = 30,
                )
                assertEquals(
                    "Urgent must PASS for $personality s=$strictness",
                    GatekeeperDecision.PASS,
                    result.decision,
                )
                assertTrue("Urgent pass must be 10..120 min", result.passMinutes in 10..120)
                assertTrue("Message must be non-blank", result.message.isNotBlank())
            }
        }
    }

    @Test
    fun `study and work request grants purposeful pass with strictness caps`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Watching a Kotlin tutorial lecture for 45 minutes",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 10,
            isFocusBlockActive = false,
            dailyLimitMinutes = 60,
        )
        assertEquals(GatekeeperDecision.PASS, result.decision)
        assertEquals(45, result.passMinutes)
        assertEquals(0, result.waitSeconds)
    }

    @Test
    fun `practical request grants short pass bounded by strictness`() {
        val lenient = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "Need to reply to a friend's message for 60 min",
            history = emptyList(),
            personality = GatekeeperPersonality.PLAYFUL,
            strictness = 2,
            usedMinutesToday = 5,
            isFocusBlockActive = false,
        )
        val firm = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "Need to reply to a friend's message for 60 min",
            history = emptyList(),
            personality = GatekeeperPersonality.BLUNT,
            strictness = 5,
            usedMinutesToday = 5,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, lenient.decision)
        assertEquals(GatekeeperDecision.PASS, firm.decision)
        assertEquals(60, lenient.passMinutes)
        assertEquals(15, firm.passMinutes)
    }

    @Test
    fun `break request grants pass outside focus block and waits during focus block`() {
        val normal = LocalGatekeeperEngine.evaluate(
            appName = "Reddit",
            latestUserMessage = "Finished studying, taking a quick break",
            history = emptyList(),
            personality = GatekeeperPersonality.WITTY,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, normal.decision)
        assertTrue(normal.passMinutes in 5..20)

        val duringFocus = LocalGatekeeperEngine.evaluate(
            appName = "Reddit",
            latestUserMessage = "Finished studying, taking a quick break",
            history = emptyList(),
            personality = GatekeeperPersonality.WITTY,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = true,
        )
        assertEquals(GatekeeperDecision.WAIT, duringFocus.decision)
        assertEquals(20, duringFocus.waitSeconds)
        assertTrue(duringFocus.alternativeSuggestion.isNotBlank())
    }

    @Test
    fun `vague short message triggers wait prompt asking for specifics`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "TikTok",
            latestUserMessage = "hi",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.WAIT, result.decision)
        assertEquals(15, result.waitSeconds)
        assertTrue(result.message.contains("TikTok"))
    }

    // --- Tier 2: Boundary & Corner Cases ---

    @Test
    fun `mindless hard-reject reels holds across strictness 2 through 5`() {
        for (personality in GatekeeperPersonality.entries) {
            for (strictness in 2..5) {
                val result = LocalGatekeeperEngine.evaluate(
                    appName = "Instagram",
                    latestUserMessage = "just scrolling reels because I am bored",
                    history = emptyList(),
                    personality = personality,
                    strictness = strictness,
                    usedMinutesToday = 0,
                    isFocusBlockActive = false,
                )
                assertEquals(
                    "Hard reject reels must HOLD for $personality s=$strictness",
                    GatekeeperDecision.HOLD,
                    result.decision,
                )
                assertEquals(0, result.passMinutes)
                assertTrue(result.alternativeSuggestion.isNotBlank())
            }
        }
    }

    @Test
    fun `sleep craving always triggers hold even at strictness 1`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "can't sleep, insomnia at 2am watching videos",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 1,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.HOLD, result.decision)
        assertEquals(0, result.passMinutes)
    }

    @Test
    fun `over daily limit triggers hold on mindless request even at strictness 1`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "just vibing on the feed",
            history = emptyList(),
            personality = GatekeeperPersonality.BLUNT,
            strictness = 1,
            usedMinutesToday = 45,
            isFocusBlockActive = false,
            dailyLimitMinutes = 30,
        )
        assertEquals(GatekeeperDecision.HOLD, result.decision)
        assertEquals(0, result.passMinutes)
    }

    @Test
    fun `out-of-range strictness values are clamped safely`() {
        val low = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Need to watch a lecture for 2 hours",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = -10,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        val high = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Need to watch a lecture for 3 hours",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 99,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, low.decision)
        assertEquals(120, low.passMinutes)
        assertEquals(GatekeeperDecision.PASS, high.decision)
        assertEquals(90, high.passMinutes) // strictness 5 caps desired > 120 to 90
    }

    @Test
    fun `empty message and special characters do not crash engine`() {
        val emptyResult = LocalGatekeeperEngine.evaluate(
            appName = "Custom App !@#",
            latestUserMessage = "   ",
            history = emptyList(),
            personality = GatekeeperPersonality.WITTY,
            strictness = 3,
            usedMinutesToday = null,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.WAIT, emptyResult.decision)

        val unicodeResult = LocalGatekeeperEngine.evaluate(
            appName = "Instagram 📱",
            latestUserMessage = "checking DMs from café — résumé link",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, unicodeResult.decision)
    }

    // --- Tier 3: Cross-Feature Combinations ---

    @Test
    fun `focus block escalates study duration cap to 30 minutes`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Watching a 2 hours python course",
            history = emptyList(),
            personality = GatekeeperPersonality.BLUNT,
            strictness = 1,
            usedMinutesToday = 0,
            isFocusBlockActive = true,
        )
        assertEquals(GatekeeperDecision.PASS, result.decision)
        assertEquals(30, result.passMinutes)
    }

    @Test
    fun `negotiation with bare number works only when history has offered pass`() {
        val history = listOf(
            ChatTurn(isUser = true, text = "Need to reply to a coworker"),
            ChatTurn(isUser = false, text = "Yep. 15 minutes for Slack.", offeredPassMinutes = 15),
        )
        // Strictness 3 splits 15 and 35 -> 25 (snapped to 5)
        val negotiated = LocalGatekeeperEngine.evaluate(
            appName = "Slack",
            latestUserMessage = "35",
            history = history,
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, negotiated.decision)
        assertEquals(25, negotiated.passMinutes)

        // During focus block, negotiation holds firm at lastOfferedPass (15)
        val heldDuringFocus = LocalGatekeeperEngine.evaluate(
            appName = "Slack",
            latestUserMessage = "make it 45",
            history = history,
            personality = GatekeeperPersonality.BLUNT,
            strictness = 1,
            usedMinutesToday = 0,
            isFocusBlockActive = true,
        )
        assertEquals(GatekeeperDecision.PASS, heldDuringFocus.decision)
        assertEquals(15, heldDuringFocus.passMinutes)
    }

    @Test
    fun `pushback after hold stays held unless urgent or study reason given`() {
        val holdHistory = listOf(
            ChatTurn(isUser = true, text = "just scrolling reels"),
            ChatTurn(isUser = false, text = "Not right now — that's a scroll trap.", offeredPassMinutes = 0),
        )
        val pushback = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "come on please just 5 minutes",
            history = holdHistory,
            personality = GatekeeperPersonality.PLAYFUL,
            strictness = 3,
            usedMinutesToday = 20,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.HOLD, pushback.decision)

        // Supplying a real urgent reason overrides the hold
        val urgentOverride = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "Actually urgent — my mom is waiting at the airport",
            history = holdHistory,
            personality = GatekeeperPersonality.PLAYFUL,
            strictness = 3,
            usedMinutesToday = 20,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, urgentOverride.decision)
    }

    @Test
    fun `strictness 1 mindless without sleep craving respects clock time-of-day`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "watching funny videos",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 1,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        if (isCurrentlyLateNight()) {
            // At late night (22:00 - 04:59), strictness 1 without sleep keywords still passes or holds cleanly
            assertTrue(result.decision in listOf(GatekeeperDecision.PASS, GatekeeperDecision.HOLD))
        } else {
            assertEquals(GatekeeperDecision.PASS, result.decision)
            assertEquals(10, result.passMinutes)
        }
    }

    @Test
    fun `word-number duration phrases parse accurately for study pass`() {
        val result = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Watching a tutorial for half an hour",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, result.decision)
        assertEquals(30, result.passMinutes)
    }

    @Test
    fun `expanded keywords classify new situations accurately`() {
        val urgentProd = LocalGatekeeperEngine.evaluate(
            appName = "Slack",
            latestUserMessage = "sev1 prod down, pagerduty alert going off",
            history = emptyList(),
            personality = GatekeeperPersonality.BLUNT,
            strictness = 5,
            usedMinutesToday = 100,
            isFocusBlockActive = true,
            dailyLimitMinutes = 30,
        )
        assertEquals(GatekeeperDecision.PASS, urgentProd.decision)

        val studyCs = LocalGatekeeperEngine.evaluate(
            appName = "YouTube",
            latestUserMessage = "Reviewing flashcards and kubernetes crash course",
            history = emptyList(),
            personality = GatekeeperPersonality.WITTY,
            strictness = 4,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, studyCs.decision)

        val practicalErrand = LocalGatekeeperEngine.evaluate(
            appName = "WhatsApp",
            latestUserMessage = "Need to splitwise the dinner and e-sign a form",
            history = emptyList(),
            personality = GatekeeperPersonality.GENTLE,
            strictness = 3,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.PASS, practicalErrand.decision)

        val mindlessTrap = LocalGatekeeperEngine.evaluate(
            appName = "X",
            latestUserMessage = "reading ragebait threads because of revenge bedtime",
            history = emptyList(),
            personality = GatekeeperPersonality.PLAYFUL,
            strictness = 1,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.HOLD, mindlessTrap.decision)
    }

    @Test
    fun `expanded reply pools produce varied non-repeating replies`() {
        val seen = mutableSetOf<String>()
        var lastAi: String? = null
        repeat(20) {
            val history = if (lastAi != null) {
                listOf(ChatTurn(isUser = false, text = lastAi, offeredPassMinutes = 15))
            } else {
                emptyList()
            }
            val result = LocalGatekeeperEngine.evaluate(
                appName = "YouTube",
                latestUserMessage = "Watching a python tutorial",
                history = history,
                personality = GatekeeperPersonality.WITTY,
                strictness = 3,
                usedMinutesToday = 0,
                isFocusBlockActive = false,
            )
            assertEquals(GatekeeperDecision.PASS, result.decision)
            assertTrue("Reply should not repeat previous turn", result.message != lastAi)
            seen.add(result.message)
            lastAi = result.message
        }
        assertTrue("Expected at least 4 distinct replies, got ${seen.size}", seen.size >= 4)
    }

    @Test
    fun `new hold reply markers trigger pushback protection`() {
        val holdHistory = listOf(
            ChatTurn(isUser = true, text = "just scrolling reels"),
            ChatTurn(isUser = false, text = "Hard pass on endless scrolling. Instagram stays closed for now.", offeredPassMinutes = 0),
        )
        val pushback = LocalGatekeeperEngine.evaluate(
            appName = "Instagram",
            latestUserMessage = "cut me some slack, just 5 min",
            history = holdHistory,
            personality = GatekeeperPersonality.BLUNT,
            strictness = 2,
            usedMinutesToday = 0,
            isFocusBlockActive = false,
        )
        assertEquals(GatekeeperDecision.HOLD, pushback.decision)
    }
}

