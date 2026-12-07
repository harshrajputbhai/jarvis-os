package com.jarvis.os.services.orchestration

import com.jarvis.os.modules.clipboard.ClipboardVaultEngine
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.modules.media.MediaCueController
import com.jarvis.os.services.notifications.NotificationGuard
import com.jarvis.os.services.telemetry.DeviceTelemetryMonitor

data class MasterDashboardSummary(
    val notesCount: Int,
    val openTasksCount: Int,
    val dueStudyCardsCount: Int,
    val habitsCount: Int,
    val netBudgetBalance: Double,
    val overBudget: Boolean,
    val pinnedClipsCount: Int,
    val recentAlertsCount: Int,
    val activeAudioTrack: String,
    val telemetryLine: String
)

object SystemDashboardAggregator {
    fun summarize(
        coordinator: AppServicesCoordinator,
        dailyRepo: NotesAndTasksRepository,
        habitEngine: HabitTrackerEngine,
        budgetEngine: BudgetLedgerEngine,
        clipboardVault: ClipboardVaultEngine,
        notificationGuard: NotificationGuard,
        mediaController: MediaCueController,
        batteryPercent: Int = 80,
        isCharging: Boolean = false,
        temperatureCelsius: Float = 34.0f
    ): MasterDashboardSummary {
        val budget = budgetEngine.summary()
        val telemetry = DeviceTelemetryMonitor.assess(batteryPercent, isCharging, temperatureCelsius)
        return MasterDashboardSummary(
            notesCount = dailyRepo.searchNotes("").size,
            openTasksCount = dailyRepo.listTasks(includeCompleted = false).size,
            dueStudyCardsCount = coordinator.dueStudyCards(limit = 50).size,
            habitsCount = habitEngine.listHabits().size,
            netBudgetBalance = budget.netBalance,
            overBudget = budget.overBudget,
            pinnedClipsCount = clipboardVault.search("").count { it.pinned },
            recentAlertsCount = notificationGuard.recentAlerts().size,
            activeAudioTrack = mediaController.currentState().activeTrack.displayName,
            telemetryLine = telemetry.statusSummary
        )
    }
}
