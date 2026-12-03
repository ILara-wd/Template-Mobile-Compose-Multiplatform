package com.invex.sportkid.feature.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invex.sportkid.core.designsystem.component.SkCard
import com.invex.sportkid.core.designsystem.component.SkPill
import com.invex.sportkid.core.designsystem.component.SkTextButton
import com.invex.sportkid.core.designsystem.component.SkTonalButton
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.PaymentStatus
import com.invex.sportkid.core.ui.AthleteDot
import com.invex.sportkid.core.ui.iconRes
import com.invex.sportkid.core.ui.labelRes
import com.invex.sportkid.core.ui.shortLabel
import com.invex.sportkid.core.ui.weekdayDateLabel
import java.time.LocalDate
import java.time.YearMonth
import com.invex.sportkid.core.ui.R as UiR

/** Historial agrupado por día (más reciente primero). */
@Composable
internal fun History(
    items: List<ExpenseItem>,
    athletes: Map<String, ExpenseAthlete>,
    onExport: () -> Unit,
    onPay: (ExpenseItem) -> Unit,
    onSkipMonth: (ExpenseItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        SectionHeader(stringResource(R.string.expenses_history)) {
            SkTextButton(
                stringResource(R.string.expenses_export),
                onClick = onExport,
                color = colors.primary,
                textStyle = MaterialTheme.typography.labelSmall,
                leadingIcon = painterResource(R.drawable.ic_expenses_export),
            )
        }
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.expenses_empty),
                modifier = Modifier.padding(vertical = SportKidTheme.spacing.xl),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        items.groupBy { it.date }.toSortedMap(compareByDescending { it }).forEach { (date, dayItems) ->
            Column(Modifier.padding(top = SportKidTheme.spacing.xs), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xs)) {
                    Icon(painterResource(R.drawable.ic_expenses_day), contentDescription = null, tint = colors.onSurfaceVariant)
                    Text(
                        date.weekdayDateLabel().uppercase(),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
                dayItems.forEach { ExpenseRow(it, athletes, onPay = { onPay(it) }, onSkipMonth = { onSkipMonth(it) }) }
            }
        }
    }
}

/**
 * Card de un gasto: acento del deporte, icono de la categoría, concepto, hijo o hijos, monto y
 * estado de pago. Al tocarla se expande con el desglose por hijo, el pago y las acciones.
 */
@Composable
private fun ExpenseRow(item: ExpenseItem, athletes: Map<String, ExpenseAthlete>, onPay: () -> Unit, onSkipMonth: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    val pending = item.status == PaymentStatus.PENDING
    val who = item.athleteIds.mapNotNull { athletes[it] }
    val stateText = stringResource(if (expanded) R.string.expenses_expanded else R.string.expenses_collapsed)
    SkCard(
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.Button
            stateDescription = stateText
        },
        shape = RoundedCornerShape(16.dp),
        accentColor = item.sport.accent(),
        onClick = { expanded = !expanded },
    ) {
        Row(Modifier.padding(start = SportKidTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(colors.surfaceContainer, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
                Icon(painterResource(item.category.iconRes), contentDescription = null, tint = item.sport.accent())
            }
            Spacer(Modifier.width(SportKidTheme.spacing.lg))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                WhoLine(item, who)
                Text(item.concept, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AmountColumn(item, pending, expanded)
        }
        if (expanded) ExpenseDetails(item, who, pending, onPay, onSkipMonth)
    }
}

/** Hijo o hijos (puntos de color y nombres) y deporte del gasto. */
@Composable
private fun WhoLine(item: ExpenseItem, who: List<ExpenseAthlete>) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (item.isShared) who.forEach { AthleteDot(it.color(), size = 10.dp) }
        Text(
            when (who.size) {
                1 -> who.first().firstName
                else -> stringResource(R.string.expenses_and_names, who.dropLast(1).joinToString { it.firstName }, who.lastOrNull()?.firstName.orEmpty())
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (who.size == 1) who.first().color() else colors.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.sport?.let {
            Text(stringResource(R.string.expenses_athlete_sport, stringResource(it.labelRes)), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal), color = colors.onSurfaceVariant)
        }
    }
}

/** Monto total de la fila, pill de estado y flecha de expansión. */
@Composable
private fun AmountColumn(item: ExpenseItem, pending: Boolean, expanded: Boolean) {
    val colors = MaterialTheme.colorScheme
    val success = SportKidTheme.sportColors
    Column(Modifier.padding(start = SportKidTheme.spacing.xs), horizontalAlignment = Alignment.End) {
        Text(
            stringResource(R.string.expenses_amount_mxn, item.amountPesos.grouped()),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = if (pending) colors.tertiary else colors.onSurface,
        )
        SkPill(
            stringResource(if (pending) R.string.expenses_pending else R.string.expenses_paid),
            modifier = Modifier.padding(top = SportKidTheme.spacing.xs),
            containerColor = if (pending) colors.tertiaryContainer else success.successContainer,
            contentColor = if (pending) colors.onTertiaryContainer else success.success,
            icon = painterResource(if (pending) R.drawable.ic_expenses_pending else UiR.drawable.ic_status_paid),
            emphasized = true,
            spacing = 2.dp,
            contentPadding = PaddingValues(horizontal = SportKidTheme.spacing.sm, vertical = 2.dp),
            textStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 15.sp),
        )
        Icon(
            painterResource(R.drawable.ic_expenses_dropdown),
            contentDescription = null,
            modifier = Modifier.padding(top = SportKidTheme.spacing.xs).rotate(if (expanded) 180f else 0f),
            tint = colors.onSurfaceVariant,
        )
    }
}

/** Parte expandida: desglose por hijo, pago registrado y acciones "Pagar" / "Quitar este mes". */
@Composable
private fun ExpenseDetails(item: ExpenseItem, who: List<ExpenseAthlete>, pending: Boolean, onPay: () -> Unit, onSkipMonth: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = SportKidTheme.spacing.md), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        if (item.isShared) {
            Text(stringResource(R.string.expenses_breakdown_title), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            item.parts.forEach { part ->
                val athlete = who.firstOrNull { it.id == part.athleteId }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
                    if (athlete != null) AthleteDot(athlete.color(), size = 10.dp)
                    Text(athlete?.firstName.orEmpty(), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = colors.onSurface)
                    Text(
                        stringResource(R.string.expenses_amount_mxn, part.amountPesos.grouped()),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.onSurface,
                    )
                }
            }
        }
        item.payment?.takeIf { !pending }?.let { payment ->
            val date = payment.paidOn.shortLabel()
            val method = payment.method
            Text(
                if (method == null) stringResource(R.string.expenses_paid_on, date) else stringResource(R.string.expenses_paid_on_method, date, stringResource(method.labelRes)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (pending) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (item.canSkipMonth) SkTextButton(stringResource(R.string.expenses_skip_month), onClick = onSkipMonth, color = colors.error)
                SkTonalButton(
                    stringResource(R.string.expenses_pay),
                    onClick = onPay,
                    icon = painterResource(R.drawable.ic_expenses_card),
                    containerColor = colors.tertiary,
                    contentColor = colors.onTertiary,
                )
            }
        }
    }
}

@SkPreviews
@Composable
private fun HistoryPreview() = SportKidTheme {
    val items = ExpensesSamples.expenses(YearMonth.of(2026, 11), LocalDate.of(2026, 11, 7)).toItems()
    Column(Modifier.padding(SportKidTheme.spacing.lg)) {
        History(items, ExpensesSamples.athletes.associateBy { it.id }, onExport = {}, onPay = {}, onSkipMonth = {})
    }
}
