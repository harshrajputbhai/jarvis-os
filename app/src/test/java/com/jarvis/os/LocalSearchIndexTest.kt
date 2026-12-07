package com.jarvis.os

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.search.LocalSearchIndex
import com.jarvis.os.modules.search.SearchHitKind
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSearchIndexTest {
    @Test
    fun localSearchIndex_ranksMatchingNotesTasksAndStudyCards() {
        val repo = NotesAndTasksRepository().apply {
            upsertNote("n1", "Security Audit", "Verify AuditChain hashes regularly", listOf("sec"))
            addTask("t1", "Run security check", priority = 1)
        }
        val study = KnowledgeStudyEngine().apply {
            addOrUpdateCard("c1", "Security", "What is AuditChain?", "Tamper-evident hash chain.")
        }

        val results = LocalSearchIndex.searchAll("security", repo, study)
        assertEquals(3, results.size)
        assertEquals(SearchHitKind.NOTE, results.first().kind)
        assertTrue(results.any { it.kind == SearchHitKind.TASK })
        assertTrue(results.any { it.kind == SearchHitKind.STUDY_CARD })
    }
}
