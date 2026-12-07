package com.jarvis.os.modules.voice

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.actions.TypedAction
import com.jarvis.os.services.security.SecretRedactor

data class RoutedVoiceCommand(
    val sanitizedTranscript: String,
    val intentName: String,
    val action: TypedAction?,
    val confidence: Float
)

object VoiceCommandRouter {
    fun route(rawTranscript: String): RoutedVoiceCommand {
        val clean = SecretRedactor.redact(rawTranscript.trim())
        val lower = clean.lowercase()

        return when {
            lower.isEmpty() -> RoutedVoiceCommand(
                sanitizedTranscript = "",
                intentName = "EMPTY",
                action = null,
                confidence = 0.0f
            )
            "health" in lower || "status" in lower -> RoutedVoiceCommand(
                sanitizedTranscript = clean,
                intentName = "NAVIGATE_HEALTH",
                action = ActionEngine.parseActionString(
                    rawAction = "navigate:health",
                    requestId = "voice_health",
                    origin = ActionOrigin.USER,
                    dryRun = false
                ),
                confidence = 0.92f
            )
            "ai" in lower || "model" in lower || "chat" in lower -> RoutedVoiceCommand(
                sanitizedTranscript = clean,
                intentName = "NAVIGATE_AI",
                action = ActionEngine.parseActionString(
                    rawAction = "navigate:ai",
                    requestId = "voice_ai",
                    origin = ActionOrigin.USER,
                    dryRun = false
                ),
                confidence = 0.89f
            )
            "home" in lower || "dashboard" in lower -> RoutedVoiceCommand(
                sanitizedTranscript = clean,
                intentName = "NAVIGATE_HOME",
                action = ActionEngine.parseActionString(
                    rawAction = "navigate:home",
                    requestId = "voice_home",
                    origin = ActionOrigin.USER,
                    dryRun = false
                ),
                confidence = 0.91f
            )
            else -> RoutedVoiceCommand(
                sanitizedTranscript = clean,
                intentName = "AI_QUERY_FALLBACK",
                action = null,
                confidence = 0.65f
            )
        }
    }
}
