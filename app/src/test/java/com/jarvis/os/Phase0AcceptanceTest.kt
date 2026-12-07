package com.jarvis.os

import com.jarvis.os.engine.atoms.AtomJsonParser
import com.jarvis.os.engine.atoms.AtomOverridePatch
import com.jarvis.os.engine.atoms.AtomOverrideStore
import com.jarvis.os.engine.atoms.AtomParseResult
import com.jarvis.os.engine.atoms.AtomTreeEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0AcceptanceTest {
    @Test
    fun atomOverride_appliesAndRevertsCleanly() {
        val raw = """
            {
              "schema_version": 1,
              "screen": "home",
              "atoms": [
                {
                  "id": "home.header.title",
                  "type": "text",
                  "order": 1,
                  "props": {"text": "JARVIS OS"}
                }
              ]
            }
        """.trimIndent()

        val parsed = AtomJsonParser.parseScreenAtoms(raw) as AtomParseResult.Success
        val store = AtomOverrideStore()

        store.applyOverride(
            AtomOverridePatch(
                atomId = "home.header.title",
                visibleOverride = false,
                propsOverride = mapOf("text" to "OVERRIDDEN")
            )
        )

        val overriddenAtoms = store.applyToAtoms(parsed.atoms)
        assertEquals("OVERRIDDEN", overriddenAtoms.first().props["text"])
        val evalHidden = AtomTreeEvaluator.evaluateAtoms(overriddenAtoms)
        assertFalse(evalHidden.first().visible)

        assertTrue(store.revertAtom("home.header.title"))
        val revertedAtoms = store.applyToAtoms(parsed.atoms)
        assertEquals("JARVIS OS", revertedAtoms.first().props["text"])
        val evalVisible = AtomTreeEvaluator.evaluateAtoms(revertedAtoms)
        assertTrue(evalVisible.first().visible)
    }
}
