package com.jarvis.os

import com.jarvis.os.ai.core.AiPromptRequest
import com.jarvis.os.ai.core.AiRuntimeGuard
import com.jarvis.os.ai.core.ModelLoadDecision
import com.jarvis.os.ai.core.ModelRegistry
import com.jarvis.os.engine.atoms.AtomInspectorController
import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.ThermalStateLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0And1FoundationTest {
    @Test
    fun inspector_tracksOverridesAndReverts() {
        val raw = """
            {
              "schema_version": 1,
              "screen": "home",
              "atoms": [
                { "id": "home.card.1", "type": "card", "order": 1 }
              ]
            }
        """.trimIndent()
        val parsed = AtomJsonParser.parseScreenAtoms(raw) as AtomParseResult.Success
        val inspector = AtomInspectorController()

        assertTrue(inspector.setVisibility("home.card.1", false))
        val hiddenList = inspector.inspect(parsed.atoms)
        assertFalse(hiddenList.first().visible)
        assertTrue(hiddenList.first().hasOverride)

        assertTrue(inspector.revert("home.card.1"))
        val restoredList = inspector.inspect(parsed.atoms)
        assertTrue(restoredList.first().visible)
        assertFalse(restoredList.first().hasOverride)
    }

    @Test
    fun modelRegistry_and_aiGuard_enforceRamThermalAndRedaction() {
        val model = ModelRegistry.defaultCatalog().first()
        val lowRamGuard = DeviceGuardSnapshot(availableRamMb = 512L, thermalState = ThermalStateLevel.NOMINAL)
        val blocked = ModelRegistry.evaluateLoad(model, null, lowRamGuard)
        assertTrue(blocked is ModelLoadDecision.Blocked)

        val healthyGuard = DeviceGuardSnapshot(availableRamMb = 2048L, thermalState = ThermalStateLevel.NOMINAL)
        val allowed = ModelRegistry.evaluateLoad(model, null, healthyGuard)
        assertTrue(allowed is ModelLoadDecision.ReadyToLoad)

        val sanitized = AiRuntimeGuard.sanitizePrompt(
            AiPromptRequest(
                sessionId = "s1",
                rawPrompt = "api_key=super_secret_key summarize notes",
                maxTokens = 9999
            )
        )
        assertFalse(sanitized.cleanPrompt.contains("super_secret_key"))
        assertTrue(sanitized.cleanPrompt.contains("[REDACTED]"))
        assertEquals(2048, sanitized.boundedTokens)
    }
}
