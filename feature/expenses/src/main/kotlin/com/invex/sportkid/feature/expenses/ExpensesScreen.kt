package com.invex.sportkid.feature.expenses

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invex.sportkid.core.designsystem.component.SkAvatar
import com.invex.sportkid.core.designsystem.component.SkButtonSize
import com.invex.sportkid.core.designsystem.component.SkChip
import com.invex.sportkid.core.designsystem.component.SkTextButton
import com.invex.sportkid.core.designsystem.component.SkTonalButton
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SkElevation
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.PaymentStatus
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.colors
import com.invex.sportkid.core.ui.label
import com.invex.sportkid.core.ui.labelRes
import java.time.LocalDate
import java.time.YearMonth

/**
 * P16. Gastos (plantilla T1, pestaña): periodo, filtros por hijo y deporte, total con barra por
 * deporte y desglose, alerta de pendientes, momentos del mes, historial agrupado por día
 * (los gastos repartidos entre hijos son una fila) y acciones para comprobantes y registrar un
 * gasto (O27).
 *
 * "Pagar" abre el diálogo de fecha y método (D-27) y "Quitar este mes" pide confirmación (D-29);
 * ambos se guardan solo en esta sesión. TODO: pago y repositorio reales.
 */
@Composable
fun ExpensesScreen(
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    athletes: List<ExpenseAthlete> = ExpensesSamples.athletes,
    expensesFor: (YearMonth) -> List<Expense> = { ExpensesSamples.expenses(it, today) },
    moments: List<ExpenseMoment> = ExpensesSamples.moments,
    onRegister: () -> Unit = {},
    onTaxReceipts: () -> Unit = {},
    onExport: () -> Unit = {},
    onReceiptsGallery: () -> Unit = {},
    state: ExpensesState = rememberExpensesState(YearMonth.from(today)),
) {
    var payId by rememberSaveable { mutableStateOf<String?>(null) }
    var skipId by rememberSaveable { mutableStateOf<String?>(null) }

    val all = remember(state.month, state.payments, state.skipped) { state.resolve(expensesFor(state.month)).toItems() }
    val visible = all.filter(state::matches)
    val names = athletes.associate { it.id to it }
    val pending = visible.filter { it.status == PaymentStatus.PENDING }.sortedBy { it.date }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = SportKidTheme.spacing.xl),
    ) {
        PeriodCard(state.month, today, onMonthChange = { state.month = it }, modifier = Modifier.padding(horizontal = SportKidTheme.spacing.lg).padding(top = SportKidTheme.spacing.lg))
        Filters(athletes, state.athleteId, { state.athleteId = it }, state.sport, { state.sport = it }, Modifier.padding(vertical = SportKidTheme.spacing.md))
        Column(Modifier.padding(horizontal = SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.lg)) {
            TotalCard(visible)
            if (pending.isNotEmpty()) PendingCard(pending, names, onPay = { payId = it.id })
            if (state.month == YearMonth.from(today)) {
                val shown = moments.filter { state.athleteId == null || it.athleteId == state.athleteId }
                if (shown.isNotEmpty()) Moments(shown, names, onReceiptsGallery, Modifier.padding(top = SportKidTheme.spacing.sm))
            }
            History(visible, names, onExport, onPay = { payId = it.id }, onSkipMonth = { skipId = it.id }, modifier = Modifier.padding(top = SportKidTheme.spacing.sm))
            ActionButtons(onTaxReceipts, onRegister, Modifier.padding(top = SportKidTheme.spacing.sm))
        }
    }

    PaymentDialogs(all, payId, skipId, today, state, onClosePay = { payId = null }, onCloseSkip = { skipId = null })
}

/** Diálogo de pago o de confirmación de "Quitar este mes" según el gasto elegido. */
@Composable
private fun PaymentDialogs(
    items: List<ExpenseItem>,
    payId: String?,
    skipId: String?,
    today: LocalDate,
    state: ExpensesState,
    onClosePay: () -> Unit,
    onCloseSkip: () -> Unit,
) {
    items.firstOrNull { it.id == payId }?.let { item ->
        PayExpenseDialog(
            title = item.title,
            amount = stringResource(R.string.expenses_amount_mxn, item.pendingParts.sumOf { it.amountPesos }.grouped()),
            today = today,
            onDismiss = onClosePay,
            onConfirm = {
                state.pay(item.pendingParts.map { it.id }, it)
                onClosePay()
            },
        )
    }
    items.firstOrNull { it.id == skipId }?.let { item ->
        SkipMonthDialog(
            title = item.title,
            onDismiss = onCloseSkip,
            onConfirm = {
                state.skipMonth(item.parts.map { it.id })
                onCloseSkip()
            },
        )
    }
}

/** "Comprobantes fiscales" y "Registrar gasto" (abre el formulario). */
@Composable
private fun ActionButtons(onTaxReceipts: () -> Unit, onRegister: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        SkTonalButton(
            stringResource(R.string.expenses_tax_receipts),
            onClick = onTaxReceipts,
            modifier = Modifier.weight(1f),
            icon = painterResource(R.drawable.ic_expenses_receipt),
            size = SkButtonSize.Medium,
            textStyle = MaterialTheme.typography.labelMedium,
            maxLines = 2,
        )
        SkTonalButton(
            stringResource(R.string.expenses_register),
            onClick = onRegister,
            modifier = Modifier.weight(1f),
            icon = painterResource(R.drawable.ic_expenses_add),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            size = SkButtonSize.Medium,
            textStyle = MaterialTheme.typography.labelMedium,
        )
    }
}

