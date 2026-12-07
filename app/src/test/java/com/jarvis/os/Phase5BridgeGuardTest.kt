package com.jarvis.os

import com.jarvis.os.engine.actions.ActionRiskTier
import com.jarvis.os.modules.bridge.BridgeCommandGuard
import com.jarvis.os.modules.bridge.BridgeDecision
import com.jarvis.os.modules.bridge.BridgeMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5BridgeGuardTest {
    @Test
    fun bridgeGuard_blocksUnpairedAndHighRisk_andApprovesSafePairedCommand() {
        val unpaired = BridgeCommandGuard.evaluate(
            BridgeMessage(deviceId = "pc-1", command = "status", pairedTrusted = false)
        )
        assertTrue(unpaired is BridgeDecision.Blocked)
        assertEquals("BRIDGE_UNPAIRED", (unpaired as BridgeDecision.Blocked).code)

        val highRisk = BridgeCommandGuard.evaluate(
            BridgeMessage(
                deviceId = "pc-1",
                command = "sync_notes",
                riskTier = ActionRiskTier.HIGH,
                pairedTrusted = true
            )
        )
        assertTrue(highRisk is BridgeDecision.Blocked)
        assertEquals("BRIDGE_HIGH_RISK", (highRisk as BridgeDecision.Blocked).code)

        val approved = BridgeCommandGuard.evaluate(
            BridgeMessage(
                deviceId = "pc-1",
                command = "sync_notes token=secret_bridge_key",
                riskTier = ActionRiskTier.LOW,
                pairedTrusted = true
            )
        )
        assertTrue(approved is BridgeDecision.Approved)
        val ok = approved as BridgeDecision.Approved
        assertFalse(ok.sanitizedCommand.contains("secret_bridge_key"))
        assertTrue(ok.sanitizedCommand.contains("[REDACTED]"))
    }
}
