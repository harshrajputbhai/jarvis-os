package com.jarvis.os.ai.core

import com.jarvis.os.services.config.BackupVerifier
import com.jarvis.os.services.env.DeviceGuardSnapshot

data class LocalModelSpec(
    val modelId: String,
    val displayName: String,
    val fileName: String,
    val sizeMb: Long,
    val requiredRamMb: Long,
    val sha256: String,
    val quantization: String = "Q4_K_M"
)

sealed class ModelLoadDecision {
    data class ReadyToLoad(val model: LocalModelSpec, val threads: Int) : ModelLoadDecision()
    data class Blocked(val reasonCode: String, val reason: String) : ModelLoadDecision()
}

object ModelRegistry {
    private val sha256Regex = Regex("""^[a-fA-F0-9]{64}$""")

    fun defaultCatalog(): List<LocalModelSpec> = listOf(
        LocalModelSpec(
            modelId = "qwen2.5-0.5b-instruct-q4",
            displayName = "Qwen2.5 0.5B Instruct (Q4)",
            fileName = "qwen2.5-0.5b-instruct-q4.gguf",
            sizeMb = 400L,
            requiredRamMb = 1200L,
            sha256 = "0".repeat(64),
            quantization = "Q4"
        )
    )

    fun evaluateLoad(
        model: LocalModelSpec,
        installedPayloadSample: String?,
        guard: DeviceGuardSnapshot
    ): ModelLoadDecision {
        if (!sha256Regex.matches(model.sha256)) {
            return ModelLoadDecision.Blocked("MODEL_BAD_HASH", "Invalid model checksum metadata.")
        }
        if (installedPayloadSample != null) {
            val valid = BackupVerifier.verifyPayload(installedPayloadSample, model.sha256)
            if (!valid) {
                return ModelLoadDecision.Blocked("MODEL_HASH_MISMATCH", "Model file integrity check failed.")
            }
        }
        if (!guard.canLoadLocalModel(model.requiredRamMb)) {
            return ModelLoadDecision.Blocked(
                "MODEL_GUARD_BLOCKED",
                "Insufficient RAM (${guard.availableRamMb}MB < ${model.requiredRamMb}MB) or critical thermal state."
            )
        }
        return ModelLoadDecision.ReadyToLoad(model = model, threads = guard.recommendedThreads())
    }
}
