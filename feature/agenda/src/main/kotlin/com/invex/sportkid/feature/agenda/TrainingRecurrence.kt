package com.invex.sportkid.feature.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.invex.sportkid.core.designsystem.component.SkChip
import com.invex.sportkid.core.designsystem.component.SkFormLabel
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SkDimens
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.designsystem.theme.full
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.FormCard
import com.invex.sportkid.core.ui.SkDatePickerDialog
import com.invex.sportkid.core.ui.shortLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import com.invex.sportkid.core.ui.R as UiR

/** Qué sesiones alcanza un cambio al editar un entrenamiento repetido (agenda-api.md §2). */
enum class EditScope { ThisOnly, ThisAndFollowing, All }

private val WeekdayChipCircle = SkDimens.minTouchTarget - 12.dp

/** Nombre completo del día ("Lunes"), con los textos de fechas de `core:ui`. */
@Composable
private fun DayOfWeek.fullName(): String = stringArrayResource(UiR.array.date_weekdays)[value % 7]

/** Campo de fecha u hora de P07: etiqueta arriba y valor con icono en una caja `surfaceContainerLow`. */
@Composable
internal fun PickerField(label: String, value: String, icon: Painter, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.secondary)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(colors.surfaceContainerLow)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .padding(horizontal = SportKidTheme.spacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary)
            Spacer(Modifier.width(SportKidTheme.spacing.sm))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Sección "Repetir" de P07: chips L M M J V S D (selección múltiple), resumen de la regla y, con
 * al menos un día, "Hasta" con "Sin fecha de fin" o una fecha. Sin días es una sesión única.
 */
@Composable
internal fun RecurrenceCard(state: NewTrainingState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var picking by rememberSaveable { mutableStateOf(false) }
    FormCard(modifier, spacing = 12) {
        SkFormLabel(stringResource(R.string.training_repeat)) {
            Text(
                stringResource(R.string.training_repeat_hint),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondary,
            )
        }
        WeekdayChips(selected = state.weekdays, onToggle = state::toggleWeekday)
        if (state.repeats) {
            Text(
                recurrenceSummary(state),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            UntilField(state, onPick = { picking = true })
        }
    }
    if (picking) {
        SkDatePickerDialog(state.validUntil ?: state.validFrom, onDismiss = { picking = false }) {
            state.validUntil = it
            picking = false
        }
    }
}

@Composable
private fun WeekdayChips(selected: Set<DayOfWeek>, onToggle: (DayOfWeek) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xs)) {
        DayOfWeek.entries.forEach { day ->
            WeekdayChip(day, day in selected, onToggle = { onToggle(day) }, modifier = Modifier.weight(1f))
        }
    }
}

/** Día de la semana: círculo con la inicial; el área táctil mide 48dp de alto y la lee TalkBack con el nombre completo. */
@Composable
private fun WeekdayChip(day: DayOfWeek, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val name = day.fullName()
    Box(
        modifier
            .heightIn(min = SkDimens.minTouchTarget)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(WeekdayChipCircle)
                .clip(MaterialTheme.shapes.full)
                .background(if (selected) colors.primary else colors.surfaceContainer)
                .border(1.dp, if (selected) colors.primary else colors.outlineVariant, MaterialTheme.shapes.full),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.first().uppercase(),
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UntilField(state: NewTrainingState, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        Text(stringResource(R.string.training_until), style = MaterialTheme.typography.labelSmall, color = colors.secondary)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
            SkChip(
                text = stringResource(R.string.training_until_none),
                selected = state.validUntil == null,
                onClick = { state.validUntil = null },
                height = SkDimens.minTouchTarget,
                containerColor = colors.surfaceContainer,
                contentColor = colors.onSurfaceVariant,
            )
            SkChip(
                text = state.validUntil?.shortLabel() ?: stringResource(R.string.training_until_pick),
                selected = state.validUntil != null,
                onClick = onPick,
                icon = painterResource(R.drawable.ic_training_date),
                height = SkDimens.minTouchTarget,
                containerColor = colors.surfaceContainer,
                contentColor = colors.onSurfaceVariant,
            )
        }
        if (!state.validUntilValid) {
            Text(stringResource(R.string.training_until_error), style = MaterialTheme.typography.bodySmall, color = colors.error)
        }
    }
}

/** "Lunes y miércoles · desde Lun 7 dic" (con "hasta …" si hay fin). */
@Composable
private fun recurrenceSummary(state: NewTrainingState): String {
    val names = state.weekdays.sorted().map { it.fullName().lowercase() }
    val days = if (names.size == 1) {
        names.first()
    } else {
        stringResource(R.string.training_days_and, names.dropLast(1).joinToString(", "), names.last())
    }.replaceFirstChar { it.titlecase(Locale("es", "MX")) }
    val from = state.validFrom.shortLabel()
    val until = state.validUntil
    return if (until == null) {
        stringResource(R.string.training_repeat_summary_from, days, from)
    } else {
        stringResource(R.string.training_repeat_summary_until, days, from, until.shortLabel())
    }
}

/**
 * Diálogo "¿Qué sesiones quieres cambiar?" al editar un entrenamiento repetido: solo esta, esta y
 * las siguientes o todas. Listo para cuando P07 tenga modo edición.
 */
@Composable
fun RecurrenceScopeDialog(
    onDismiss: () -> Unit,
    onConfirm: (EditScope) -> Unit,
    modifier: Modifier = Modifier,
    initial: EditScope = EditScope.ThisOnly,
) {
    var scope by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.training_scope_title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ScopeOption(R.string.training_scope_this_only, R.string.training_scope_this_only_hint, scope == EditScope.ThisOnly) { scope = EditScope.ThisOnly }
                ScopeOption(R.string.training_scope_following, R.string.training_scope_following_hint, scope == EditScope.ThisAndFollowing) { scope = EditScope.ThisAndFollowing }
                ScopeOption(R.string.training_scope_all, R.string.training_scope_all_hint, scope == EditScope.All) { scope = EditScope.All }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(scope) }) { Text(stringResource(R.string.training_scope_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(UiR.string.dialog_cancel)) } },
    )
}

@Composable
private fun ScopeOption(label: Int, hint: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = SkDimens.minTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = SportKidTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(SportKidTheme.spacing.md))
        Column {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun previewDraft(weekdays: Set<DayOfWeek>, until: LocalDate?) = TrainingDraft(
    athleteId = AgendaSamples.MATEO, sport = Sport.TAEKWONDO, validFrom = LocalDate.of(2025, 12, 8),
    start = LocalTime.of(17, 30), durationMinutes = 90, place = "Doyang Central", costPesos = 150, paid = false,
    reminder = TrainingReminder.OneHour, notes = "", weekdays = weekdays, validUntil = until,
)

@SkPreviews
@Composable
private fun RecurrenceCardPreview() = SportKidTheme {
    Column(Modifier.padding(SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.lg)) {
        RecurrenceCard(NewTrainingState(previewDraft(emptySet(), null)))
        RecurrenceCard(NewTrainingState(previewDraft(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), null)))
        RecurrenceCard(NewTrainingState(previewDraft(setOf(DayOfWeek.FRIDAY), LocalDate.of(2025, 12, 1))))
    }
}

@SkPreviews
@Composable
private fun RecurrenceScopeDialogPreview() = SportKidTheme {
    RecurrenceScopeDialog(onDismiss = {}, onConfirm = {}, initial = EditScope.ThisAndFollowing)
}
