package com.jarvis.os

import com.jarvis.os.modules.automation.AutomationRule
import com.jarvis.os.modules.automation.AutomationRuleEngine
import com.jarvis.os.modules.automation.AutomationRunOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6AutomationTest {
    @Test
    fun automationEngine_evaluatesConditionsEnforcesAccessAndAudits() {
        val engine = AutomationRuleEngine()
        assertTrue(
            engine.registerRule(
                AutomationRule(
                    ruleId = "r_health_nav",
                    name = "Open Health on Boot Check",
                    triggerEvent = "BOOT_CHECK",
                    conditionExpr = "expr:access.level>=25",
                    targetAction = "navigate:health",
                    enabled = true,
                    dryRunOnly = true
                )
            )
        )

        val skipped = engine.evaluateTrigger("BOOT_CHECK", accessLevel = 10)
        assertEquals(1, skipped.size)
        assertTrue(skipped.first() is AutomationRunOutcome.Skipped)

        val executed = engine.evaluateTrigger("BOOT_CHECK", accessLevel = 30)
        assertEquals(1, executed.size)
        assertTrue(executed.first() is AutomationRunOutcome.Executed)
        assertTrue(engine.auditValid())
    }
}
