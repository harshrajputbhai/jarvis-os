package com.jarvis.os.modules.search

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.services.security.SecretRedactor

enum class SearchHitKind {
    NOTE,
    TASK,
    STUDY_CARD
}

data class LocalSearchHit(
    val kind: SearchHitKind,
    val id: String,
    val title: String,
    val snippet: String,
    val score: Int
)

object LocalSearchIndex {
    fun searchAll(
        rawQuery: String,
        dailyRepo: NotesAndTasksRepository,
        studyEngine: KnowledgeStudyEngine,
        limit: Int = 15
    ): List<LocalSearchHit> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val hits = ArrayList<LocalSearchHit>()

        dailyRepo.searchNotes(q).forEach { note ->
            val score = if (note.title.lowercase().contains(q)) 100 else 60
            hits.add(
                LocalSearchHit(
                    kind = SearchHitKind.NOTE,
                    id = note.id,
                    title = SecretRedactor.redact(note.title),
                    snippet = SecretRedactor.redact(note.body.take(120)),
                    score = score
                )
            )
        }

        dailyRepo.listTasks(includeCompleted = true)
            .filter { it.title.lowercase().contains(q) }
            .forEach { task ->
                hits.add(
                    LocalSearchHit(
                        kind = SearchHitKind.TASK,
                        id = task.id,
                        title = SecretRedactor.redact(task.title),
                        snippet = if (task.completed) "Status: Completed" else "Status: Pending (P${task.priority})",
                        score = 85
                    )
                )
            }

        studyEngine.dueForReview(limit = 100)
            .filter {
                it.topic.lowercase().contains(q) ||
                    it.prompt.lowercase().contains(q) ||
                    it.answer.lowercase().contains(q)
            }
            .forEach { card ->
                val score = if (card.prompt.lowercase().contains(q)) 90 else 65
                hits.add(
                    LocalSearchHit(
                        kind = SearchHitKind.STUDY_CARD,
                        id = card.id,
                        title = "[${card.topic}] ${card.prompt.take(60)}",
                        snippet = SecretRedactor.redact(card.answer.take(120)),
                        score = score
                    )
                )
            }

        return hits
            .sortedByDescending { it.score }
            .take(limit.coerceAtLeast(1))
    }
}
