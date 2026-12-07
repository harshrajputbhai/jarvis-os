package com.jarvis.os

import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.modules.voice.VoiceCommandRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3And4FoundationTest {
    @Test
    fun studyEngine_addsCardsTracksMasteryAndRedactsSecrets() {
        val engine = KnowledgeStudyEngine()
        val card = engine.addOrUpdateCard(
            id = "c1",
            topic = "OS Architecture",
            prompt = "What is capability gating?",
            answer = "token=hidden_secret Restricting actions by capability, level, and risk."
        )
        assertNotNull(card)
        assertFalse(card!!.answer.contains("hidden_secret"))
        assertTrue(card.answer.contains("[REDACTED]"))

        val updated = engine.recordRecallResult("c1", recalledCorrectly = true)
        assertEquals(25, updated?.masteryScore)
        assertEquals(1, engine.dueForReview().size)
        assertEquals(1, engine.searchByTopic("capability").size)
    }

    @Test
    fun voiceRouter_routesKnownNavigationAndRedactsTranscript() {
        val routed = VoiceCommandRouter.route("api_key=xyz999 open health screen")
        assertFalse(routed.sanitizedTranscript.contains("xyz999"))
        assertTrue(routed.sanitizedTranscript.contains("[REDACTED]"))
        assertEquals("NAVIGATE_HEALTH", routed.intentName)
        assertNotNull(routed.action)
        assertEquals("navigate:health", routed.action?.actionId)
    }
}
