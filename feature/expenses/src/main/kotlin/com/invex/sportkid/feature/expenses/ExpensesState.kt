package com.invex.sportkid.feature.expenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.invex.sportkid.core.model.PaymentMethod
import com.invex.sportkid.core.model.Sport
import java.time.LocalDate
import java.time.YearMonth

/**
 * Estado local de P16: periodo, filtros, pagos y meses quitados de esta sesión. TODO: se
 * reemplaza por el repositorio de gastos (`/payment` y `DELETE` del mes, `expenses-api.md` §3.2 y §5).
 */
@Stable
class ExpensesState(
    month: YearMonth,
    athleteId: String? = null,
    sport: Sport? = null,
    payments: Map<String, ExpensePayment> = emptyMap(),
    skipped: Set<String> = emptySet(),
) {
    var month by mutableStateOf(month)
    var athleteId by mutableStateOf(athleteId)
    var sport by mutableStateOf(sport)
    var payments by mutableStateOf(payments)
        private set
    var skipped by mutableStateOf(skipped)
        private set

    /** Marca como pagados los gastos [ids] con la fecha y el método elegidos. */
    fun pay(ids: List<String>, payment: ExpensePayment) {
        payments = payments + ids.associateWith { payment }
    }

    /** Quita el mes de la mensualidad: los gastos [ids] dejan de verse y de sumar. */
    fun skipMonth(ids: List<String>) {
        skipped = skipped + ids
    }

    /** Aplica pagos y meses quitados sobre los gastos del periodo. */
    fun resolve(raw: List<Expense>): List<Expense> =
        raw.filter { it.id !in skipped }.map { e -> payments[e.id]?.let { e.copy(payment = it) } ?: e }

    /** Filtros de hijo y deporte; un gasto sin deporte solo pasa con "Todos". */
    fun matches(item: ExpenseItem): Boolean =
        (athleteId == null || athleteId in item.athleteIds) && (sport == null || item.sport == sport)

    companion object {
        val Saver = listSaver<ExpensesState, Any?>(
            save = { s ->
                listOf(
                    s.month.toString(),
                    s.athleteId,
                    s.sport?.name,
                    ArrayList(s.payments.map { (id, p) -> "$id|${p.paidOn.toEpochDay()}|${p.method?.name.orEmpty()}" }),
                    ArrayList(s.skipped),
                )
            },
            restore = { v ->
                @Suppress("UNCHECKED_CAST")
                ExpensesState(
                    month = YearMonth.parse(v[0] as String),
                    athleteId = v[1] as String?,
                    sport = (v[2] as String?)?.let(Sport::valueOf),
                    payments = (v[3] as List<String>).associate { row ->
                        val (id, day, method) = row.split("|")
                        id to ExpensePayment(LocalDate.ofEpochDay(day.toLong()), method.takeIf(String::isNotEmpty)?.let(PaymentMethod::valueOf))
                    },
                    skipped = (v[4] as List<String>).toSet(),
                )
            },
        )
    }
}

@Composable
fun rememberExpensesState(month: YearMonth): ExpensesState =
    rememberSaveable(saver = ExpensesState.Saver) { ExpensesState(month) }
