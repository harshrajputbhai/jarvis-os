package com.jarvis.os

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2DailyModulesTest {
    @Test
    fun notesAndTasks_crudSearchRedactionAndToggleWork() {
        val repo = NotesAndTasksRepository()
        val note = repo.upsertNote(
            id = "n1",
            rawTitle = "Blueprint Checklist",
            rawBody = "token=secret_note_token verify phase 1",
            tags = listOf("Blueprint", "AI")
        )
        assertNotNull(note)
        assertFalse(note!!.body.contains("secret_note_token"))
        assertTrue(note.body.contains("[REDACTED]"))
        assertEquals(1, repo.searchNotes("blueprint").size)

        val t1 = repo.addTask("t1", "Finish Phase 1 wiring", priority = 1)
        val t2 = repo.addTask("t2", "Review CI logs", priority = 2)
        assertNotNull(t1)
        assertNotNull(t2)
        assertEquals(2, repo.listTasks().size)

        val toggled = repo.toggleTask("t1")
        assertTrue(toggled?.completed == true)
        assertEquals(1, repo.listTasks(includeCompleted = false).size)
    }
}
