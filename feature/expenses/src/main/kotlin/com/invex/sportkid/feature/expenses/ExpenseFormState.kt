package com.invex.sportkid.feature.expenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.invex.sportkid.core.model.ExpenseCategory
import com.invex.sportkid.core.model.Sport
import java.time.LocalDate

/** Cómo se reparte el monto entre los hijos elegidos (`expenses-api.md` §3.1). */
enum class SplitMode { Equal, Custom }

/** Parte de un gasto para un hijo: al guardar es un `Expense` con el mismo `groupId`. */
@Immutable
data class ExpenseShare(val athleteId: String, val amountPesos: Int)

/** Datos capturados en "Registrar gasto" al guardar. Con varios hijos, la suma de [shares] es el total. */
@Immutable
data class ExpenseDraft(
    val title: String,
    val date: LocalDate,
    val category: ExpenseCategory,
    val sport: Sport?,
    val shares: List<ExpenseShare>,
    val paid: Boolean,
) {
    val totalPesos: Int get() = shares.sumOf { it.amountPesos }
}

/** Estado del formulario "Registrar gasto". Sobrevive a rotación y muerte de proceso. */
@Stable
class ExpenseFormState(
    title: String = "",
    total: String = "",
    date: LocalDate,
    category: ExpenseCategory = ExpenseCategory.EQUIPMENT,
    sport: Sport? = null,
    selected: List<String> = emptyList(),
    mode: SplitMode = SplitMode.Equal,
    custom: Map<String, String> = emptyMap(),
    paid: Boolean = false,
) {
    var title by mutableStateOf(title)
    var total by mutableStateOf(total)
    var date by mutableStateOf(date)
    var category by mutableStateOf(category)
    var sport by mutableStateOf(sport)
    var selected by mutableStateOf(selected)
        private set
    var mode by mutableStateOf(mode)
    var custom by mutableStateOf(custom)
        private set
    var paid by mutableStateOf(paid)

    val totalPesos: Int? get() = total.toIntOrNull()?.takeIf { it > 0 }

    /** Parte de cada hijo elegido: iguales (el peso que sobra va al primero) o los montos capturados. */
    val shares: List<ExpenseShare>
        get() {
            val sum = totalPesos ?: 0
            if (selected.size < 2 || mode == SplitMode.Equal) {
                val base = if (selected.isEmpty()) 0 else sum / selected.size
                val rest = if (selected.isEmpty()) 0 else sum - base * selected.size
                return selected.mapIndexed { i, id -> ExpenseShare(id, base + if (i == 0) rest else 0) }
            }
            return selected.map { ExpenseShare(it, custom[it]?.toIntOrNull() ?: 0) }
        }

    /** Total menos lo repartido: positivo falta, negativo sobra, 0 cuadra. */
    val difference: Int get() = (totalPesos ?: 0) - shares.sumOf { it.amountPesos }

    val canSave: Boolean get() = title.isNotBlank() && totalPesos != null && selected.isNotEmpty() && difference == 0

    fun toggleAthlete(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun setCustomAmount(id: String, digits: String) {
        custom = custom + (id to digits)
    }

    fun toDraft() = ExpenseDraft(title.trim(), date, category, sport, shares, paid)

    companion object {
        fun empty(today: LocalDate, athleteId: String? = null) =
            ExpenseFormState(date = today, selected = listOfNotNull(athleteId))

        val Saver = listSaver<ExpenseFormState, Any?>(
            save = { s ->
                listOf(
                    s.title, s.total, s.date.toEpochDay(), s.category.name, s.sport?.name, ArrayList(s.selected),
                    s.mode.name, ArrayList(s.custom.map { (id, v) -> "$id=$v" }), s.paid,
                )
            },
            restore = { v ->
                @Suppress("UNCHECKED_CAST")
                ExpenseFormState(
                    title = v[0] as String,
                    total = v[1] as String,
                    date = LocalDate.ofEpochDay(v[2] as Long),
                    category = ExpenseCategory.valueOf(v[3] as String),
                    sport = (v[4] as String?)?.let(Sport::valueOf),
                    selected = v[5] as List<String>,
                    mode = SplitMode.valueOf(v[6] as String),
                    custom = (v[7] as List<String>).associate { it.substringBefore('=') to it.substringAfter('=') },
                    paid = v[8] as Boolean,
                )
            },
        )
    }
}

@Composable
fun rememberExpenseFormState(initial: ExpenseFormState): ExpenseFormState =
    rememberSaveable(saver = ExpenseFormState.Saver) { initial }
