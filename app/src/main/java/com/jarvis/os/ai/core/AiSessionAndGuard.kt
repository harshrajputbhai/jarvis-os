package com.jarvis.os.ai.core

import com.jarvis.os.services.security.SecretRedactor

data class AiPromptRequest(
    val sessionId: String,
    val rawPrompt: String,
    val maxTokens: Int = 256,
    val offlineOnly: Boolean = true
)

data class SanitizedAiPrompt(
    val sessionId: String,
    val cleanPrompt: String,
    val boundedTokens: Int,
    val offlineOnly: Boolean
)

object AiRuntimeGuard {
    private const val MAX_PROMPT_CHARS = 4000

    fun sanitizePrompt(request: AiPromptRequest): SanitizedAiPrompt {
        val redacted = SecretRedactor.redact(request.rawPrompt.trim())
        val boundedText = if (redacted.length > MAX_PROMPT_CHARS) {
            redacted.take(MAX_PROMPT_CHARS)
        } else {
            redacted
        }
        return SanitizedAiPrompt(
            sessionId = request.sessionId.trim().ifEmpty { "default_session" },
            cleanPrompt = boundedText,
            boundedTokens = request.maxTokens.coerceIn(16, 2048),
            offlineOnly = request.offlineOnly
        )
    }
}

enum class ChatRole {
    SYSTEM,
    USER,
    ASSISTANT
}

data class ChatTurn(
    val role: ChatRole,
    val content: String,
    val estimatedTokens: Int
)

class AiSessionManager(
    val sessionId: String,
    private val maxContextTokens: Int = 2048,
    private val maxHistoryTurns: Int = 24
) {
    private val turns = ArrayList<ChatTurn>()

    fun appendTurn(role: ChatRole, rawText: String): ChatTurn {
        val clean = AiRuntimeGuard.sanitizePrompt(
            AiPromptRequest(
                sessionId = sessionId,
                rawPrompt = rawText,
                maxTokens = maxContextTokens
            )
        ).cleanPrompt
        val estTokens = (clean.length / 4).coerceAtLeast(1)
        val turn = ChatTurn(role = role, content = clean, estimatedTokens = estTokens)
        turns.add(turn)
        trimToBudget()
        return turn
    }

    fun turns(): List<ChatTurn> = turns.toList()

    fun totalEstimatedTokens(): Int = turns.sumOf { it.estimatedTokens }

    fun clear() {
        turns.clear()
    }

    private fun trimToBudget() {
        while (turns.size > maxHistoryTurns) {
            turns.removeAt(0)
        }
        while (totalEstimatedTokens() > maxContextTokens && turns.size > 1) {
            turns.removeAt(0)
        }
    }
}
