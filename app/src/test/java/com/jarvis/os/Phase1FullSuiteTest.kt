package com.jarvis.os

import com.jarvis.os.ai.core.AiOrchestrator
import com.jarvis.os.ai.core.DownloadAllowance
import com.jarvis.os.ai.core.ModelDownloadPlanner
import com.jarvis.os.ai.core.ModelLoadDecision
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.ThermalStateLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1FullSuiteTest {
    @Test
    fun phase1_fullPipeline_modelsDownloadChunksGuardAndOrchestrator() {
        val catalog = ModelRegistry.defaultCatalog()
        assertEquals(2, catalog.size)

        val smallModel = catalog.first()
        val chunkAllowance = ModelDownloadPlanner.planDownload(
            model = smallModel,
            existingBytes = 4L * 1024L * 1024L,
            isNetworkConnected = true,
            isMeteredConnection = false,
            freeStorageMb = 2048L,
            wifiOnly = true
        )
        assertTrue(chunkAllowance is DownloadAllowance.Permitted)
        val plan = (chunkAllowance as DownloadAllowance.Permitted).plan
        assertNotNull(plan.nextChunkRange())
        assertTrue(plan.totalChunks() > 0)

        val meteredPaused = ModelDownloadPlanner.planDownload(
            model = smallModel,
            isNetworkConnected = true,
            isMeteredConnection = true,
            wifiOnly = true
        )
        assertTrue(meteredPaused is DownloadAllowance.Paused)

        val orchestrator = AiOrchestrator()
        val blocked = orchestrator.loadModelById(
            modelId = "gemma-2-2b-it-q4km",
            guard = DeviceGuardSnapshot(availableRamMb = 1024L, thermalState = ThermalStateLevel.NOMINAL)
        )
        assertTrue(blocked is ModelLoadDecision.Blocked)

        val ready = orchestrator.loadDefaultModel(
            guard = DeviceGuardSnapshot(availableRamMb = 2048L, thermalState = ThermalStateLevel.NOMINAL)
        )
        assertTrue(ready is ModelLoadDecision.ReadyToLoad)
        assertTrue(orchestrator.isModelReady())

        val turn = orchestrator.sendUserMessage("token=secret_check please open health")
        assertNotNull(turn.proposedAction)
        assertEquals("navigate:health", turn.proposedAction?.actionId)
        assertFalse(turn.userTurn.content.contains("secret_check"))
        assertTrue(orchestrator.auditValid())
    }
}
