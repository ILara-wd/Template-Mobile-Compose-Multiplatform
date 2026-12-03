package com.invex.sportkid.feature.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.invex.sportkid.core.designsystem.component.SkChip
import com.invex.sportkid.core.designsystem.component.SkSelectField
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.PaymentMethod
import com.invex.sportkid.core.ui.SkDatePickerDialog
import com.invex.sportkid.core.ui.labelRes
import com.invex.sportkid.core.ui.shortLabel
import java.time.LocalDate
import com.invex.sportkid.core.ui.R as UiR

/**
 * Diálogo de pago (D-27): fecha de pago (por defecto [today], no puede ser futura) y método
 * opcional. [onConfirm] entrega el [ExpensePayment] para cada gasto de la fila.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PayExpenseDialog(
    title: String,
    amount: String,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (ExpensePayment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var date by rememberSaveable { mutableStateOf(today) }
    var method by rememberSaveable { mutableStateOf<PaymentMethod?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val future = date.isAfter(today)
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expenses_pay_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.md)) {
                Text(
                    stringResource(R.string.expenses_pay_summary, title, amount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SkSelectField(
                    value = date.shortLabel(),
                    onClick = { picking = true },
                    label = stringResource(R.string.expenses_pay_date),
                    helperText = if (future) stringResource(R.string.expenses_pay_date_future) else null,
                    leading = { Icon(painterResource(UiR.drawable.ic_form_date), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
                Text(stringResource(R.string.expenses_pay_method), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(
                    Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm),
                ) {
                    PaymentMethod.entries.forEach { option ->
                        SkChip(
                            stringResource(option.labelRes),
                            selected = method == option,
                            onClick = { method = if (method == option) null else option },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(ExpensePayment(date, method)) }, enabled = !future) {
                Text(stringResource(R.string.expenses_pay_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(UiR.string.dialog_cancel)) } },
    )
    if (picking) {
        SkDatePickerDialog(date, onDismiss = { picking = false }) {
            date = it
            picking = false
        }
    }
}

/** Confirmación de "Quitar este mes" de una mensualidad (D-29): ese mes no se vuelve a generar. */
@Composable
internal fun SkipMonthDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expenses_skip_title)) },
        text = { Text(stringResource(R.string.expenses_skip_message, title), modifier = Modifier.padding(top = SportKidTheme.spacing.xs)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.expenses_skip_month), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(UiR.string.dialog_cancel)) } },
    )
}

@SkPreviews
@Composable
private fun PayExpenseDialogPreview() = SportKidTheme {
    PayExpenseDialog("Examen oficial a Cinta Azul", "$650 MXN", LocalDate.of(2026, 11, 14), onDismiss = {}, onConfirm = {})
}

@SkPreviews
@Composable
private fun SkipMonthDialogPreview() = SportKidTheme {
    SkipMonthDialog("Mensualidad Doyang Central", onDismiss = {}, onConfirm = {})
}
