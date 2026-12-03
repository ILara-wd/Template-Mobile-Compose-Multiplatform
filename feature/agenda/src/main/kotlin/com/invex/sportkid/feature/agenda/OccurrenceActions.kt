package com.invex.sportkid.feature.agenda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SkDimens
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.OccurrenceStatus
import com.invex.sportkid.core.model.Sport
import com.invex.sportkid.core.ui.OccurrenceStatusChip
import com.invex.sportkid.core.ui.SkDatePickerDialog
import com.invex.sportkid.core.ui.SkTimePickerDialog
import com.invex.sportkid.core.ui.iconRes
import com.invex.sportkid.core.ui.shortLabel
import java.time.LocalDate
import java.time.LocalTime

private const val DisabledAlpha = 0.38f

/** Paso del flujo "Mover sesión": primero la fecha y luego la hora. */
private enum class MoveStep { Actions, Date, Time }

/**
 * Acciones de una sesión de entrenamiento: sheet con "Asistió", "Faltó", "Cancelar sesión",
 * "Mover sesión" y "Quitar marca"; "Mover" encadena el selector de fecha y el de hora.
 * [today] decide si se puede pasar lista (fecha efectiva ≤ hoy).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OccurrenceActionsHost(
    event: AgendaEvent,
    today: LocalDate,
    onMark: (OccurrenceStatus) -> Unit,
    onMove: (LocalDate, LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(MoveStep.Actions) }
    var pickedEpochDay by rememberSaveable { mutableStateOf(event.date.toEpochDay()) }
    when (step) {
        MoveStep.Actions -> ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
        ) {
            OccurrenceActionsContent(
                event = event,
                today = today,
                onMark = {
                    onMark(it)
                    onDismiss()
                },
                onMove = { step = MoveStep.Date },
            )
        }

        MoveStep.Date -> SkDatePickerDialog(event.date, onDismiss = onDismiss) {
            pickedEpochDay = it.toEpochDay()
            step = MoveStep.Time
        }

        MoveStep.Time -> SkTimePickerDialog(event.start, onDismiss = onDismiss) {
            onMove(LocalDate.ofEpochDay(pickedEpochDay), it)
            onDismiss()
        }
    }
}

@Composable
internal fun OccurrenceActionsContent(
    event: AgendaEvent,
    today: LocalDate,
    onMark: (OccurrenceStatus) -> Unit,
    onMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val canMark = event.canMarkAttendance(today)
    val cancelled = event.status == OccurrenceStatus.CANCELLED
    val markHint = stringResource(if (cancelled) R.string.agenda_action_cancelled_hint else R.string.agenda_action_future_hint)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = SportKidTheme.spacing.lg)
            .padding(bottom = SportKidTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    event.title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                )
                Text(
                    stringResource(R.string.agenda_action_when, event.date.shortLabel(), event.timeLabel()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            OccurrenceStatusChip(event.status)
        }
        Spacer(Modifier.height(SportKidTheme.spacing.xs))
        ActionRow(
            label = stringResource(R.string.agenda_action_attended),
            icon = OccurrenceStatus.ATTENDED.iconRes,
            onClick = { onMark(OccurrenceStatus.ATTENDED) },
            enabled = canMark,
            hint = markHint.takeUnless { canMark },
        )
        ActionRow(
            label = stringResource(R.string.agenda_action_missed),
            icon = OccurrenceStatus.MISSED.iconRes,
            onClick = { onMark(OccurrenceStatus.MISSED) },
            enabled = canMark,
            hint = markHint.takeUnless { canMark },
        )
        if (!cancelled) {
            ActionRow(
                label = stringResource(R.string.agenda_action_cancel),
                icon = OccurrenceStatus.CANCELLED.iconRes,
                onClick = { onMark(OccurrenceStatus.CANCELLED) },
                tint = colors.error,
            )
            ActionRow(
                label = stringResource(R.string.agenda_action_move),
                icon = R.drawable.ic_training_date,
                onClick = onMove,
            )
        }
        if (event.status != OccurrenceStatus.SCHEDULED) {
            ActionRow(
                label = stringResource(R.string.agenda_action_clear),
                icon = R.drawable.ic_training_clear,
                onClick = { onMark(OccurrenceStatus.SCHEDULED) },
            )
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    icon: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hint: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = SkDimens.minTouchTarget)
            .padding(vertical = SportKidTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
        Spacer(Modifier.width(SportKidTheme.spacing.md))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val PreviewEvent = AgendaEvent(
    id = "tkd-13", date = LocalDate.of(2025, 11, 13), sport = Sport.TAEKWONDO,
    athleteId = AgendaSamples.MATEO, title = "Clase de Poomsae y Combate", start = LocalTime.of(17, 30),
    end = LocalTime.of(19, 0), training = true,
)

@SkPreviews
@Composable
private fun OccurrenceActionsPreview() = SportKidTheme {
    val today = LocalDate.of(2025, 11, 14)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            OccurrenceActionsContent(PreviewEvent, today, onMark = {}, onMove = {})
            OccurrenceActionsContent(PreviewEvent.copy(status = OccurrenceStatus.ATTENDED), today, onMark = {}, onMove = {})
            OccurrenceActionsContent(PreviewEvent.copy(date = LocalDate.of(2025, 11, 20)), today, onMark = {}, onMove = {})
        }
    }
}
