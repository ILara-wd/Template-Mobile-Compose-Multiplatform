package com.invex.sportkid.feature.expenses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseFormStateTest {
    private val today = LocalDate.of(2026, 11, 7)

    private fun shared(total: String) = ExpenseFormState(title = "Abono", total = total, date = today, selected = listOf("mateo", "sofia"))

    @Test
    fun shares_equalSplitWithRemainder_givesExtraPesoToFirst() {
        val shares = shared("1801").shares
        assertEquals(listOf(901, 900), shares.map { it.amountPesos })
    }

    @Test
    fun canSave_customSplitThatDoesNotAddUp_isFalse() {
        val state = shared("1800").apply {
            mode = SplitMode.Custom
            setCustomAmount("mateo", "1000")
            setCustomAmount("sofia", "600")
        }
        assertEquals(200, state.difference)
        assertFalse(state.canSave)
    }

    @Test
    fun canSave_customSplitThatAddsUp_isTrue() {
        val state = shared("1800").apply {
            mode = SplitMode.Custom
            setCustomAmount("mateo", "1000")
            setCustomAmount("sofia", "800")
        }
        assertTrue(state.canSave)
    }

    @Test
    fun toggleAthlete_whenAlreadySelected_removesIt() {
        val state = shared("100")
        state.toggleAthlete("mateo")
        assertEquals(listOf("sofia"), state.selected)
    }

    @Test
    fun canSave_withoutAthletes_isFalse() {
        assertFalse(ExpenseFormState.empty(today).apply { title = "Goggles"; total = "420" }.canSave)
    }
}
