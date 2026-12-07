package com.jarvis.os

import com.jarvis.os.ai.core.AiPromptRequest
import com.jarvis.os.ai.core.AiRuntimeGuard
import com.jarvis.os.ai.core.AiSessionManager
import com.jarvis.os.ai.core.ChatRole
import com.jarvis.os.ai.core.DownloadAllowance
import com.jarvis.os.ai.core.ModelDownloadPlanner
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.ai.core.SafeLocalInferenceStub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1AiCoreTest {
    @Test
    fun downloadPlanner_pausesOnMeteredWhenWifiOnly_andPermitsWhenReady() {
        val model = ModelRegistry.defaultCatalog().first()
        val paused = ModelDownloadPlanner.planDownload(
            model = model,
            existingBytes = 0L,
            isNetworkConnected = true,
            isMeteredConnection = true,
            freeStorageMb = 4096L,
            wifiOnly = true
        )
        assertTrue(paused is DownloadAllowance.Paused)

        val allowed = ModelDownloadPlanner.planDownload(
            model = model,
            existingBytes = 100L * 1024L * 1024L,
            isNetworkConnected = true,
            isMeteredConnection = false,
            freeStorageMb = 4096L,
            wifiOnly = true
        )
        assertTrue(allowed is DownloadAllowance.Permitted)
        val plan = (allowed as DownloadAllowance.Permitted).plan
        assertTrue(plan.progressPercent() in 20..30)
        assertFalse(plan.isComplete())
    }

    @Test
    fun sessionManager_and_inferenceStub_redactAndRespond() {
        val session = AiSessionManager(sessionId = "phase1_test", maxContextTokens = 256)
        session.appendTurn(ChatRole.USER, "password=my_secret_pass hello jarvis")
        assertEquals(1, session.turns().size)
        assertFalse(session.turns().first().content.contains("my_secret_pass"))
        assertTrue(session.turns().first().content.contains("[REDACTED]"))

        val engine = SafeLocalInferenceStub()
        val model = ModelRegistry.defaultCatalog().first()
        assertTrue(engine.loadModel(model, threads = 4))
        assertTrue(engine.isModelLoaded())

        val prompt = AiRuntimeGuard.sanitizePrompt(
            AiPromptRequest(sessionId = "phase1_test", rawPrompt = "Check local status")
        )
        val out = engine.generate(prompt)
        assertEquals(model.modelId, out.modelId)
        assertTrue(out.tokensGenerated >= 1)

        engine.unloadModel()
        assertFalse(engine.isModelLoaded())
    }
}
