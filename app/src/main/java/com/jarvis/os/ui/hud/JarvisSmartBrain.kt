package com.jarvis.os.ui.hud

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.daily.SafeCalculator
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.services.telemetry.DeviceTelemetryMonitor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HudChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val tag: String = "SYSTEM",
    val timestamp: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
)

data class BrainReply(
    val spokenText: String,
    val displayText: String,
    val tag: String,
    val navigateToTab: Int? = null
)

class JarvisSmartBrain(
    val dailyRepo: NotesAndTasksRepository,
    val habitEngine: HabitTrackerEngine,
    val budgetEngine: BudgetLedgerEngine
) {
    fun respond(
        rawInput: String,
        batteryPct: Int,
        isCharging: Boolean,
        freeRamMb: Long,
        totalRamMb: Long
    ): BrainReply {
        val input = rawInput.trim()
        val lower = input.lowercase(Locale.getDefault())

        if (input.isEmpty()) {
            return BrainReply(
                spokenText = "Standing by, Sir. Give me a command.",
                displayText = "Standing by. Try: 'status', 'calc 128 * 16', 'add task review code', 'note kernel layout', or 'expense 250 books'.",
                tag = "READY"
            )
        }

        if (lower in listOf("hi", "hello", "hlo", "hey", "hlo jarvis", "hello jarvis", "jarvis")) {
            return BrainReply(
                spokenText = "Online and ready, Sir. All local subsystems are operational.",
                displayText = "Online and ready, Sir. Battery is at $batteryPct\% with${freeRamMb}MB free RAM. How can I assist?",
                tag = "CORE"
            )
        }

        if ("who are you" in lower || "tum kaun" in lower) {
            return BrainReply(
                spokenText = "I am JARVIS, your offline-first personal operating system.",
                displayText = "I am JARVIS — Just A Rather Very Intelligent System. Running 100% locally on your Android device.",
                tag = "IDENTITY"
            )
        }

        if ("time" in lower || "date" in lower || "samay" in lower) {
            val now = SimpleDateFormat("EEEE, dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date())
            return BrainReply(
                spokenText = "It is currently $now.",
                displayText = "System Clock: $now",
                tag = "CLOCK"
            )
        }

        if ("status" in lower || "health" in lower || "battery" in lower || "ram" in lower) {
            val telemetry = DeviceTelemetryMonitor.assess(batteryPct, isCharging, 34.5f)
            val openTasks = dailyRepo.listTasks(includeCompleted = false).size
            val notesCount = dailyRepo.searchNotes("").size
            return BrainReply(
                spokenText = "Systems nominal. Battery at $batteryPct percent, $freeRamMb megabytes RAM available, and$openTasks pending tasks.",
                displayText = "Battery: $batteryPct\% (${if (isCharging) "Charging" else "Discharging"})\n" +
                    "Memory: ${freeRamMb}MB free / ${totalRamMb}MB total\n" +
                    "Thermal: ${telemetry.derivedThermalState.name}\n" +
                    "Workspace: $notesCount notes, $openTasks open tasks",
                tag = "DIAGNOSTICS",
                navigateToTab = 3
            )
        }

        if (lower.startsWith("calc ") || lower.startsWith("calculate ") || lower.matches(Regex("^[0-9+\\-*/().\\s]+$"))) {
            val expr = lower.removePrefix("calculate ").removePrefix("calc ").trim()
            val res = SafeCalculator.evaluateBasic(expr)
            return if (res != null) {
                val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.US, "%.4f", res)
                BrainReply(
                    spokenText = "The answer is $formatted.",
                    displayText = "$expr =$formatted",
                    tag = "MATH"
                )
            } else {
                BrainReply(
                    spokenText = "I could not evaluate that expression safely.",
                    displayText = "Invalid expression: '$expr'",
                    tag = "MATH_ERR"
                )
            }
        }

        if (lower.startsWith("add task ") || lower.startsWith("task ")) {
            val title = input.substringAfter(" ").removePrefix("task ").trim()
            if (title.isNotEmpty()) {
                dailyRepo.addTask("t_${System.currentTimeMillis()}", title, priority = 1)
                return BrainReply(
                    spokenText = "Task added: $title.",
                    displayText = "Added Task: \"$title\" (High Priority)",
                    tag = "TASKS",
                    navigateToTab = 1
                )
            }
        }

        if (lower.startsWith("add note ") || lower.startsWith("note ")) {
            val body = input.substringAfter(" ").removePrefix("note ").trim()
            if (body.isNotEmpty()) {
                dailyRepo.upsertNote("n_${System.currentTimeMillis()}", body.take(28), body, listOf("jarvis"))
                return BrainReply(
                    spokenText = "Note saved to your local vault.",
                    displayText = "Saved Note: \"$body\"",
                    tag = "NOTES",
                    navigateToTab = 1
                )
            }
        }

        if (lower.startsWith("add expense ") || lower.startsWith("expense ")) {
            val parts = input.substringAfter(" ").removePrefix("expense ").trim().split(" ", limit = 2)
            val amount = parts.firstOrNull()?.toDoubleOrNull()
            val label = parts.getOrNull(1) ?: "General"
            if (amount != null && amount > 0) {
                budgetEngine.recordEntry("e_${System.currentTimeMillis()}", LedgerEntryType.EXPENSE, label, amount)
                val sum = budgetEngine.summary()
                return BrainReply(
                    spokenText = "Logged expense of ${amount.toInt()} rupees for$label.",
                    displayText = "Logged Expense: ₹${amount.toInt()} ($label) • Net Balance: ₹${sum.netBalance.toInt()}",
                    tag = "LEDGER",
                    navigateToTab = 2
                )
            }
        }

        if ("open vault" in lower || "security" in lower || "pin" in lower) {
            return BrainReply("Opening security vault.", "Switched to Security & Ledger tab.", "VAULT", navigateToTab = 2)
        }
        if ("open workspace" in lower || "notes" in lower || "tasks" in lower) {
            return BrainReply("Opening daily workspace.", "Switched to Workspace tab.", "WORKSPACE", navigateToTab = 1)
        }

        return BrainReply(
            spokenText = "Command logged. Try asking for system status, calculations, notes, tasks, or expenses.",
            displayText = "Processed: \"$input\"\nTry: 'status', 'calc 256 * 8', 'add task finish build', 'note memory layout', or 'expense 150 coffee'.",
            tag = "ASSISTANT"
        )
    }
}
