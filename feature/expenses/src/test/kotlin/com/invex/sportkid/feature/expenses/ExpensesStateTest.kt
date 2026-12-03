package com.invex.sportkid.feature.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ExpensesStateTest {
    private val today = LocalDate.of(2026, 11, 7)
    private val month = YearMonth.from(today)
    private val samples get() = ExpensesSamples.expenses(month, today)

    @Test
    fun toItems_sharedExpense_isOneRowWithTheSum() {
        val club = samples.toItems().first { it.id == "swim-club" }
        assertEquals(1800, club.amountPesos)
        assertEquals(listOf("mateo", "sofia"), club.athleteIds)
    }

    @Test
    fun skipMonth_removesTheExpenseFromTheMonth() {
        val state = ExpensesState(month)
        val monthly = samples.first { it.source == ExpenseSource.RECURRING && it.payment == null }
        state.skipMonth(listOf(monthly.id))
        assertTrue(state.resolve(samples).none { it.id == monthly.id })
    }

    @Test
    fun pay_marksPendingExpenseAsPaid() {
        val state = ExpensesState(month)
        val exam = samples.first { it.id == "tkd-exam" }
        state.pay(listOf(exam.id), ExpensePayment(today))
        assertNotNull(state.resolve(samples).first { it.id == exam.id }.payment)
    }
}
