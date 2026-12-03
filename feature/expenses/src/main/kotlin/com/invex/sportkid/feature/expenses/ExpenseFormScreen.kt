package com.invex.sportkid.feature.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invex.sportkid.core.designsystem.component.SkAvatar
import com.invex.sportkid.core.designsystem.component.SkChip
import com.invex.sportkid.core.designsystem.component.SkDetailTopBar
import com.invex.sportkid.core.designsystem.component.SkMoneyField
import com.invex.sportkid.core.designsystem.component.SkNavigationIcon
import com.invex.sportkid.core.designsystem.component.SkSegmentedControl
import com.invex.sportkid.core.designsystem.component.SkSelectField
import com.invex.sportkid.core.designsystem.component.SkTextField
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SkDimens
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.ExpenseCategory
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.FeeRow
import com.invex.sportkid.core.ui.FormCard
import com.invex.sportkid.core.ui.FormSaveBar
import com.invex.sportkid.core.ui.SkDatePickerDialog
import com.invex.sportkid.core.ui.iconRes
import com.invex.sportkid.core.ui.labelRes
import com.invex.sportkid.core.ui.shortLabel
import java.time.LocalDate
import com.invex.sportkid.core.ui.R as UiR

/**
 * P16b. Registrar gasto (plantilla T3): concepto, monto, fecha, categoría, deporte opcional, uno o
 * varios hijos con su reparto (partes iguales o montos por hijo, la suma debe cuadrar) y si ya
 * está pagado. Al guardar entrega el [ExpenseDraft]. TODO: guardar un gasto por hijo con el mismo `groupId`.
 */
@Composable
fun ExpenseFormScreen(
    onClose: () -> Unit,
    onSave: (ExpenseDraft) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    athletes: List<ExpenseAthlete> = ExpensesSamples.athletes,
    state: ExpenseFormState = rememberExpenseFormState(ExpenseFormState.empty(today, athletes.firstOrNull()?.id)),
) {
    Scaffold(
        modifier = modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            SkDetailTopBar(title = stringResource(R.string.expense_form_title), onBack = onClose, navigationIcon = SkNavigationIcon.Close)
        },
        bottomBar = {
            FormSaveBar(
                text = stringResource(R.string.expense_form_save),
                icon = painterResource(UiR.drawable.ic_form_save),
                enabled = state.canSave,
                onSave = { onSave(state.toDraft()) },
                note = stringResource(R.string.expense_form_save_note),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SportKidTheme.spacing.lg, vertical = SportKidTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xl),
        ) {
            DetailsSection(state)
            AthletesSection(state, athletes)
        }
    }
}

