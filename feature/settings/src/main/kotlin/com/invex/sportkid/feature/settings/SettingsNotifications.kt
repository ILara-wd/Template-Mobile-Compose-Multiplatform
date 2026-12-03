package com.invex.sportkid.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme

/** Anticipación de los recordatorios de eventos (M12). */
enum class ReminderLead(@StringRes val labelRes: Int) {
    NONE(R.string.settings_lead_none),
    ONE_HOUR(R.string.settings_lead_hour),
    ONE_DAY(R.string.settings_lead_day),
    TWO_DAYS(R.string.settings_lead_two_days),
}

/** Diálogo para elegir con cuánta anticipación llegan los recordatorios. */
@Composable
internal fun LeadDialog(selected: ReminderLead, onSelect: (ReminderLead) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_lead)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ReminderLead.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
                            .padding(vertical = SportKidTheme.spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(SportKidTheme.spacing.sm))
                        Text(stringResource(option.labelRes), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) } },
    )
}

@SkPreviews
@Composable
private fun LeadDialogPreview() = SportKidTheme {
    LeadDialog(selected = ReminderLead.TWO_DAYS, onSelect = {}, onDismiss = {})
}
