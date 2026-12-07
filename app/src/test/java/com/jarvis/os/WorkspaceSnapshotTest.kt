package com.jarvis.os

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.services.backup.WorkspaceSnapshotExporter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceSnapshotTest {
    @Test
    fun workspaceSnapshotExporter_buildsValidRedactedJsonSnapshot() {
        val daily = NotesAndTasksRepository().apply {
            upsertNote("n1", "Kernel Note", "token=abc123secret", listOf("os"))
            addTask("t1", "Audit bundle", priority = 1)
        }
        val habits = HabitTrackerEngine().apply {
            createHabit("h1", "Code Review")
            markCompleted("h1", 5)
        }
        val budget = BudgetLedgerEngine(monthlyExpenseLimit = 2000.0).apply {
            recordEntry("b1", LedgerEntryType.INCOME, "Grant", 3000.0)
            recordEntry("b2", LedgerEntryType.EXPENSE, "Books", 450.0)
        }

        val json = WorkspaceSnapshotExporter.exportToJson(daily, habits, budget, exportedAtEpochMs = 123456L)
        assertTrue(WorkspaceSnapshotExporter.isValidSnapshot(json))
        assertFalse(json.contains("abc123secret"))
        assertFalse(WorkspaceSnapshotExporter.isValidSnapshot("{invalid-json"))
    }
}
