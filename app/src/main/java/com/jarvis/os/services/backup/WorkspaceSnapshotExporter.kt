package com.jarvis.os.services.backup

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.services.security.SecretRedactor
import org.json.JSONArray
import org.json.JSONObject

object WorkspaceSnapshotExporter {
    fun exportToJson(
        dailyRepo: NotesAndTasksRepository,
        habitEngine: HabitTrackerEngine,
        budgetEngine: BudgetLedgerEngine,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("schema_version", 1)
        root.put("exported_at_ms", exportedAtEpochMs)

        val notesArr = JSONArray()
        dailyRepo.searchNotes("").forEach { n ->
            notesArr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", SecretRedactor.redact(n.title))
                    .put("body", SecretRedactor.redact(n.body))
            )
        }
        root.put("notes", notesArr)

        val tasksArr = JSONArray()
        dailyRepo.listTasks(includeCompleted = true).forEach { t ->
            tasksArr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", SecretRedactor.redact(t.title))
                    .put("completed", t.completed)
                    .put("priority", t.priority)
            )
        }
        root.put("tasks", tasksArr)

        val habitsArr = JSONArray()
        habitEngine.listHabits().forEach { h ->
            habitsArr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("title", SecretRedactor.redact(h.title))
                    .put("completed_days_count", h.completedDayIndices.size)
            )
        }
        root.put("habits", habitsArr)

        val budget = budgetEngine.summary()
        root.put(
            "budget_summary",
            JSONObject()
                .put("total_income", budget.totalIncome)
                .put("total_expense", budget.totalExpense)
                .put("net_balance", budget.netBalance)
                .put("over_budget", budget.overBudget)
        )

        return root.toString(2)
    }

    fun isValidSnapshot(rawJson: String): Boolean {
        if (rawJson.isBlank() || rawJson.length > 512_000) return false
        return try {
            val obj = JSONObject(rawJson)
            obj.optInt("schema_version", -1) >= 1 &&
                obj.has("notes") &&
                obj.has("tasks") &&
                obj.has("habits") &&
                obj.has("budget_summary")
        } catch (_: Exception) {
            false
        }
    }
}
