package com.jarvis.os.engine.actions

enum class RiskTier(val minRequiredLevel: Int) {
    LOW(0),
    MEDIUM(31),
    HIGH(61),
    MAX(86)
}

enum class ActionOrigin {
    USER,
    RULE,
    AI,
    MODULE,
    PC,
    AUTOMATION
}

data class TypedAction(
    val actionId: String,
    val schemaVersion: Int = 1,
    val requestId: String,
    val params: Map<String, String> = emptyMap(),
    val riskTier: RiskTier = RiskTier.LOW,
    val requiredCapabilities: Set<String> = emptySet(),
    val origin: ActionOrigin = ActionOrigin.USER,
    val dryRun: Boolean = false
)

sealed class ActionExecutionResult {
    data class Allowed(
        val requestId: String,
        val actionId: String,
        val message: String,
        val dryRun: Boolean = false
    ) : ActionExecutionResult()

    data class Denied(
        val requestId: String,
        val actionId: String,
        val reasonCode: String,
        val message: String
    ) : ActionExecutionResult()
}

object ActionEngine {
    private val allowedActionPrefixes = setOf("navigate:", "module.", "sys.")

    fun parseActionString(
        rawAction: String,
        requestId: String,
        origin: ActionOrigin = ActionOrigin.USER,
        dryRun: Boolean = false
    ): TypedAction? {
        val trimmed = rawAction.trim()
        if (trimmed.isEmpty() || trimmed.length > 160) return null
        if (allowedActionPrefixes.none { trimmed.startsWith(it) }) return null

        val tier = when {
            trimmed.startsWith("sys.") -> RiskTier.MEDIUM
            trimmed.startsWith("module.") -> RiskTier.LOW
            else -> RiskTier.LOW
        }
        return TypedAction(
            actionId = trimmed,
            requestId = requestId,
            riskTier = tier,
            origin = origin,
            dryRun = dryRun
        )
    }

    fun authorizeAndExecute(
        action: TypedAction,
        availableCapabilities: Set<String>,
        accessLevel: Int,
        confirmedHighRisk: Boolean = false
    ): ActionExecutionResult {
        if (action.schemaVersion != 1) {
            return ActionExecutionResult.Denied(
                requestId = action.requestId,
                actionId = action.actionId,
                reasonCode = "ACTION_UNSUPPORTED_VERSION",
                message = "Unsupported action schema version ${action.schemaVersion}."
            )
        }

        if (allowedActionPrefixes.none { action.actionId.startsWith(it) }) {
            return ActionExecutionResult.Denied(
                requestId = action.requestId,
                actionId = action.actionId,
                reasonCode = "ACTION_NOT_REGISTERED",
                message = "Action '${action.actionId}' is not in registered Phase 0 allowlist."
            )
        }

        val missingCaps = action.requiredCapabilities.filterNot { it in availableCapabilities }
        if (missingCaps.isNotEmpty()) {
            return ActionExecutionResult.Denied(
                requestId = action.requestId,
                actionId = action.actionId,
                reasonCode = "LOCKED_CAPABILITY",
                message = "Missing required capabilities: ${missingCaps.joinToString(", ")}."
            )
        }

        if (accessLevel < action.riskTier.minRequiredLevel) {
            return ActionExecutionResult.Denied(
                requestId = action.requestId,
                actionId = action.actionId,
                reasonCode = "LOCKED_ACCESS_LEVEL",
                message = "Requires access level >= ${action.riskTier.minRequiredLevel} (current: $accessLevel)."
            )
        }

        if ((action.riskTier == RiskTier.HIGH || action.riskTier == RiskTier.MAX) && !confirmedHighRisk) {
            return ActionExecutionResult.Denied(
                requestId = action.requestId,
                actionId = action.actionId,
                reasonCode = "APPROVAL_REQUIRED",
                message = "Explicit confirmation required for ${action.riskTier.name} risk action."
            )
        }

        return ActionExecutionResult.Allowed(
            requestId = action.requestId,
            actionId = action.actionId,
            message = if (action.dryRun) {
                "Dry-run passed for '${action.actionId}'."
            } else {
                "Executed '${action.actionId}'."
            },
            dryRun = action.dryRun
        )
    }
}
