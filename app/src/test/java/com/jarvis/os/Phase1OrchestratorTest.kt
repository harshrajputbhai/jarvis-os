package com.jarvis.os

import com.jarvis.os.ai.core.AiOrchestrator
import com.jarvis.os.ai.core.ModelLoadDecision
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.ThermalStateLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1OrchestratorTest {
    @Test
    fun orchestrator_loadsModelGeneratesReplyAndProposesSafeNavigation() {
        val orchestrator = AiOrchestrator()
        assertFalse(orchestrator.isModelReady())

        val loadRes = orchestrator.loadDefaultModel(
            DeviceGuardSnapshot(availableRamMb = 2048L, thermalState = ThermalStateLevel.NOMINAL)
        )
        assertTrue(loadRes is ModelLoadDecision.ReadyToLoad)
        assertTrue(orchestrator.isModelReady())

        val turn = orchestrator.sendUserMessage("Please open health screen")
        assertNotNull(turn.proposedAction)
        assertEquals("navigate:health", turn.proposedAction?.actionId)
        assertTrue(turn.proposedAction?.dryRun == true)
        assertEquals(2, orchestrator.history().size)
        assertTrue(orchestrator.auditValid())

        orchestrator.unloadModel()
        assertFalse(orchestrator.isModelReady())
    }
}
