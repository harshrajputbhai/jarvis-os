package com.jarvis.os.modules.bridge

import com.jarvis.os.engine.actions.ActionRiskTier
import com.jarvis.os.services.security.SecretRedactor

data class BridgeMessage(
    val deviceId: String,
    val command: String,
    val riskTier: ActionRiskTier = ActionRiskTier.LOW,
    val pairedTrusted: Boolean = false
)

sealed class BridgeDecision {
    data class Approved(val sanitizedCommand: String, val targetDeviceId: String) : BridgeDecision()
    data class Blocked(val code: String, val reason: String) : BridgeDecision()
}

object BridgeCommandGuard {
    private val allowedPrefixAllowlist = setOf("ping", "status", "sync_notes", "clipboard_read")

    fun evaluate(message: BridgeMessage): BridgeDecision {
        val devId = message.deviceId.trim()
        val cleanCmd = SecretRedactor.redact(message.command.trim())

        if (devId.isEmpty() || cleanCmd.isEmpty()) {
            return BridgeDecision.Blocked("BRIDGE_EMPTY", "Device ID or command is empty.")
        }
        if (!message.pairedTrusted) {
            return BridgeDecision.Blocked("BRIDGE_UNPAIRED", "Bridge device '$devId' is not paired or trusted.")
        }
        if (message.riskTier == ActionRiskTier.HIGH || message.riskTier == ActionRiskTier.MAX) {
            return BridgeDecision.Blocked(
                "BRIDGE_HIGH_RISK",
                "High/Max risk bridge command requires explicit local approval."
            )
        }

        val cmdHead = cleanCmd.substringBefore(" ").lowercase()
        if (cmdHead !in allowedPrefixAllowlist) {
            return BridgeDecision.Blocked(
                "BRIDGE_CMD_NOT_ALLOWED",
                "Bridge command '$cmdHead' is not in safe allowlist."
            )
        }

        return BridgeDecision.Approved(
            sanitizedCommand = cleanCmd,
            targetDeviceId = devId
        )
    }
}
