package com.jarvis.os

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.engine.atoms.SafeExpressionEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0EngineTest {
    @Test
    fun atomParser_rejectsInvalidSchema_andAcceptsValidJson() {
        val bad = AtomJsonParser.parseScreenAtoms("""{"schema_version":99,"screen":"home","atoms":[]}""")
        assertTrue(bad is AtomParseResult.Error)

        val goodJson = """
            {
              "schema_version": 1,
              "screen": "home",
              "atoms": [
                {
                  "id": "home.title",
                  "type": "text",
                  "order": 1,
                  "props": {"text": "JARVIS OS"}
                }
              ]
            }
        """.trimIndent()
        val good = AtomJsonParser.parseScreenAtoms(goodJson)
        assertTrue(good is AtomParseResult.Success)
        assertEquals(1, (good as AtomParseResult.Success).atoms.size)
    }

    @Test
    fun safeExpressionEvaluator_checksCapabilitiesAndLevel() {
        assertTrue(SafeExpressionEvaluator.evaluate("expr:env.has('root')", capabilities = setOf("root")))
        assertFalse(SafeExpressionEvaluator.evaluate("expr:env.has('root')", capabilities = emptySet()))
        assertTrue(SafeExpressionEvaluator.evaluate("expr:access.level>=30", accessLevel = 45))
        assertFalse(SafeExpressionEvaluator.evaluate("expr:access.level>=60", accessLevel = 45))
    }

    @Test
    fun actionEngine_enforcesAllowlistAndAccessLevel() {
        val blocked = ActionEngine.parseActionString("shell:rm -rf /", requestId = "r1")
        assertEquals(null, blocked)

        val action = ActionEngine.parseActionString("sys.open_settings", requestId = "r2")!!
        val denied = ActionEngine.authorizeAndExecute(action, availableCapabilities = emptySet(), accessLevel = 10)
        assertTrue(denied is ActionExecutionResult.Denied)

        val allowed = ActionEngine.authorizeAndExecute(action, availableCapabilities = emptySet(), accessLevel = 40)
        assertTrue(allowed is ActionExecutionResult.Allowed)
    }
}