/** Concepto, monto con pagado, fecha, categoría y deporte. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsSection(state: ExpenseFormState) {
    var picking by rememberSaveable { mutableStateOf(false) }
    FormCard {
        SkTextField(
            value = state.title,
            onValueChange = { state.title = it },
            label = stringResource(R.string.expense_form_concept),
            placeholder = stringResource(R.string.expense_form_concept_hint),
        )
        FeeRow(
            label = stringResource(R.string.expense_form_total),
            cost = state.total,
            onCostChange = { state.total = it },
            paid = state.paid,
            onPaidChange = { state.paid = it },
        )
        SkSelectField(
            value = state.date.shortLabel(),
            onClick = { picking = true },
            label = stringResource(R.string.expense_form_date),
            leading = { Icon(painterResource(UiR.drawable.ic_form_date), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
        GroupLabel(stringResource(R.string.expense_form_category))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
            ExpenseCategory.manual.forEach { category ->
                SkChip(stringResource(category.labelRes).replaceFirstChar { it.uppercase() }, selected = state.category == category, onClick = { state.category = category }, icon = painterResource(category.iconRes))
            }
        }
        GroupLabel(stringResource(R.string.expense_form_sport))
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
            SkChip(stringResource(R.string.expense_form_no_sport), selected = state.sport == null, onClick = { state.sport = null })
            Sport.entries.forEach { sport ->
                SkChip(stringResource(sport.labelRes), selected = state.sport == sport, onClick = { state.sport = sport })
            }
        }
    }
    if (picking) {
        SkDatePickerDialog(state.date, onDismiss = { picking = false }) {
            state.date = it
            picking = false
        }
    }
}

/** Hijos del gasto (uno o varios), modo de reparto y montos por hijo con su resumen de cuadre. */
@Composable
private fun AthletesSection(state: ExpenseFormState, athletes: List<ExpenseAthlete>) {
    val colors = MaterialTheme.colorScheme
    val several = state.selected.size > 1
    FormCard(spacing = SportKidTheme.spacing.sm.value.toInt()) {
        Text(stringResource(R.string.expense_form_athletes), modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        Text(stringResource(R.string.expense_form_athletes_hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        athletes.forEach { athlete ->
            AthleteShareRow(athlete, state)
        }
        if (several) {
            GroupLabel(stringResource(R.string.expense_form_split_title))
            SkSegmentedControl(
                labels = listOf(stringResource(R.string.expense_form_split_equal), stringResource(R.string.expense_form_split_custom)),
                selectedIndex = state.mode.ordinal,
                onSelect = { state.mode = SplitMode.entries[it] },
            )
            if (state.mode == SplitMode.Custom) BalanceNote(state.difference)
        }
    }
}

/** Fila de un hijo: casilla (toda la fila izquierda es el control) y su parte del monto. */
@Composable
private fun AthleteShareRow(athlete: ExpenseAthlete, state: ExpenseFormState) {
    val colors = MaterialTheme.colorScheme
    val checked = athlete.id in state.selected
    val share = state.shares.firstOrNull { it.athleteId == athlete.id }
    val custom = state.selected.size > 1 && state.mode == SplitMode.Custom
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = SkDimens.minTouchTarget), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .defaultMinSize(minHeight = SkDimens.minTouchTarget)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { state.toggleAthlete(athlete.id) }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm),
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            SkAvatar(photo = null, name = athlete.firstName, size = 28.dp, placeholderColor = athlete.color(), placeholderContentColor = colors.surface)
            Text(athlete.firstName, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        }
        if (checked && share != null) {
            if (custom) {
                val description = stringResource(R.string.expense_form_share_cd, athlete.firstName)
                SkMoneyField(
                    value = state.custom[athlete.id].orEmpty(),
                    onValueChange = { state.setCustomAmount(athlete.id, it) },
                    modifier = Modifier.semantics { contentDescription = description },
                    amountWidth = 56.dp,
                )
            } else if (state.selected.size > 1) {
                Text(
                    stringResource(R.string.expenses_amount_mxn, share.amountPesos.grouped()),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                )
            }
        }
    }
}

/** Resumen del cuadre de montos por hijo: icono y texto (el color no va solo). */
@Composable
private fun BalanceNote(difference: Int) {
    val colors = MaterialTheme.colorScheme
    val balanced = difference == 0
    val text = when {
        balanced -> stringResource(R.string.expense_form_balanced)
        difference > 0 -> stringResource(R.string.expense_form_missing, stringResource(R.string.expenses_amount_mxn, difference.grouped()))
        else -> stringResource(R.string.expense_form_excess, stringResource(R.string.expenses_amount_mxn, (-difference).grouped()))
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        Icon(
            painterResource(if (balanced) UiR.drawable.ic_status_paid else UiR.drawable.ic_status_pending),
            contentDescription = null,
            tint = if (balanced) SportKidTheme.sportColors.success else colors.tertiary,
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (balanced) SportKidTheme.sportColors.success else colors.tertiary)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@SkPreviews
@Composable
private fun ExpenseFormPreview() = SportKidTheme {
    val today = LocalDate.of(2026, 11, 7)
    ExpenseFormScreen(onClose = {}, onSave = {}, today = today)
}

@SkPreviews
@Composable
private fun ExpenseFormSharedPreview() = SportKidTheme {
    val today = LocalDate.of(2026, 11, 7)
    val state = ExpenseFormState(
        title = "Goggles y gorra", total = "1800", date = today, selected = listOf("mateo", "sofia"),
        mode = SplitMode.Custom, custom = mapOf("mateo" to "1000", "sofia" to "600"),
    )
    ExpenseFormScreen(onClose = {}, onSave = {}, today = today, state = state)
}
