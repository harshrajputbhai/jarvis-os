package com.jarvis.os.modules.study

data class StudyCard(
    val id: String,
    val topic: String,
    val prompt: String,
    val answer: String,
    val masteryScore: Int = 0,
    val reviewCount: Int = 0
)

class KnowledgeStudyEngine {
    private val cards = LinkedHashMap<String, StudyCard>()

    fun addOrUpdateCard(id: String, topic: String, prompt: String, answer: String): StudyCard? {
        val cleanId = id.trim()
        if (cleanId.isEmpty() || prompt.isBlank() || answer.isBlank()) return null
        val prev = cards[cleanId]
        val card = StudyCard(
            id = cleanId,
            topic = topic.trim().ifEmpty { "General" },
            prompt = prompt.trim(),
            answer = answer.trim(),
            masteryScore = prev?.masteryScore ?: 0,
            reviewCount = prev?.reviewCount ?: 0
        )
        cards[cleanId] = card
        return card
    }

    fun recordRecallResult(cardId: String, recalledCorrectly: Boolean): StudyCard? {
        val existing = cards[cardId.trim()] ?: return null
        val nextScore = if (recalledCorrectly) {
            (existing.masteryScore + 25).coerceIn(0, 100)
        } else {
            (existing.masteryScore - 20).coerceIn(0, 100)
        }
        val updated = existing.copy(
            masteryScore = nextScore,
            reviewCount = existing.reviewCount + 1
        )
        cards[existing.id] = updated
        return updated
    }

    fun dueForReview(limit: Int = 10): List<StudyCard> =
        cards.values
            .sortedWith(compareBy<StudyCard> { it.masteryScore }.thenBy { it.reviewCount })
            .take(limit.coerceAtLeast(1))
}