/** Periodo activo: mes anterior, nombre del mes y menú "Cambiar" con los últimos 12 meses. */
@Composable
private fun PeriodCard(month: YearMonth, today: LocalDate, onMonthChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var menu by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = colors.surfaceContainerLowest, shadowElevation = SkElevation.card) {
        Row(Modifier.padding(SportKidTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) {
                Icon(painterResource(R.drawable.ic_expenses_prev), contentDescription = stringResource(R.string.expenses_prev_month), tint = colors.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.expenses_period).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.55.sp),
                    color = colors.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(month.label(), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Icon(painterResource(R.drawable.ic_expenses_calendar), contentDescription = null, tint = colors.primary)
                }
            }
            Box {
                Surface(
                    onClick = { menu = true },
                    shape = CircleShape,
                    color = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    shadowElevation = SkElevation.level1,
                ) {
                    Row(
                        Modifier.padding(horizontal = SportKidTheme.spacing.lg, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(stringResource(R.string.expenses_change), style = MaterialTheme.typography.labelMedium)
                        Icon(painterResource(R.drawable.ic_expenses_dropdown), contentDescription = null)
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val current = YearMonth.from(today)
                    (0L until 12L).map { current.minusMonths(it) }.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label(), fontWeight = if (option == month) FontWeight.Bold else null) },
                            onClick = {
                                menu = false
                                onMonthChange(option)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Filtros: hijos (con su inicial en su color) y deportes (con su punto de color). */
@Composable
private fun Filters(
    athletes: List<ExpenseAthlete>,
    athleteId: String?,
    onAthlete: (String?) -> Unit,
    sport: Sport?,
    onSport: (Sport?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SportKidTheme.spacing.lg)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm),
        ) {
            SkChip(
                stringResource(R.string.expenses_all_athletes),
                selected = athleteId == null,
                onClick = { onAthlete(null) },
                icon = painterResource(R.drawable.ic_expenses_all),
                height = 28.dp,
                horizontalPadding = SportKidTheme.spacing.lg,
            )
            athletes.forEach { athlete ->
                SkChip(
                    athlete.firstName,
                    selected = athleteId == athlete.id,
                    onClick = { onAthlete(if (athleteId == athlete.id) null else athlete.id) },
                    height = 28.dp,
                    horizontalPadding = SportKidTheme.spacing.lg,
                    leading = {
                        SkAvatar(photo = null, name = athlete.firstName, size = 20.dp, placeholderColor = athlete.color(), placeholderContentColor = Color.White)
                    },
                )
            }
        }
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = SportKidTheme.spacing.lg)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val small = MaterialTheme.typography.labelSmall
            SkChip(
                stringResource(R.string.expenses_all_sports),
                selected = sport == null,
                onClick = { onSport(null) },
                height = 22.dp,
                textStyle = small,
                selectedContainerColor = colors.primaryContainer,
                selectedContentColor = colors.primary,
            )
            Sport.entries.forEach { item ->
                SkChip(
                    stringResource(item.labelRes),
                    selected = sport == item,
                    onClick = { onSport(if (sport == item) null else item) },
                    height = 22.dp,
                    textStyle = small,
                    contentColor = colors.onSurfaceVariant,
                    selectedContainerColor = colors.primaryContainer,
                    selectedContentColor = colors.primary,
                    leading = { Box(Modifier.size(8.dp).background(item.colors().content, CircleShape)) },
                )
            }
        }
    }
}

/** "Momentos del mes": fotos de los hijos con su nombre y lugar, y el enlace a la galería de recibos. */
@Composable
private fun Moments(moments: List<ExpenseMoment>, athletes: Map<String, ExpenseAthlete>, onGallery: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionHeader(stringResource(R.string.expenses_moments)) {
            SkTextButton(stringResource(R.string.expenses_receipts_gallery), onClick = onGallery, color = colors.primary, textStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
            moments.forEach { moment ->
                val athlete = athletes[moment.athleteId]
                Box(
                    Modifier
                        .weight(1f)
                        .height(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainer),
                ) {
                    Image(painterResource(moment.photoRes), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
                    Row(Modifier.align(Alignment.BottomStart).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (athlete != null) Box(Modifier.size(10.dp).background(athlete.color(), CircleShape))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.expenses_moment_caption, athlete?.firstName.orEmpty(), moment.place),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
            }
            if (moments.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Título de sección con una acción de texto alineada a la derecha. */
@Composable
internal fun SectionHeader(title: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.offset(x = SportKidTheme.spacing.lg)) { action() }
    }
}

@SkPreviews
@Composable
private fun ExpensesScreenPreview() = SportKidTheme {
    ExpensesScreen(today = LocalDate.of(2026, 11, 7))
}
