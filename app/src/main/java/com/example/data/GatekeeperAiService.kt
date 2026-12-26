package com.example.data

import kotlinx.coroutines.delay

data class ChatTurn(
    val isUser: Boolean,
    val text: String,
    val offeredPassMinutes: Int? = null,
)

/**
 * Local instant Gatekeeper response service.
 * Uses [LocalGatekeeperEngine] instead of remote LLM/API calls so responses are
 * immediate, private, reliable offline, and incur zero API cost.
 */
class GatekeeperAiService {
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
        // Brief natural typing beat so the reply feels conversational while staying nearly instant
        delay(260L)
        return LocalGatekeeperEngine.evaluate(
            appName = appName,
            latestUserMessage = latestUserMessage,
            history = history,
            personality = personality,
            strictness = strictness,
            usedMinutesToday = usedMinutesToday,
            isFocusBlockActive = isFocusBlockActive,
            dailyLimitMinutes = dailyLimitMinutes,
        )
    }
}
