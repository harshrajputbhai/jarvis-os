package com.jarvis.os.ai.nativebridge

import com.jarvis.os.ai.core.LocalInferenceEngine
import com.jarvis.os.ai.core.LocalModelSpec
import com.jarvis.os.ai.core.SafeLocalInferenceStub
import com.jarvis.os.ai.core.SanitizedAiPrompt
import com.jarvis.os.ai.core.InferenceOutput

class LocalInferenceBridge(
    private val delegate: LocalInferenceEngine = SafeLocalInferenceStub(),
    private val nativeLibraryAvailable: Boolean = false
) : LocalInferenceEngine {

    fun backendMode(): String =
        if (nativeLibraryAvailable) "llama.cpp-jni-active" else "safe-stub-fallback"

    override fun isModelLoaded(): Boolean = delegate.isModelLoaded()

    override fun loadModel(spec: LocalModelSpec, threads: Int): Boolean =
        delegate.loadModel(spec, threads)

    override fun generate(prompt: SanitizedAiPrompt): InferenceOutput {
        val base = delegate.generate(prompt)
        return base.copy(runtimeBackend = backendMode())
    }

    override fun unloadModel() {
        delegate.unloadModel()
    }
}
