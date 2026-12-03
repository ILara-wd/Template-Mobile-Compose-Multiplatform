package com.invex.sportkid.core.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import com.invex.sportkid.core.designsystem.component.SkPill
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.OccurrenceStatus

/** Texto del estado; `null` para "sin marcar" (no se muestra chip). */
@get:StringRes
val OccurrenceStatus.labelRes: Int?
    get() = when (this) {
        OccurrenceStatus.SCHEDULED -> null
        OccurrenceStatus.ATTENDED -> R.string.occurrence_status_attended
        OccurrenceStatus.MISSED -> R.string.occurrence_status_missed
        OccurrenceStatus.CANCELLED -> R.string.occurrence_status_cancelled
    }

/** Icono del estado; `null` para "sin marcar". */
@get:DrawableRes
val OccurrenceStatus.iconRes: Int?
    get() = when (this) {
        OccurrenceStatus.SCHEDULED -> null
        OccurrenceStatus.ATTENDED -> R.drawable.ic_status_paid
        OccurrenceStatus.MISSED -> R.drawable.ic_status_missed
        OccurrenceStatus.CANCELLED -> R.drawable.ic_status_cancelled
    }

/** Chip del estado de la sesión: "Asistió", "Faltó" o "Cancelada" (icono y texto). No pinta nada si está sin marcar. */
@Composable
fun OccurrenceStatusChip(status: OccurrenceStatus, modifier: Modifier = Modifier) {
    val label = status.labelRes ?: return
    val icon = status.iconRes ?: return
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (status) {
        OccurrenceStatus.ATTENDED -> colors.secondaryContainer to colors.primary
        OccurrenceStatus.MISSED -> colors.errorContainer to colors.onErrorContainer
        else -> colors.surfaceContainerHigh to colors.onSurfaceVariant
    }
    SkPill(
        text = stringResource(label),
        modifier = modifier,
        containerColor = container,
        contentColor = content,
        icon = painterResource(icon),
    )
}

@SkPreviews
@Composable
private fun OccurrenceStatusChipPreview() = SportKidTheme {
    Column(Modifier.padding(SportKidTheme.spacing.lg), verticalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(SportKidTheme.spacing.sm)) {
            OccurrenceStatus.entries.forEach { OccurrenceStatusChip(it) }
        }
    }
}
