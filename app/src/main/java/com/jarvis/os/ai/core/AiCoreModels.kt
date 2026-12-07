package com.jarvis.os.ai.core

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.actions.TypedAction
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.security.SecretRedactor
import java.security.MessageDigest

data class LocalModelSpec(
    val modelId: String,
    val displayName: String,
    val sizeMb: Long,
    val minRamMb: Long,
    val contextTokens: Int,
    val sha256: String
)

object ModelRegistry {
    private val catalog = listOf(
        LocalModelSpec(
            modelId = "jarvis-tiny-1.5b-q4",
            displayName = "JARVIS Tiny 1.5B (Q4_K_M)",
            sizeMb = 980L,
            minRamMb = 1536L,
            contextTokens = 2048,
            sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        ),
        LocalModelSpec(
            modelId = "jarvis-mini-3b-q4",
            displayName = "JARVIS Mini 3B (Q4_K_M)",
            sizeMb = 1850L,
            minRamMb = 2560L,
            contextTokens = 4096,
            sha256 = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"
        )
    )

    fun defaultCatalog(): List<LocalModelSpec> = catalog

    fun findById(modelId: String): LocalModelSpec? =
        catalog.firstOrNull { it.modelId.equals(modelId.trim(), ignoreCase = true) }

    fun verifyChecksum(spec: LocalModelSpec, payloadBytes: ByteArray): Boolean {
        val digest = MessageDigest.getInstance("SHA-256").digest(payloadBytes)
        val hex = digest.joinToString("") { "%02x".format(it) }
        return hex.equals(spec.sha256, ignoreCase = true)
    }
}

data class DownloadChunkPlan(
    val modelId: String,
    val totalBytes: Long,
    val existingBytes: Long,
    val chunkSizeBytes: Long
) {
    fun nextChunkRange(): LongRange? {
        if (existingBytes >= totalBytes) return null
        val start = existingBytes.coerceAtLeast(0L)
        val end = (start + chunkSizeBytes - 1L).coerceAtMost(totalBytes - 1L)
        return start..end
    }
}

sealed class DownloadAllowance {
    data class Permitted(val plan: DownloadChunkPlan) : DownloadAllowance()
    data class Paused(val reasonCode: String, val reason: String) : DownloadAllowance()
}

object ModelDownloadPlanner {
    fun planDownload(
        model: LocalModelSpec,
        existingBytes: Long,
        isNetworkConnected: Boolean,
        isMeteredConnection: Boolean,
        freeStorageMb: Long,
        wifiOnly: Boolean = true
    ): DownloadAllowance {
        val totalBytes = model.sizeMb * 1024L * 1024L
        if (!isNetworkConnected) {
            return DownloadAllowance.Paused("DL_OFFLINE", "No network connection available.")
        }
        if (wifiOnly && isMeteredConnection) {
            return DownloadAllowance.Paused("DL_METERED_PAUSED", "Paused on metered connection (Wi-Fi only).")
        }
        val neededMb = model.sizeMb + 256L
        if (freeStorageMb < neededMb) {
            return DownloadAllowance.Paused("DL_LOW_STORAGE", "Need ${neededMb}MB free storage, have ${freeStorageMb}MB.")
        }
        return DownloadAllowance.Permitted(
            DownloadChunkPlan(
                modelId = model.modelId,
                totalBytes = totalBytes,
                existingBytes = existingBytes.coerceIn(0L, totalBytes),
                chunkSizeBytes = 16L * 1024L * 1024L
            )
        )
    }
}

data class AiPromptRequest(
    val sessionId: String,
    val rawPrompt: String,
    val maxTokens: Int = 256
)

data class SanitizedAiPrompt(
    val sessionId: String,
    val cleanPrompt: String,
    val maxTokens: Int,
    val wasRedacted: Boolean
)

object AiRuntimeGuard {
    fun sanitizePrompt(request: AiPromptRequest): SanitizedAiPrompt {
        val trimmed = request.rawPrompt.trim().take(2000)
        val redacted = SecretRedactor.redact(trimmed)
        return SanitizedAiPrompt(
            sessionId = request.sessionId,
            cleanPrompt = redacted.ifEmpty { "hello" },
            maxTokens = request.maxTokens.coerceIn(16, 1024),
            wasRedacted = redacted != trimmed
        )
    }
}

data class AiTurn(
    val role: String,
    val content: String
)

class AiSessionManager(private val maxTurns: Int = 12) {
    private val turns = ArrayList<AiTurn>()

