package com.jarvis.os

import com.jarvis.os.engine.atoms.AtomInspector
import com.jarvis.os.engine.atoms.AtomOverridePatch
import com.jarvis.os.engine.atoms.AtomOverrideStore
import com.jarvis.os.engine.capabilities.CapabilityRegistry
import com.jarvis.os.engine.capabilities.LockState
import com.jarvis.os.engine.modules.ModuleManifest
import com.jarvis.os.engine.modules.ModuleManifestVerifier
import com.jarvis.os.engine.modules.ModuleVerificationResult
import com.jarvis.os.modules.daily.FocusPhase
import com.jarvis.os.modules.daily.FocusTimerController
import com.jarvis.os.modules.daily.SafeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0To6IntegrationSuiteTest {
    @Test
    fun endToEndSubsystems_capabilitiesAtomsCalculatorTimerAndManifestVerify() {
        val caps = CapabilityRegistry().apply {
            register("cap.storage", "Local storage access", LockState.UNLOCKED)
            register("cap.root", "Root shell access", LockState.LOCKED_ENVIRONMENT)
        }
        assertTrue("cap.storage" in caps.unlockedSet())
        assertEquals(LockState.LOCKED_ENVIRONMENT, caps.stateOf("cap.root"))

        val rawAtoms = """
            {
              "screen": "home",
              "atoms": [
                {"id": "a1", "type": "button", "order": 1, "visible": "expr:true", "enabled": "expr:access.level>=20"},
                {"id": "a2", "type": "card", "order": 2, "visible": "expr:cap:cap.storage", "enabled": "expr:true"}
              ]
            }
        """.trimIndent()
        val overrides = AtomOverrideStore().apply {
            applyOverride(AtomOverridePatch(atomId = "a1", enabledOverride = true))
        }
        val report = AtomInspector.inspect(
            rawJson = rawAtoms,
            overrideStore = overrides,
            capabilities = caps.unlockedSet(),
            accessLevel = 5
        )
        assertNotNull(report)
        assertEquals(2, report!!.visibleAtoms)
        assertEquals(2, report.enabledAtoms)

        assertEquals(60.0, SafeCalculator.evaluateBasic("(12 + 8) * 3")!!, 0.0001)
        assertNull(SafeCalculator.evaluateBasic("10 / 0"))

        val timer = FocusTimerController(focusSeconds = 120, shortBreakSeconds = 30)
        timer.startFocus()
        val afterFocus = timer.tick(120)
        assertEquals(FocusPhase.BREAK, afterFocus.phase)
        assertEquals(1, afterFocus.completedFocusBlocks)

        val validMod = ModuleManifestVerifier.verify(
            ModuleManifest(
                id = "mod.study",
                name = "Study Engine",
                version = "1.0.0",
                signature = "ed25519:abcdef123456",
                sha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
            )
        )
        assertTrue(validMod is ModuleVerificationResult.Verified)
    }
}
