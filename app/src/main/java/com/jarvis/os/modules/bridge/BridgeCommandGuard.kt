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
    data class Approved(val targetDeviceId: String, val sanitizedCommand: String) : BridgeDecision()
    data class Blocked(val code: String, val reason: String) : BridgeDecision()
}

object BridgeCommandGuard {
    private val allowedCommands = setOf("ping", "status", "sync_notes", "list_tasks")

    fun evaluate(message: BridgeMessage): BridgeDecision {
        if (message.deviceId.isBlank()) {
            return BridgeDecision.Blocked("BRIDGE_NO_DEVICE", "Target device ID missing.")
        }
        if (!message.pairedTrusted) {
            return BridgeDecision.Blocked("BRIDGE_UNPAIRED", "Device is not paired as trusted.")
        }
        if (message.riskTier == ActionRiskTier.HIGH || message.riskTier == ActionRiskTier.MAX) {
            return BridgeDecision.Blocked("BRIDGE_HIGH_RISK", "High-risk bridge commands are blocked by default.")
        }
        val cleanCmd = SecretRedactor.redact(message.command.trim().lowercase())
        if (cleanCmd !in allowedCommands) {
            return BridgeDecision.Blocked("BRIDGE_CMD_BLOCKED", "Command '$cleanCmd' is not allowlisted.")
        }
        return BridgeDecision.Approved(targetDeviceId = message.deviceId.trim(), sanitizedCommand = cleanCmd)
    }
}
