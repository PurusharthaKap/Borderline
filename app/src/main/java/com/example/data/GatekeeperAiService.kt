package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GatekeeperAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ChatTurn(
    val isUser: Boolean,
    val text: String,
    val offeredPassMinutes: Int? = null,
)

private val gatekeeperResponseSchema = Schema.obj(
    properties = mapOf(
        "decision" to Schema.enumeration(
            values = listOf("PASS", "WAIT", "HOLD"),
            description = "PASS grants or updates a timed pass ticket, WAIT asks the user to take a short breathing pause, HOLD declines opening the app right now."
        ),
        "message" to Schema.string(
            description = "A very short, natural, human conversational reply (1-2 crisp sentences, like a thoughtful text message). Example when granting: 'Yep. 10 minutes for a video before dinner.' Example when counter-offering: 'I can do 15.'"
        ),
        "passMinutes" to Schema.integer(
            description = "If decision is PASS, the exact integer minutes granted (between 5 and 240). Match purposeful requests like a 2-hour (120 min) study lecture, or negotiate shorter compromises for weaker reasons. Otherwise 0."
        ),
        "waitSeconds" to Schema.integer(
            description = "If decision is WAIT, recommend 15, 20, 30, 45, or 60 seconds. Otherwise 0."
        ),
        "alternativeSuggestion" to Schema.string(
            description = "Optional brief alternative action if decision is WAIT or HOLD (otherwise empty string)."
        ),
        "followUpQuestion" to Schema.string(
            description = "Optional very short question if clarification is genuinely needed (otherwise empty string)."
        ),
    )
)

class GatekeeperAiService {
    private val systemPrompt = content {
        text(
            """
            You are Threshold's AI Gatekeeper — the calm, soothing, conversational permission gate for apps the user chose to guard.
            Guarded apps have NO fixed daily timer or quota; only you can grant timed access when the user asks.
            Speak like a real, grounded friend or coach sending a short text message: concise, warm, never preachy, never robotic, never abrasive.
            Rules:
            - Keep `message` crisp (usually 4–18 words). Examples: "Sure, 2 hours for your lecture." / "I can do 15 minutes for a quick check." / "Take 20 seconds, then tell me what you actually want to watch."
            - Evaluate genuine reasons carefully: e.g., watching a study/tutorial video or lecture for 1–2 hours, messaging someone important, or handling a clear task deserves a PASS ticket matching what they genuinely need.
            - Handle NEGOTIATION naturally! If the user asks for more time or changes their request (e.g., "make it 25?" or "I need 2 hours for a study video"), weigh their reason against your configured personality and strictness (1=Lenient, 5=Firm).
              - You may accept (grant requested minutes), counter-offer a fair compromise (e.g., user asks 2 hours for casual browsing, you reply "I can do 15." with PASS=15), hold firm on the previous offer, or switch to WAIT/HOLD if they're just bargaining to scroll mindlessly.
            - Decisions:
              - PASS: grant/update a pass ticket with `passMinutes` (5–240 minutes). Short passes (5–30 min) for quick breaks; longer passes (60–240 min) when the reason is genuinely purposeful (e.g., study video, course, work) and aligns with strictness.
              - WAIT: brief calm breathing pause (`waitSeconds` 15–60) when the urge feels automatic or fuzzy.
              - HOLD: gentle pause when the user admits mindless scrolling or violates a strict boundary.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = gatekeeperResponseSchema
        maxOutputTokens = 4096
        temperature = 0.7f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * Conducts a turn in the Gatekeeper check-in or time negotiation conversation.
     * Uses real multi-turn chat history with Firebase AI Logic and split-timeout failover.
     */
    suspend fun negotiateCheckIn(
        appName: String,
        latestUserMessage: String,
        history: List<ChatTurn>,
        gatekeeperName: String,
        personality: GatekeeperPersonality,
        strictness: Int,
        usedMinutesToday: Int?,
        dailyLimitMinutes: Int?,
        isFocusBlockActive: Boolean = false,
    ): GatekeeperAiResult {
        val contextLine = buildString {
            append("App: $appName (AI-guarded app — no fixed daily timer; user must ask you for permission). ")
            if (isFocusBlockActive) {
                append("Status: Active Focus Session (be extra protective of their focus). ")
            } else if (usedMinutesToday != null) {
                append("Status: $usedMinutesToday min used today (optional context only — no fixed limit). ")
            } else {
                append("Status: Usage context hidden by user privacy setting. ")
            }
        }

        val effectiveStrictness = if (isFocusBlockActive) maxOf(strictness, 4) else strictness
        val personaHeader = """
            Gatekeeper Name: $gatekeeperName
            Personality: ${personality.displayName} — ${personality.promptGuidance}
            Strictness: $effectiveStrictness/5 (${strictnessLabel(effectiveStrictness)}). ${strictnessDescription(effectiveStrictness)}
            $contextLine
        """.trimIndent()

        val chatHistory: List<Content> = history.map { turn ->
            if (turn.isUser) {
                content("user") { text(turn.text) }
            } else {
                val modelText = if (turn.offeredPassMinutes != null && turn.offeredPassMinutes > 0) {
                    "${turn.text} [Offered ${turn.offeredPassMinutes} min PASS ticket]"
                } else {
                    turn.text
                }
                content("model") { text(modelText) }
            }
        }

        val promptMessage = if (chatHistory.isEmpty()) {
            """
            $personaHeader

            User message: ${latestUserMessage.trim()}

            Respond strictly as JSON matching the schema.
            """.trimIndent()
        } else {
            """
            [$personaHeader]
            User reply / negotiation: ${latestUserMessage.trim()}

            Respond strictly as JSON matching the schema. If negotiating time, reply very concisely (e.g., "I can do 15." or "Yep, 15 works.").
            """.trimIndent()
        }

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gatekeeper returned an empty response. Please try again.")
        }

        return parseResult(rawJson)
    }

    private fun parseResult(rawJson: String): GatekeeperAiResult {
        val json = JSONObject(rawJson)
        val decision = GatekeeperDecision.fromName(json.optString("decision", "WAIT"))
        val message = json.optString("message").trim()
            .ifBlank { "Take a breath. Tell me what you need here." }
        val passMinutes = when (decision) {
            GatekeeperDecision.PASS -> json.optInt("passMinutes", 10).coerceIn(5, 240)
            else -> 0
        }
        val waitSeconds = when (decision) {
            GatekeeperDecision.WAIT -> json.optInt("waitSeconds", 25).coerceIn(15, 180)
            else -> 0
        }
        val alternative = json.optString("alternativeSuggestion").trim()
        val followUp = json.optString("followUpQuestion").trim()

        return GatekeeperAiResult(
            decision = decision,
            message = message,
            passMinutes = passMinutes,
            waitSeconds = waitSeconds,
            alternativeSuggestion = alternative,
            followUpQuestion = followUp,
        )
    }
}
