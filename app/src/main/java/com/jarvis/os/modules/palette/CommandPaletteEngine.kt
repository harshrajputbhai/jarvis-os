package com.jarvis.os.modules.palette

import com.jarvis.os.engine.actions.ActionEngine
import com.jarvis.os.engine.actions.ActionExecutionResult
import com.jarvis.os.engine.actions.ActionOrigin
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.search.LocalSearchHit
import com.jarvis.os.modules.search.LocalSearchIndex
import com.jarvis.os.modules.study.KnowledgeStudyEngine

data class PaletteCommandItem(
    val id: String,
    val label: String,
    val category: String,
    val rawAction: String
)

sealed class PaletteExecutionResult {
    data class ActionExecuted(val actionResult: ActionExecutionResult) : PaletteExecutionResult()
    data class SearchResults(val query: String, val hits: List<LocalSearchHit>) : PaletteExecutionResult()
}

object CommandPaletteEngine {
    private val builtInCommands = listOf(
        PaletteCommandItem("cmd.home", "Go to Home Shell", "Navigation", "navigate:home"),
        PaletteCommandItem("cmd.ai", "Open Offline AI Console", "Navigation", "navigate:ai"),
        PaletteCommandItem("cmd.daily", "Open Daily Workspace", "Navigation", "navigate:daily"),
        PaletteCommandItem("cmd.health", "Inspect System Health", "Diagnostics", "navigate:health"),
        PaletteCommandItem("cmd.modules", "Open Phases 3-6 Modules", "Navigation", "navigate:modules")
    )

    fun suggest(filter: String): List<PaletteCommandItem> {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) return builtInCommands
        return builtInCommands.filter {
            it.label.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.rawAction.lowercase().contains(q)
        }
    }

    fun executeInput(
        rawInput: String,
        dailyRepo: NotesAndTasksRepository,
        studyEngine: KnowledgeStudyEngine,
        capabilities: Set<String> = emptySet(),
        accessLevel: Int = 20
    ): PaletteExecutionResult {
        val trimmed = rawInput.trim()
        if (trimmed.startsWith(">")) {
            val actionStr = trimmed.removePrefix(">").trim()
            val typed = ActionEngine.parseActionString(
                rawAction = actionStr,
                requestId = "palette_${System.currentTimeMillis()}",
                origin = ActionOrigin.USER,
                dryRun = false
            )
            val result = if (typed == null) {
                ActionExecutionResult.Denied(
                    actionId = actionStr,
                    reasonCode = "ACTION_NOT_ALLOWLISTED",
                    message = "Palette action '$actionStr' is not allowlisted."
                )
            } else {
                ActionEngine.authorizeAndExecute(
                    action = typed,
                    availableCapabilities = capabilities,
                    accessLevel = accessLevel
                )
            }
            return PaletteExecutionResult.ActionExecuted(result)
        }

        val hits = LocalSearchIndex.searchAll(
            rawQuery = trimmed,
            dailyRepo = dailyRepo,
            studyEngine = studyEngine
        )
        return PaletteExecutionResult.SearchResults(query = trimmed, hits = hits)
    }
}
