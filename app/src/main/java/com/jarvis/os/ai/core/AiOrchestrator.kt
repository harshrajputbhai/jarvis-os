package com.jarvis.os.ai.core

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.actions.TypedAction
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.security.AuditChain

data class AiTurnResult(
    val userTurn: ChatTurn,
    val assistantTurn: ChatTurn,
    val output: InferenceOutput,
    val proposedAction: TypedAction?
)

class AiOrchestrator(
    private val session: AiSessionManager = AiSessionManager(sessionId = "jarvis_main"),
    private val engine: LocalInferenceEngine = SafeLocalInferenceStub(),
    private val auditChain: AuditChain = AuditChain()
) {
    private var activeModel: LocalModelSpec? = null

    fun loadModelById(
        modelId: String,
        guard: DeviceGuardSnapshot = DeviceGuardSnapshot()
    ): ModelLoadDecision {
        val spec = ModelRegistry.findById(modelId) ?: ModelRegistry.defaultCatalog().first()
        val decision = ModelRegistry.evaluateLoad(spec, installedPayloadSample = null, guard = guard)
        if (decision is ModelLoadDecision.ReadyToLoad) {
            val loaded = engine.loadModel(decision.model, decision.threads)
            if (loaded) {
                activeModel = decision.model
                auditChain.append(
                    "AI_MODEL_LOADED",
                    "model=${decision.model.modelId} threads=${decision.threads} ctx=${decision.contextTokens}"
                )
            }
        } else if (decision is ModelLoadDecision.Blocked) {
            auditChain.append("AI_MODEL_BLOCKED", "code=${decision.reasonCode}")
        }
        return decision
    }

    fun loadDefaultModel(guard: DeviceGuardSnapshot = DeviceGuardSnapshot()): ModelLoadDecision =
        loadModelById(ModelRegistry.defaultCatalog().first().modelId, guard)

    fun unloadModel() {
        engine.unloadModel()
        activeModel = null
        auditChain.append("AI_MODEL_UNLOADED", "status=unloaded")
    }

    fun isModelReady(): Boolean = engine.isModelLoaded()

    fun currentModelName(): String = activeModel?.displayName ?: "Not Loaded"

    fun sendUserMessage(rawInput: String, maxTokens: Int = 256): AiTurnResult {
        val sanitized = AiRuntimeGuard.sanitizePrompt(
            AiPromptRequest(
                sessionId = session.sessionId,
                rawPrompt = rawInput,
                maxTokens = maxTokens,
                offlineOnly = true
            )
        )
        val userTurn = session.appendTurn(ChatRole.USER, sanitized.cleanPrompt)
        val output = engine.generate(sanitized)
        val assistantTurn = session.appendTurn(ChatRole.ASSISTANT, output.text)
        val proposedAction = detectSafeActionIntent(sanitized.cleanPrompt)

        auditChain.append(
            "AI_TURN",
            "session=${session.sessionId} model=${output.modelId} action=${proposedAction?.actionId ?: "none"}"
        )

        return AiTurnResult(
            userTurn = userTurn,
            assistantTurn = assistantTurn,
            output = output,
            proposedAction = proposedAction
        )
    }

    fun history(): List<ChatTurn> = session.turns()

    fun clearSession() {
        session.clear()
        auditChain.append("AI_SESSION_CLEARED", "session=${session.sessionId}")
    }

    fun auditValid(): Boolean = auditChain.verifyChain()

    private fun detectSafeActionIntent(cleanPrompt: String): TypedAction? {
        val lower = cleanPrompt.lowercase()
        val rawAction = when {
            "open health" in lower || "system health" in lower -> "navigate:health"
            "open ai" in lower || "ai console" in lower -> "navigate:ai"
            "go home" in lower || "open home" in lower -> "navigate:home"
            else -> null
        } ?: return null

        return ActionEngine.parseActionString(
            rawAction = rawAction,
            requestId = "ai_${System.currentTimeMillis()}",
            origin = ActionOrigin.AI,
            dryRun = true
        )
    }
}
