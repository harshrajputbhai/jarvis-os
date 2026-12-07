package com.jarvis.os.modules.voice

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.actions.TypedAction

data class RoutedVoiceCommand(
    val intentName: String,
    val confidence: Float,
    val action: TypedAction?
)

object VoiceCommandRouter {
    fun route(rawTranscript: String): RoutedVoiceCommand {
        val lower = rawTranscript.trim().lowercase()
        if (lower.isEmpty()) {
            return RoutedVoiceCommand("EMPTY", 0.0f, null)
        }
        val (intent, rawAction, conf) = when {
            "health" in lower || "diag" in lower -> Triple("NAVIGATE_HEALTH", "navigate:health", 0.92f)
            "daily" in lower || "note" in lower || "task" in lower -> Triple("NAVIGATE_DAILY", "navigate:daily", 0.88f)
            "ai" in lower || "model" in lower -> Triple("NAVIGATE_AI", "navigate:ai", 0.88f)
            "home" in lower || "main" in lower -> Triple("NAVIGATE_HOME", "navigate:home", 0.90f)
            else -> Triple("UNKNOWN", null, 0.25f)
        }
        val typed = rawAction?.let {
            ActionEngine.parseActionString(
                rawAction = it,
                requestId = "voice_${System.currentTimeMillis()}",
                origin = ActionOrigin.USER,
                dryRun = false
            )
        }
        return RoutedVoiceCommand(intentName = intent, confidence = conf, action = typed)
    }
}
