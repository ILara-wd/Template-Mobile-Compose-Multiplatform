package com.invex.sportkid.feature.agenda

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.invex.sportkid.core.model.OccurrenceStatus
import com.invex.sportkid.core.model.Sport
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Vista de la agenda (control segmentado "Mes / Lista"). */
enum class AgendaView { Month, List }

/**
 * Estado de P06: mes visible, día elegido, vista y filtros. Sobrevive a rotación y muerte de
 * proceso.
 *
 * Filtros: [athleteId] `null` = "Todos"; [sports] vacío = todos los deportes.
 * [overrides] guarda por id de sesión lo que el usuario cambió (asistencia, cancelación, movimiento).
 */
@Stable
class AgendaState(
    month: YearMonth,
    selectedDate: LocalDate,
    view: AgendaView = AgendaView.Month,
    athleteId: String? = null,
    sports: Set<Sport> = emptySet(),
    overrides: Map<String, OccurrenceOverride> = emptyMap(),
) {
    var month by mutableStateOf(month)
    var selectedDate by mutableStateOf(selectedDate)
    var view by mutableStateOf(view)
    var athleteId by mutableStateOf(athleteId)
    var sports by mutableStateOf(sports)
    var overrides by mutableStateOf(overrides)
        private set

    fun select(date: LocalDate) {
        selectedDate = date
        month = YearMonth.from(date)
    }

    fun showMonth(target: YearMonth) {
        month = target
        if (YearMonth.from(selectedDate) != target) selectedDate = target.atDay(1)
    }

    fun toggleSport(sport: Sport) {
        sports = if (sport in sports) sports - sport else sports + sport
    }

    fun matches(event: AgendaEvent): Boolean =
        (athleteId == null || event.athleteId == athleteId) && (sports.isEmpty() || event.sport in sports)

    /** [event] con los cambios del usuario aplicados (estado, fecha y hora; conserva la duración). */
    fun resolve(event: AgendaEvent): AgendaEvent {
        val change = overrides[event.id] ?: return event
        val start = change.start ?: event.start
        return event.copy(
            status = change.status,
            date = change.date ?: event.date,
            start = start,
            end = start.plus(Duration.between(event.start, event.end)),
        )
    }

    /** Marca la sesión (ya resuelta) con [status]; conserva el movimiento si lo tenía. Devuelve el cambio guardado. */
    fun mark(event: AgendaEvent, status: OccurrenceStatus): OccurrenceOverride =
        store(event.id, (overrides[event.id] ?: OccurrenceOverride()).copy(status = status))

    /** Quita la marca (asistió, faltó o cancelada): vuelve a "sin marcar". */
    fun clearMark(event: AgendaEvent): OccurrenceOverride = mark(event, OccurrenceStatus.SCHEDULED)

    /** Mueve la sesión a [date] y [start]. Devuelve el cambio guardado. */
    fun move(event: AgendaEvent, date: LocalDate, start: LocalTime): OccurrenceOverride =
        store(event.id, (overrides[event.id] ?: OccurrenceOverride(event.status)).copy(date = date, start = start))

    private fun store(id: String, change: OccurrenceOverride): OccurrenceOverride {
        overrides = overrides + (id to change)
        return change
    }

    companion object {
        val Saver = listSaver<AgendaState, Any?>(
            save = {
                listOf(it.month.toString(), it.selectedDate.toEpochDay(), it.view.name, it.athleteId, it.sports.map(Sport::name), it.overrides.map(::saveOverride))
            },
            restore = {
                @Suppress("UNCHECKED_CAST")
                AgendaState(
                    month = YearMonth.parse(it[0] as String),
                    selectedDate = LocalDate.ofEpochDay(it[1] as Long),
                    view = AgendaView.valueOf(it[2] as String),
                    athleteId = it[3] as String?,
                    sports = (it[4] as List<String>).map(Sport::valueOf).toSet(),
                    overrides = (it[5] as List<List<Any?>>).associate(::restoreOverride),
                )
            },
        )
    }
}

private fun saveOverride(entry: Map.Entry<String, OccurrenceOverride>): List<Any?> = with(entry.value) {
    listOf(entry.key, status.name, date?.toEpochDay(), start?.toSecondOfDay())
}

private fun restoreOverride(saved: List<Any?>): Pair<String, OccurrenceOverride> = (saved[0] as String) to OccurrenceOverride(
    status = OccurrenceStatus.valueOf(saved[1] as String),
    date = (saved[2] as Long?)?.let(LocalDate::ofEpochDay),
    start = (saved[3] as Int?)?.let { LocalTime.ofSecondOfDay(it.toLong()) },
)

@Composable
fun rememberAgendaState(initialDate: LocalDate = LocalDate.now()): AgendaState =
    rememberSaveable(saver = AgendaState.Saver) { AgendaState(YearMonth.from(initialDate), initialDate) }
