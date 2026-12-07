package com.jarvis.os.modules.finance

import com.jarvis.os.services.security.SecretRedactor

enum class LedgerEntryType {
    EXPENSE,
    INCOME
}

data class LedgerEntry(
    val id: String,
    val type: LedgerEntryType,
    val category: String,
    val amount: Double,
    val note: String
)

data class BudgetSummary(
    val totalIncome: Double,
    val totalExpense: Double,
    val netBalance: Double,
    val overBudget: Boolean
)

class BudgetLedgerEngine(private var monthlyExpenseLimit: Double = 10_000.0) {
    private val entries = LinkedHashMap<String, LedgerEntry>()

    fun setMonthlyLimit(limit: Double) {
        if (limit > 0.0 && !limit.isNaN() && !limit.isInfinite()) {
            monthlyExpenseLimit = limit
        }
    }

    fun recordEntry(
        id: String,
        type: LedgerEntryType,
        category: String,
        amount: Double,
        rawNote: String = ""
    ): LedgerEntry? {
        val cleanId = id.trim()
        if (cleanId.isEmpty() || amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return null
        }
        val entry = LedgerEntry(
            id = cleanId,
            type = type,
            category = category.trim().ifEmpty { "General" },
            amount = amount,
            note = SecretRedactor.redact(rawNote.trim())
        )
        entries[cleanId] = entry
        return entry
    }

    fun summary(): BudgetSummary {
        val income = entries.values.filter { it.type == LedgerEntryType.INCOME }.sumOf { it.amount }
        val expense = entries.values.filter { it.type == LedgerEntryType.EXPENSE }.sumOf { it.amount }
        return BudgetSummary(
            totalIncome = income,
            totalExpense = expense,
            netBalance = income - expense,
            overBudget = expense > monthlyExpenseLimit
        )
    }

    fun listEntries(): List<LedgerEntry> = entries.values.toList()
}
