package com.jarvis.os.ui.hud

import android.content.Context
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.modules.daily.SafeCalculator
import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import com.jarvis.os.modules.habits.HabitTrackerEngine
import com.jarvis.os.services.device.DeviceControlBridge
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
        context: Context,
        rawInput: String,
        batteryPct: Int,
        isCharging: Boolean,
        freeRamMb: Long,
        totalRamMb: Long
    ): BrainReply {
        val input = rawInput.trim()
        val lower = input.lowercase(Locale.getDefault())

        if (input.isEmpty()) {
            return BrainReply("Standing by, Sir.", "Standing by. Try: 'status', 'open youtube', 'torch on', 'calc 64 * 16', 'add task study', or 'note kernel'.", "READY")
        }
        if (lower in listOf("hi", "hello", "hlo", "hey", "hlo jarvis", "hello jarvis", "jarvis")) {
            return BrainReply("Online and ready, Sir. JARVIS Nano core active.", "Online, Sir. Model: JARVIS Nano 0.5B (Q4_K_M) • Battery $batteryPct% • Free RAM ${freeRamMb}MB.", "NANO_CORE")
        }
        if ("time" in lower || "date" in lower) {
            val now = SimpleDateFormat("EEEE, dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date())
            return BrainReply("It is $now.", "System Clock: $now", "CLOCK")
        }
        if ("torch on" in lower || "flashlight on" in lower || "torch jalao" in lower) {
            val res = DeviceControlBridge.toggleFlashlight(context, true)
            return BrainReply(res, res, "HARDWARE")
        }
        if ("torch off" in lower || "flashlight off" in lower || "torch band" in lower) {
            val res = DeviceControlBridge.toggleFlashlight(context, false)
            return BrainReply(res, res, "HARDWARE")
        }
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            val target = input.substringAfter(" ").trim()
            if (target == "ai" || target == "study" || target == "model") return BrainReply("Opening AI and Study console.", "Switched to AI & Study tab.", "NAV", navigateToTab = 1)
            if (target == "workspace" || target == "tasks" || target == "notes") return BrainReply("Opening workspace.", "Switched to Workspace tab.", "NAV", navigateToTab = 2)
            if (target == "vault" || target == "security") return BrainReply("Opening security vault.", "Switched to Vault & Audit tab.", "NAV", navigateToTab = 3)
            if (target == "device" || target == "apps") return BrainReply("Opening device and apps.", "Switched to Device & Apps tab.", "NAV", navigateToTab = 4)
            val res = DeviceControlBridge.launchAppByName(context, target)
            return BrainReply(res, res, "APP_LAUNCH")
        }
        if ("status" in lower || "storage" in lower || "battery" in lower || "ram" in lower) {
            val st = DeviceControlBridge.getStorageSummary()
            return BrainReply(
                "Battery at $batteryPct percent, $freeRamMb megabytes free RAM.",
                "Model: JARVIS Nano 0.5B (Q4_K_M)\nBattery: $batteryPct% (${if (isCharging) "Charging" else "On Battery"})\nRAM: ${freeRamMb}MB free / ${totalRamMb}MB\nStorage: $st",
                "DIAGNOSTICS"
            )
        }
        if (lower.startsWith("calc ") || lower.startsWith("calculate ") || lower.matches(Regex("^[0-9+\\-*/().\\s]+$"))) {
            val expr = lower.removePrefix("calculate ").removePrefix("calc ").trim()
            val res = SafeCalculator.evaluateBasic(expr)
            if (res != null) {
                val out = if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.US, "%.4f", res)
                return BrainReply("The answer is $out.", "$expr = $out", "MATH")
            }
        }
        if (lower.startsWith("add task ") || lower.startsWith("task ")) {
            val t = input.substringAfter(" ").removePrefix("task ").trim()
            if (t.isNotEmpty()) {
                dailyRepo.addTask("t_${System.currentTimeMillis()}", t, 1)
                return BrainReply("Task added: $t.", "Added Task: \"$t\"", "TASKS", navigateToTab = 2)
            }
        }
        if (lower.startsWith("add note ") || lower.startsWith("note ")) {
            val b = input.substringAfter(" ").removePrefix("note ").trim()
            if (b.isNotEmpty()) {
                dailyRepo.upsertNote("n_${System.currentTimeMillis()}", b.take(26), b, listOf("nano"))
                return BrainReply("Note saved.", "Saved Note: \"$b\"", "NOTES", navigateToTab = 2)
            }
        }
        if (lower.startsWith("add expense ") || lower.startsWith("expense ")) {
            val parts = input.substringAfter(" ").removePrefix("expense ").trim().split(" ", limit = 2)
            val amt = parts.firstOrNull()?.toDoubleOrNull()
            val lbl = parts.getOrNull(1) ?: "General"
            if (amt != null && amt > 0) {
                budgetEngine.recordEntry("e_${System.currentTimeMillis()}", LedgerEntryType.EXPENSE, lbl, amt)
                return BrainReply("Logged ${amt.toInt()} rupees for $lbl.", "Logged Expense: ₹${amt.toInt()} ($lbl)", "LEDGER", navigateToTab = 3)
            }
        }
        return BrainReply("Command processed via JARVIS Nano.", "[JARVIS Nano 0.5B] \"$input\"\nCommands: 'open whatsapp', 'torch on', 'status', 'calc 12*8', 'add task ...', 'note ...', 'expense 100 tea'.", "NANO_AI")
    }
}
