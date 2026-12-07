package com.jarvis.os

import com.jarvis.os.ai.core.AiPromptRequest
import com.jarvis.os.ai.core.AiRuntimeGuard
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.ai.nativebridge.LocalInferenceBridge
import com.jarvis.os.engine.actions.ActionRiskTier
import com.jarvis.os.modules.automation.AutomationRule
import com.jarvis.os.modules.bridge.BridgeDecision
import com.jarvis.os.services.orchestration.AppServicesCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FullAppSnapshotTest {
    @Test
    fun fullAppCoordinator_andNativeBridgeWorkAsExpected() {
        val bridge = LocalInferenceBridge(nativeLibraryAvailable = false)
        assertEquals("safe-stub-fallback", bridge.backendMode())

        val model = ModelRegistry.defaultCatalog().first()
        assertTrue(bridge.loadModel(model, threads = 2))
        val sanitized = AiRuntimeGuard.sanitizePrompt(AiPromptRequest("s1", "open home"))
        val out = bridge.generate(sanitized)
        assertEquals("safe-stub-fallback", out.runtimeBackend)

        val coord = AppServicesCoordinator()
        coord.seedDefaultStudyCards()
        assertEquals(2, coord.dueStudyCards().size)

        val voice = coord.routeVoice("open daily notes")
        assertEquals("NAVIGATE_DAILY", voice.intentName)

        val blockedBridge = coord.dispatchBridge("pc1", "status", pairedTrusted = false)
        assertTrue(blockedBridge is BridgeDecision.Blocked)

        val okBridge = coord.dispatchBridge("pc1", "status", pairedTrusted = true, riskTier = ActionRiskTier.LOW)
        assertTrue(okBridge is BridgeDecision.Approved)

        assertTrue(
            coord.registerAutomationRule(
                AutomationRule(
                    ruleId = "r_snap",
                    name = "Snapshot Rule",
                    triggerEvent = "SNAP_EVT",
                    conditionExpr = "expr:access.level>=10",
                    targetAction = "navigate:home",
                    dryRunOnly = true
                )
            )
        )
        assertEquals(1, coord.triggerAutomation("SNAP_EVT", accessLevel = 20).size)
    }
}