    fun recordTurn(role: String, content: String) {
        turns.add(AiTurn(role = role, content = content))
        while (turns.size > maxTurns.coerceAtLeast(2)) {
            turns.removeAt(0)
        }
    }

    fun turns(): List<AiTurn> = turns.toList()

    fun clear() {
        turns.clear()
    }
}

data class InferenceOutput(
    val text: String,
    val tokensGenerated: Int,
    val runtimeBackend: String = "safe-stub"
)

interface LocalInferenceEngine {
    fun isModelLoaded(): Boolean
    fun loadModel(spec: LocalModelSpec, threads: Int): Boolean
    fun generate(prompt: SanitizedAiPrompt): InferenceOutput
    fun unloadModel()
}

class SafeLocalInferenceStub : LocalInferenceEngine {
    private var loadedSpec: LocalModelSpec? = null

    override fun isModelLoaded(): Boolean = loadedSpec != null

    override fun loadModel(spec: LocalModelSpec, threads: Int): Boolean {
        if (threads <= 0) return false
        loadedSpec = spec
        return true
    }

    override fun generate(prompt: SanitizedAiPrompt): InferenceOutput {
        val active = loadedSpec?.displayName ?: "No model loaded"
        val reply = "[$active] Processed safe prompt: '${prompt.cleanPrompt.take(120)}'"
        val estTokens = (reply.split(Regex("\\s+")).size).coerceAtLeast(1).coerceAtMost(prompt.maxTokens)
        return InferenceOutput(
            text = reply,
            tokensGenerated = estTokens,
            runtimeBackend = "safe-stub"
        )
    }

    override fun unloadModel() {
        loadedSpec = null
    }
}

sealed class ModelLoadDecision {
    data class ReadyToLoad(
        val model: LocalModelSpec,
        val threads: Int,
        val contextTokens: Int
    ) : ModelLoadDecision()

    data class Blocked(
        val reasonCode: String,
        val reason: String
    ) : ModelLoadDecision()
}

data class OrchestratorTurnResult(
    val assistantTurn: AiTurn,
    val proposedAction: TypedAction?
)

class AiOrchestrator(
    private val engine: LocalInferenceEngine = SafeLocalInferenceStub(),
    private val session: AiSessionManager = AiSessionManager()
) {
    private var activeModel: LocalModelSpec? = null

    fun currentModelName(): String = activeModel?.displayName ?: "None (Guard Ready)"

    fun loadDefaultModel(guard: DeviceGuardSnapshot): ModelLoadDecision {
        val spec = ModelRegistry.defaultCatalog().first()
        if (!guard.canLoadLocalModel(spec.minRamMb)) {
            return ModelLoadDecision.Blocked(
                reasonCode = "MODEL_LOW_RAM",
                reason = "Insufficient safe RAM (${guard.availableRamMb}MB) or thermal state (${guard.thermalState})."
            )
        }
        val threads = guard.recommendedThreads()
        val ok = engine.loadModel(spec, threads)
        return if (ok) {
            activeModel = spec
            ModelLoadDecision.ReadyToLoad(
                model = spec,
                threads = threads,
                contextTokens = spec.contextTokens
            )
        } else {
            ModelLoadDecision.Blocked("MODEL_LOAD_FAILED", "Inference engine refused model load.")
        }
    }

    fun unloadModel() {
        engine.unloadModel()
        activeModel = null
    }

    fun sendUserMessage(rawPrompt: String): OrchestratorTurnResult {
        val sanitized = AiRuntimeGuard.sanitizePrompt(AiPromptRequest("active", rawPrompt))
        session.recordTurn("user", sanitized.cleanPrompt)

        val out = engine.generate(sanitized)
        session.recordTurn("assistant", out.text)

        val lower = sanitized.cleanPrompt.lowercase()
        val suggestedRoute = when {
            "health" in lower || "diag" in lower -> "navigate:health"
            "daily" in lower || "note" in lower || "task" in lower -> "navigate:daily"
            "module" in lower || "voice" in lower || "study" in lower -> "navigate:modules"
            "home" in lower -> "navigate:home"
            else -> null
        }
        val proposedAction = suggestedRoute?.let {
            ActionEngine.parseActionString(
                rawAction = it,
                requestId = "ai_${System.currentTimeMillis()}",
                origin = ActionOrigin.AI,
                dryRun = false
            )
        }
        return OrchestratorTurnResult(
            assistantTurn = AiTurn("assistant", out.text),
            proposedAction = proposedAction
        )
    }

    fun history(): List<AiTurn> = session.turns()

    fun clearSession() = session.clear()
}
