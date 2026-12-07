package com.jarvis.os

import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.palette.CommandPaletteEngine
import com.jarvis.os.modules.palette.PaletteExecutionResult
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandPaletteTest {
    @Test
    fun commandPalette_executesPrefixedActionsAndFallsBackToOfflineSearch() {
        val repo = NotesAndTasksRepository().apply {
            upsertNote("n1", "Kernel Roadmap", "Build offline engine cleanly", listOf("arch"))
        }
        val study = KnowledgeStudyEngine()

        assertTrue(CommandPaletteEngine.suggest("health").isNotEmpty())

        val actionOut = CommandPaletteEngine.executeInput(
            rawInput = "> navigate:health",
            dailyRepo = repo,
            studyEngine = study,
            accessLevel = 25
        )
        assertTrue(actionOut is PaletteExecutionResult.ActionExecuted)
        val exec = (actionOut as PaletteExecutionResult.ActionExecuted).actionResult
        assertTrue(exec is ActionExecutionResult.Allowed)

        val searchOut = CommandPaletteEngine.executeInput(
            rawInput = "kernel",
            dailyRepo = repo,
            studyEngine = study
        )
        assertTrue(searchOut is PaletteExecutionResult.SearchResults)
        assertEquals(1, (searchOut as PaletteExecutionResult.SearchResults).hits.size)
    }
}
