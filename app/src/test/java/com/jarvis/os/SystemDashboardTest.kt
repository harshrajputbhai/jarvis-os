package com.jarvis.os

import com.jarvis.os.modules.clipboard.ClipboardVaultEngine
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.modules.media.AmbientTrack
import com.jarvis.os.modules.media.MediaCueController
import com.jarvis.os.services.notifications.AlertPriority
import com.jarvis.os.services.notifications.NotificationGuard
import com.jarvis.os.services.orchestration.AppServicesCoordinator
import com.jarvis.os.services.orchestration.SystemDashboardAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SystemDashboardTest {
    @Test
    fun systemDashboardAggregator_unifiesAllSubsystemsCleanly() {
        val coord = AppServicesCoordinator().apply { seedDefaultStudyCards() }
        val daily = NotesAndTasksRepository().apply {
            upsertNote("n1", "Arch", "Clean modular layout")
            addTask("t1", "Run external AI audit")
        }
        val habits = HabitTrackerEngine().apply { createHabit("h1", "Daily Build") }
        val budget = BudgetLedgerEngine().apply {
            recordEntry("b1", LedgerEntryType.INCOME, "Budget", 5000.0)
        }
        val clips = ClipboardVaultEngine().apply {
            recordClip("c1", "sh scripts/run_all_checks.sh")
            togglePin("c1")
        }
        val alerts = NotificationGuard().apply {
            dispatch("a1", "Ready", "Repo bundle ready", AlertPriority.NORMAL, nowMs = 1000L)
        }
        val media = MediaCueController().apply { playTrack(AmbientTrack.RAIN_SOFT) }

        val summary = SystemDashboardAggregator.summarize(
            coordinator = coord,
            dailyRepo = daily,
            habitEngine = habits,
            budgetEngine = budget,
            clipboardVault = clips,
            notificationGuard = alerts,
            mediaController = media
        )

        assertEquals(1, summary.notesCount)
        assertEquals(1, summary.openTasksCount)
        assertEquals(2, summary.dueStudyCardsCount)
        assertEquals(1, summary.habitsCount)
        assertEquals(5000.0, summary.netBudgetBalance, 0.001)
        assertFalse(summary.overBudget)
        assertEquals(1, summary.pinnedClipsCount)
        assertEquals(1, summary.recentAlertsCount)
        assertEquals("Soft Rain", summary.activeAudioTrack)
    }
}
