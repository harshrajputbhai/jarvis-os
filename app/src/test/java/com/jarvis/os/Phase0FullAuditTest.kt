package com.jarvis.os

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomOverridePatch
import com.jarvis.os.engine.atoms.AtomOverrideStore
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.engine.atoms.AtomTreeEvaluator
import com.jarvis.os.engine.atoms.SafeExpressionEvaluator
import com.jarvis.os.engine.state.OsAction
import com.jarvis.os.engine.state.StateStore
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0FullAuditTest {
    @Test
    fun fullPhase0Pipeline_parsesOverridesEvaluatesExecutesAndAudits() {
        val raw = """
            {
              "schema_version": 1,
              "screen": "home",
              "atoms": [
                {
                  "id": "home.health.btn",
                  "type": "button",
                  "order": 1,
                  "visible": "expr:true",
                  "enabled": "expr:access.level>=30",
                  "props": {"label": "Health"},
                  "action": "navigate:health"
                }
              ]
            }
        """.trimIndent()

        val parsed = AtomJsonParser.parseScreenAtoms(raw) as AtomParseResult.Success
        val overrides = AtomOverrideStore()
        overrides.applyOverride(
            AtomOverridePatch(
                atomId = "home.health.btn",
                propsOverride = mapOf("label" to "Open Health")
            )
        )
        val patched = overrides.applyToAtoms(parsed.atoms)

        val lockedEval = AtomTreeEvaluator.evaluateAtoms(patched, accessLevel = 15)
        assertFalse(lockedEval.first().enabled)

        val unlockedEval = AtomTreeEvaluator.evaluateAtoms(patched, accessLevel = 35)
        assertTrue(unlockedEval.first().enabled)
        assertEquals("Open Health", unlockedEval.first().node.props["label"])

        val store = StateStore()
        val audit = AuditChain()
        val action = ActionEngine.parseActionString("navigate:health", "req_audit_1")!!
        val exec = ActionEngine.authorizeAndExecute(action, emptySet(), accessLevel = 35)
        assertTrue(exec is ActionExecutionResult.Allowed)

        val nextState = store.dispatch(OsAction.Navigate("health"))
        audit.append("AUDIT_NAV", "token=secret_check route=${nextState.activeRoute}")

        assertEquals("health", store.state().activeRoute)
        assertTrue(audit.verifyChain())
        assertFalse(audit.snapshot().last().redactedDetail.contains("secret_check"))
    }

    @Test
    fun safeExpressionEvaluator_handlesCompoundAndOrNot() {
        val expr = "expr:and(access.level>=30,or(env.has('root'),not(flag.safe_mode==true)))"
        assertTrue(
            SafeExpressionEvaluator.evaluate(
                expr = expr,
                capabilities = emptySet(),
                accessLevel = 40,
                flags = mapOf("safe_mode" to false)
            )
        )
        assertFalse(
            SafeExpressionEvaluator.evaluate(
                expr = expr,
                capabilities = emptySet(),
                accessLevel = 40,
                flags = mapOf("safe_mode" to true)
            )
        )
    }
}
