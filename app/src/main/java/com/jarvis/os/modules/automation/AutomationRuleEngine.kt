package com.jarvis.os.modules.automation

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.engine.atoms.SafeExpressionEvaluator
import com.jarvis.os.services.security.AuditChain

data class AutomationRule(
    val ruleId: String,
    val name: String,
    val triggerEvent: String,
    val conditionExpr: String = "expr:true",
    val targetAction: String,
    val enabled: Boolean = true,
    val dryRunOnly: Boolean = true
)

sealed class AutomationRunOutcome {
    data class Executed(val ruleId: String, val message: String, val dryRun: Boolean) : AutomationRunOutcome()
    data class Skipped(val ruleId: String, val reason: String) : AutomationRunOutcome()
    data class Blocked(val ruleId: String, val reasonCode: String, val reason: String) : AutomationRunOutcome()
}

class AutomationRuleEngine(
    private val auditChain: AuditChain = AuditChain()
) {
    private val rules = LinkedHashMap<String, AutomationRule>()

    fun registerRule(rule: AutomationRule): Boolean {
        val cleanId = rule.ruleId.trim()
        if (cleanId.isEmpty() || rule.triggerEvent.isBlank() || rule.targetAction.isBlank()) {
            return false
        }
        rules[cleanId] = rule.copy(ruleId = cleanId)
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
        val matching = rules.values.filter { it.triggerEvent.equals(eventName.trim(), ignoreCase = true) }
        return matching.map { rule ->
            if (!rule.enabled) {
                return@map AutomationRunOutcome.Skipped(rule.ruleId, "Rule is disabled.")
            }
            val condPass = SafeExpressionEvaluator.evaluate(
                expr = rule.conditionExpr,
                capabilities = capabilities,
                accessLevel = accessLevel,
                flags = flags
            )
            if (!condPass) {
                return@map AutomationRunOutcome.Skipped(rule.ruleId, "Condition evaluated to false.")
            }
            val typedAction = ActionEngine.parseActionString(
                rawAction = rule.targetAction,
                requestId = "auto_${rule.ruleId}_${System.currentTimeMillis()}",
                origin = ActionOrigin.AUTOMATION,
                dryRun = rule.dryRunOnly
            ) ?: return@map AutomationRunOutcome.Blocked(
                rule.ruleId,
                "AUTO_UNREGISTERED_ACTION",
                "Action '${rule.targetAction}' is not registered."
            )

            val execResult = ActionEngine.authorizeAndExecute(
                action = typedAction,
                availableCapabilities = capabilities,
                accessLevel = accessLevel,
                highRiskConfirmed = highRiskConfirmed
            )
            when (execResult) {
                is ActionExecutionResult.Allowed -> {
                    auditChain.append("AUTO_RULE_ALLOWED", "rule=${rule.ruleId} action=${typedAction.actionId}")
                    AutomationRunOutcome.Executed(rule.ruleId, execResult.message, rule.dryRunOnly)
                }
                is ActionExecutionResult.Denied -> {
                    auditChain.append(
                        "AUTO_RULE_DENIED",
                        "rule=${rule.ruleId} action=${typedAction.actionId} code=${execResult.reasonCode}"
                    )
                    AutomationRunOutcome.Blocked(rule.ruleId, execResult.reasonCode, execResult.message)
                }
            }
        }
    }

    fun auditValid(): Boolean = auditChain.verifyChain()
}
