package com.jarvis.os

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.storage.PersistentStorageEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class PersistentStorageTest {
    @Test
    fun persistentStorage_savesAndRestoresNotesAndTasksAcrossInstances() {
        val tempDir = Files.createTempDirectory("jarvis_storage_test").toFile()
        val storage = PersistentStorageEngine(tempDir)

        val repo1 = NotesAndTasksRepository().apply {
            upsertNote("n1", "Architecture", "Offline first JSON store", listOf("core", "storage"))
            addTask("t1", "Verify persistence", priority = 1)
            toggleTask("t1")
        }
        assertTrue(storage.saveDailyState(repo1))

        val repo2 = NotesAndTasksRepository()
        assertTrue(storage.restoreDailyState(repo2))

        val restoredNotes = repo2.searchNotes("Architecture")
        assertEquals(1, restoredNotes.size)
        assertEquals(listOf("core", "storage"), restoredNotes.first().tags)

        val restoredTasks = repo2.listTasks(includeCompleted = true)
        assertEquals(1, restoredTasks.size)
        assertTrue(restoredTasks.first().completed)
    }
}
