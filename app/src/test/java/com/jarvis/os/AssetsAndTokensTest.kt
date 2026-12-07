package com.jarvis.os

import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.engine.atoms.AtomTreeEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetsAndTokensTest {
    @Test
    fun homeAtomsJson_parsesAndEvaluatesAccessRules() {
        val rawJson = """
            {
              "schema_version": 1,
              "screen": "home",
              "atoms": [
                {
                  "id": "home.ai.button",
                  "type": "button",
                  "order": 1,
                  "visible": "expr:true",
                  "enabled": "expr:true",
                  "props": {"label": "Open AI Console"},
                  "action": "navigate:ai"
                },
                {
                  "id": "home.health.button",
                  "type": "button",
                  "order": 3,
                  "visible": "expr:true",
                  "enabled": "expr:access.level>=20",
                  "props": {"label": "Inspect System Health"},
                  "action": "navigate:health"
                }
              ]
            }
        """.trimIndent()

        val parsed = AtomJsonParser.parseScreenAtoms(rawJson)
        assertTrue(parsed is AtomParseResult.Success)
        val success = parsed as AtomParseResult.Success
        assertEquals("home", success.screen)
        assertEquals(2, success.atoms.size)

        val lowAccess = AtomTreeEvaluator.evaluateAtoms(success.atoms, accessLevel = 10)
        assertTrue(lowAccess[0].enabled)
        assertEquals(false, lowAccess[1].enabled)

        val highAccess = AtomTreeEvaluator.evaluateAtoms(success.atoms, accessLevel = 25)
        assertEquals(true, highAccess[1].enabled)
    }
}
