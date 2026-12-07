package com.jarvis.os.ai.core

data class InferenceOutput(
    val sessionId: String,
    val modelId: String,
    val text: String,
    val tokensGenerated: Int,
    val runtimeBackend: String = "llama.cpp-bridge"
)

interface LocalInferenceEngine {
    fun isModelLoaded(): Boolean
    fun loadModel(spec: LocalModelSpec, threads: Int): Boolean
    fun generate(prompt: SanitizedAiPrompt): InferenceOutput
    fun unloadModel()
}

class SafeLocalInferenceStub : LocalInferenceEngine {
    private var loadedModel: LocalModelSpec? = null
    private var activeThreads: Int = 2

    override fun isModelLoaded(): Boolean = loadedModel != null

    override fun loadModel(spec: LocalModelSpec, threads: Int): Boolean {
        loadedModel = spec
        activeThreads = threads.coerceIn(1, 8)
        return true
    }

    override fun generate(prompt: SanitizedAiPrompt): InferenceOutput {
        val model = loadedModel
        val reply = if (model == null) {
            "[Offline Guard] No local model loaded yet. Load Qwen2.5-0.5B-Instruct Q4 to run local inference."
        } else {
            "[${model.displayName} | threads=$activeThreads] Ready for offline response on: ${prompt.cleanPrompt.take(120)}"
        }
        val genTokens = (reply.length / 4).coerceAtLeast(1).coerceAtMost(prompt.boundedTokens)
        return InferenceOutput(
            sessionId = prompt.sessionId,
            modelId = model?.modelId ?: "none",
            text = reply,
            tokensGenerated = genTokens
        )
    }

    override fun unloadModel() {
        loadedModel = null
    }
}
