package com.jarvis.os

import com.jarvis.os.modules.finance.BudgetLedgerEngine
import com.jarvis.os.modules.finance.LedgerEntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetLedgerTest {
    @Test
    fun budgetLedger_tracksIncomeExpenseAndOverBudgetFlag() {
        val ledger = BudgetLedgerEngine(monthlyExpenseLimit = 500.0)

        assertNull(ledger.recordEntry("bad", LedgerEntryType.EXPENSE, "Food", -10.0))
        assertNotNull(ledger.recordEntry("e1", LedgerEntryType.INCOME, "Allowance", 1200.0))
        assertNotNull(ledger.recordEntry("e2", LedgerEntryType.EXPENSE, "Books", 350.0))

        val mid = ledger.summary()
        assertEquals(1200.0, mid.totalIncome, 0.001)
        assertEquals(350.0, mid.totalExpense, 0.001)
        assertFalse(mid.overBudget)

        ledger.recordEntry("e3", LedgerEntryType.EXPENSE, "Tools", 250.0)
        val after = ledger.summary()
        assertEquals(600.0, after.netBalance, 0.001)
        assertTrue(after.overBudget)
    }
}
