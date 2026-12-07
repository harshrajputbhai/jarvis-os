package com.jarvis.os.modules.study

import com.jarvis.os.services.security.SecretRedactor

data class StudyCard(
    val id: String,
    val topic: String,
    val prompt: String,
    val answer: String,
    val masteryScore: Int = 0
)

class KnowledgeStudyEngine {
    private val cards = LinkedHashMap<String, StudyCard>()

    fun addOrUpdateCard(id: String, topic: String, prompt: String, answer: String): StudyCard? {
        val cleanId = id.trim()
        val cleanTopic = SecretRedactor.redact(topic.trim()).take(80)
        val cleanPrompt = SecretRedactor.redact(prompt.trim()).take(600)
        val cleanAnswer = SecretRedactor.redact(answer.trim()).take(1200)
        if (cleanId.isEmpty() || cleanPrompt.isEmpty() || cleanAnswer.isEmpty()) return null

        val existingScore = cards[cleanId]?.masteryScore ?: 0
        val card = StudyCard(
            id = cleanId,
            topic = cleanTopic.ifEmpty { "general" },
            prompt = cleanPrompt,
            answer = cleanAnswer,
            masteryScore = existingScore
        )
        cards[cleanId] = card
        return card
    }

    fun recordRecallResult(cardId: String, recalledCorrectly: Boolean): StudyCard? {
        val current = cards[cardId.trim()] ?: return null
        val nextScore = if (recalledCorrectly) {
            (current.masteryScore + 25).coerceAtMost(100)
        } else {
            (current.masteryScore - 20).coerceAtLeast(0)
        }
        val updated = current.copy(masteryScore = nextScore)
        cards[updated.id] = updated
        return updated
    }

    fun dueForReview(limit: Int = 10): List<StudyCard> {
        return cards.values
            .sortedBy { it.masteryScore }
            .take(limit.coerceAtLeast(1))
    }

    fun searchByTopic(query: String): List<StudyCard> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return cards.values.toList()
        return cards.values.filter {
            it.topic.lowercase().contains(q) ||
                it.prompt.lowercase().contains(q) ||
                it.answer.lowercase().contains(q)
        }
    }
}
