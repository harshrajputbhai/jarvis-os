package com.jarvis.os.modules.automation

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.atoms.SafeExpressionEvaluator

data class AutomationRule(
    val ruleId: String,
    val name: String,
    val triggerEvent: String,
    val conditionExpr: String = "expr:true",
    val targetAction: String,
    val dryRunOnly: Boolean = true,
    val enabled: Boolean = true
)

data class AutomationRunOutcome(
    val ruleId: String,
    val conditionMatched: Boolean,
    val executionResult: ActionExecutionResult?
)

class AutomationRuleEngine {
    private val rules = LinkedHashMap<String, AutomationRule>()

    fun registerRule(rule: AutomationRule): Boolean {
        val cleanId = rule.ruleId.trim()
        if (cleanId.isEmpty() || rule.name.isBlank() || rule.triggerEvent.isBlank() || rule.targetAction.isBlank()) {
            return false
        }
        rules[cleanId] = rule.copy(
            ruleId = cleanId,
            triggerEvent = rule.triggerEvent.trim(),
            targetAction = rule.targetAction.trim()
        )
        return true
    }

    fun listRules(): List<AutomationRule> = rules.values.toList()

    fun evaluateTrigger(
        eventName: String,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 0,
        flags: Map<String, Boolean> = emptyMap(),
        highRiskConfirmed: Boolean = false
    ): List<AutomationRunOutcome> {
        val targetEvent = eventName.trim()
        if (targetEvent.isEmpty()) return emptyList()

        return rules.values
            .filter { it.enabled && it.triggerEvent.equals(targetEvent, ignoreCase = true) }
            .map { rule ->
                val matched = SafeExpressionEvaluator.evaluate(
                    expr = rule.conditionExpr,
                    capabilities = capabilities,
                    accessLevel = accessLevel,
                    flags = flags
                )
                if (!matched) {
                    AutomationRunOutcome(ruleId = rule.ruleId, conditionMatched = false, executionResult = null)
                } else {
                    val typed = ActionEngine.parseActionString(
                        rawAction = rule.targetAction,
                        requestId = "auto_${rule.ruleId}_${System.currentTimeMillis()}",
                        origin = ActionOrigin.AUTOMATION,
                        dryRun = rule.dryRunOnly
                    )
                    val exec = if (typed == null) {
                        ActionExecutionResult.Denied(
                            actionId = rule.targetAction,
                            reasonCode = "ACTION_NOT_ALLOWLISTED",
                            message = "Automation target '${rule.targetAction}' is not allowlisted."
                        )
                    } else {
                        ActionEngine.authorizeAndExecute(
                            action = typed,
                            availableCapabilities = capabilities,
                            accessLevel = accessLevel,
                            highRiskConfirmed = highRiskConfirmed
                        )
                    }
                    AutomationRunOutcome(ruleId = rule.ruleId, conditionMatched = true, executionResult = exec)
                }
            }
    }
}
