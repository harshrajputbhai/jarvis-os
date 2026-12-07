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
