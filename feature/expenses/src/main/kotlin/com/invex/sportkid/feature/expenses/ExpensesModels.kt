package com.invex.sportkid.feature.expenses

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.ExpenseCategory
import com.invex.sportkid.core.model.PaymentMethod
import com.invex.sportkid.core.model.PaymentStatus
import com.invex.sportkid.core.model.Sport
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Hijo en los filtros de Gastos. [colorIndex] apunta a `AthleteColors.all`. */
@Immutable
data class ExpenseAthlete(val id: String, val firstName: String, val colorIndex: Int)

@Composable
@ReadOnlyComposable
internal fun ExpenseAthlete.color(): Color =
    SportKidTheme.sportColors.athlete.all.let { it[colorIndex.mod(it.size)] }

/** Quién generó el gasto (`docs/api/expenses-api.md` §2); solo `MANUAL` se edita por completo. */
enum class ExpenseSource { MANUAL, EVENT, TRAINING, RECURRING }

/** Pago de un gasto (D-27): fecha y método opcional. Un solo pago, sin abonos. */
@Immutable
data class ExpensePayment(val paidOn: LocalDate, val method: PaymentMethod? = null)

/**
 * Un gasto de un solo deportista (D-24). Los repartidos entre hijos comparten [groupId] y P16 los
 * junta en un [ExpenseItem]. [sport] `null` = gasto sin deporte ("Otros"). El icono sale de [category].
 */
@Immutable
data class Expense(
    val id: String,
    val date: LocalDate,
    val title: String,
    val concept: String,
    val sport: Sport?,
    val athleteId: String,
    val category: ExpenseCategory,
    val amountPesos: Int,
    val source: ExpenseSource = ExpenseSource.MANUAL,
    val groupId: String? = null,
    val payment: ExpensePayment? = null,
) {
    val status: PaymentStatus get() = if (payment != null) PaymentStatus.PAID else PaymentStatus.PENDING
}

/** Una fila de P16: un gasto o todos los que comparten `groupId` (suma y desglose por hijo). */
@Immutable
data class ExpenseItem(val parts: List<Expense>) {
    private val first: Expense get() = parts.first()
    val id: String get() = first.groupId ?: first.id
    val date: LocalDate get() = first.date
    val title: String get() = first.title
    val concept: String get() = first.concept
    val sport: Sport? get() = first.sport
    val category: ExpenseCategory get() = first.category
    val source: ExpenseSource get() = first.source
    val amountPesos: Int get() = parts.sumOf { it.amountPesos }
    val athleteIds: List<String> get() = parts.map { it.athleteId }
    val isShared: Boolean get() = parts.size > 1
    val pendingParts: List<Expense> get() = parts.filter { it.payment == null }
    val status: PaymentStatus get() = if (pendingParts.isEmpty()) PaymentStatus.PAID else PaymentStatus.PENDING

    /** Pago de la fila (el de la primera parte pagada), para mostrar "Pagado el … con …". */
    val payment: ExpensePayment? get() = parts.firstNotNullOfOrNull { it.payment }

    /** Solo la mensualidad aún sin pagar se puede quitar (D-29; pagada responde `EXPENSE_PAID`). */
    val canSkipMonth: Boolean get() = source == ExpenseSource.RECURRING && pendingParts.size == parts.size
}

/** Junta los gastos con el mismo `groupId` en una fila (§3.1); el orden es el de la primera parte. */
internal fun List<Expense>.toItems(): List<ExpenseItem> =
    groupBy { it.groupId ?: it.id }.values.map(::ExpenseItem)

/** Foto destacada del mes ("Mateo · Doyang"). */
@Immutable
data class ExpenseMoment(val athleteId: String, val place: String, @DrawableRes val photoRes: Int)

private val EsMx = Locale("es", "MX")

/** 4350 → "4,350". */
internal fun Int.grouped(): String = String.format(EsMx, "%,d", this)

/**
 * Datos de demostración (Figma "SportKid - Gastos y finanzas deportivas"), anclados al mes que se
 * pasa para que siempre haya contenido en el mes actual. TODO: repositorio de gastos.
 */
object ExpensesSamples {
    const val MATEO = "mateo"
    const val SOFIA = "sofia"

    val athletes = listOf(ExpenseAthlete(MATEO, "Mateo", 0), ExpenseAthlete(SOFIA, "Sofía", 1))

    val moments = listOf(
        ExpenseMoment(MATEO, "Doyang", R.drawable.img_sample_moment_mateo),
        ExpenseMoment(SOFIA, "Carrera 3K", R.drawable.img_sample_moment_sofia),
    )

    /** Solo el mes de [today] tiene gastos; los demás muestran el estado vacío. */
    fun expenses(month: YearMonth, today: LocalDate = LocalDate.now()): List<Expense> {
        if (month != YearMonth.from(today)) return emptyList()
        fun day(d: Int) = month.atDay(d.coerceAtMost(month.lengthOfMonth()))
        fun paid(date: LocalDate, method: PaymentMethod? = null) = ExpensePayment(date, method)
        return listOf(
            Expense("race-3k", day(22), "Carrera Infantil 3K CODE", "Cuota de inscripción", Sport.ATHLETICS, SOFIA, ExpenseCategory.RACE, 350, ExpenseSource.EVENT, payment = paid(day(22), PaymentMethod.CARD)),
            Expense("swim-state", day(22), "Torneo Estatal 100m Libres", "Inscripción oficial y hit", Sport.SWIMMING, MATEO, ExpenseCategory.COMPETITION, 800, ExpenseSource.EVENT, payment = paid(day(22), PaymentMethod.TRANSFER)),
            Expense("transport-trip", day(20), "Transporte al torneo", "Camión compartido", null, MATEO, ExpenseCategory.TRANSPORT, 180, payment = paid(day(20), PaymentMethod.CASH)),
            Expense("tkd-exam", day(14), "Examen oficial a Cinta Azul", "Cuota federada y cinta", Sport.TAEKWONDO, MATEO, ExpenseCategory.EXAM, 650, ExpenseSource.EVENT),
            Expense("tkd-monthly:${month}", day(14), "Mensualidad Doyang Central", "Entrenamientos del mes", Sport.TAEKWONDO, MATEO, ExpenseCategory.MONTHLY, 750, ExpenseSource.RECURRING),
            Expense("swim-club-mateo", day(5), "Abono Club Acuático Olímpico", "Cuota deportiva mensual", Sport.SWIMMING, MATEO, ExpenseCategory.MONTHLY, 900, ExpenseSource.RECURRING, groupId = "swim-club", payment = paid(day(5), PaymentMethod.TRANSFER)),
            Expense("swim-club-sofia", day(5), "Abono Club Acuático Olímpico", "Cuota deportiva mensual", Sport.SWIMMING, SOFIA, ExpenseCategory.MONTHLY, 900, ExpenseSource.RECURRING, groupId = "swim-club", payment = paid(day(5), PaymentMethod.TRANSFER)),
        )
    }
}
