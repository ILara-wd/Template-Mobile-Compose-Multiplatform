package com.invex.sportkid.feature.athlete

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.invex.sportkid.core.designsystem.component.SkChip
import com.invex.sportkid.core.designsystem.component.SkFieldLabel
import com.invex.sportkid.core.designsystem.component.SkTextField
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.CompetitionBranch
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.BeltSelectField
import com.invex.sportkid.core.ui.SportSectionCard
import com.invex.sportkid.core.ui.labelRes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Datos por deporte de P04: cinta y escuela (TKD), club (natación) y rama de competencia (D-8). */
@Composable
internal fun SportDetailSections(state: CreateAthleteState) {
    if (Sport.TAEKWONDO in state.sports) {
        SportSectionCard(Sport.TAEKWONDO, stringResource(R.string.athlete_tkd_section)) {
            BeltSelectField(
                belt = state.belt,
                onBeltChange = { state.belt = it },
                label = stringResource(R.string.athlete_tkd_belt),
                placeholder = stringResource(R.string.athlete_tkd_belt_placeholder),
                trailingIcon = painterResource(R.drawable.ic_athlete_chevron_down),
            )
            SkTextField(
                value = state.tkdSchool,
                onValueChange = { state.tkdSchool = it },
                label = stringResource(R.string.athlete_tkd_school),
                placeholder = stringResource(R.string.athlete_tkd_school_placeholder),
            )
        }
    }
    if (Sport.SWIMMING in state.sports) {
        SportSectionCard(Sport.SWIMMING, stringResource(R.string.athlete_swimming_section)) {
            SkTextField(
                value = state.swimmingClub,
                onValueChange = { state.swimmingClub = it },
                label = stringResource(R.string.athlete_swimming_club),
                placeholder = stringResource(R.string.athlete_swimming_club_placeholder),
            )
        }
    }
    if (state.needsBranch) {
        BranchSelector(selected = state.branch, onSelect = { state.branch = it })
    }
}

/** Rama de competencia opcional: tocar la elegida otra vez la quita. */
@Composable
private fun BranchSelector(selected: CompetitionBranch?, onSelect: (CompetitionBranch?) -> Unit) {
    val spacing = SportKidTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SkFieldLabel(stringResource(R.string.athlete_branch_label))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            CompetitionBranch.entries.forEach { branch ->
                SkChip(
                    text = stringResource(branch.labelRes),
                    selected = branch == selected,
                    onClick = { onSelect(branch.takeIf { it != selected }) },
                )
            }
        }
        Text(
            stringResource(R.string.athlete_branch_helper),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BirthDatePickerDialog(initialMillis: Long?, onConfirm: (Long?) -> Unit, onDismiss: () -> Unit) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.selectedDateMillis) }) {
                Text(stringResource(R.string.athlete_dialog_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.athlete_dialog_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

/** "15 de mayo de 2015". El DatePicker entrega medianoche UTC. */
internal fun formatBirthDate(millis: Long): String =
    SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX"))
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(millis))

@SkPreviews
@Composable
private fun SportDetailSectionsPreview() = SportKidTheme {
    val state = remember {
        CreateAthleteState(
            CreateAthleteState.Empty.copy(
                sports = setOf(Sport.SWIMMING, Sport.ATHLETICS),
                swimmingClub = "Club Acuático Olímpico Los Pinos",
                branch = CompetitionBranch.FEMALE,
            ),
        )
    }
    Column(
        Modifier.padding(SportKidTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xl),
    ) {
        SportDetailSections(state)
    }
}
