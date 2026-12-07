package com.jarvis.os.engine.actions

enum class ActionRiskTier {
    LOW,
    MEDIUM,
    HIGH,
    MAX
}

enum class ActionOrigin {
    USER,
    AI,
    AUTOMATION,
    BRIDGE
}

data class TypedAction(
    val actionId: String,
    val requestId: String,
    val riskTier: ActionRiskTier = ActionRiskTier.LOW,
    val requiredCapability: String? = null,
    val minAccessLevel: Int = 0,
    val origin: ActionOrigin = ActionOrigin.USER,
    val dryRun: Boolean = false
)

sealed class ActionExecutionResult {
    data class Allowed(val actionId: String, val message: String, val dryRun: Boolean) : ActionExecutionResult()
    data class Denied(val actionId: String, val reasonCode: String, val message: String) : ActionExecutionResult()
}

object ActionEngine {
    private val allowedActions = setOf(
        "navigate:home",
        "navigate:ai",
        "navigate:daily",
        "navigate:modules",
        "navigate:health"
    )

    fun parseActionString(
        rawAction: String,
        requestId: String,
        origin: ActionOrigin = ActionOrigin.USER,
        dryRun: Boolean = false
    ): TypedAction? {
        val cleaned = rawAction.trim()
        if (cleaned !in allowedActions) return null
        val minLvl = when (cleaned) {
            "navigate:health" -> 20
            "navigate:daily", "navigate:modules" -> 10
            else -> 0
        }
        val risk = if (origin == ActionOrigin.AI && !dryRun) ActionRiskTier.MEDIUM else ActionRiskTier.LOW
        return TypedAction(
            actionId = cleaned,
            requestId = requestId,
            riskTier = risk,
            minAccessLevel = minLvl,
            origin = origin,
            dryRun = dryRun
        )
    }

    fun authorizeAndExecute(
        action: TypedAction,
        availableCapabilities: Set<String>,
        accessLevel: Int,
        highRiskConfirmed: Boolean = false
    ): ActionExecutionResult {
        if (action.actionId !in allowedActions) {
            return ActionExecutionResult.Denied(
                action.actionId,
                "ACTION_NOT_ALLOWLISTED",
                "Action '${action.actionId}' is not permitted."
            )
        }
        if (action.requiredCapability != null && action.requiredCapability !in availableCapabilities) {
            return ActionExecutionResult.Denied(
                action.actionId,
                "CAPABILITY_MISSING",
                "Missing capability '${action.requiredCapability}'."
            )
        }
        if (accessLevel < action.minAccessLevel) {
            return ActionExecutionResult.Denied(
                action.actionId,
                "ACCESS_LEVEL_LOW",
                "Access level $accessLevel < required ${action.minAccessLevel}."
            )
        }
        if ((action.riskTier == ActionRiskTier.HIGH || action.riskTier == ActionRiskTier.MAX) && !highRiskConfirmed) {
            return ActionExecutionResult.Denied(
                action.actionId,
                "HIGH_RISK_UNCONFIRMED",
                "Confirmation required for ${action.riskTier} action."
            )
        }
        val prefix = if (action.dryRun) "[DRY-RUN] " else ""
        return ActionExecutionResult.Allowed(
            actionId = action.actionId,
            message = "${prefix}Executed ${action.actionId} (req=${action.requestId})",
            dryRun = action.dryRun
        )
    }
}
