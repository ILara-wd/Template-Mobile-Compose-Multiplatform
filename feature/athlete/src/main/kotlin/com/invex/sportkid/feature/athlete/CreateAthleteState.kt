package com.invex.sportkid.feature.athlete

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.invex.sportkid.core.model.Belt
import com.invex.sportkid.core.model.CompetitionBranch
import com.invex.sportkid.core.model.Sport

/**
 * Datos capturados en P04 al guardar. [lastName] vacío = sin apellidos (D-7); [branch] solo aplica a
 * natación y atletismo (D-8).
 */
@Immutable
data class AthleteDraft(
    val firstName: String,
    val lastName: String,
    val birthDateMillis: Long?,
    val colorIndex: Int,
    val sports: Set<Sport>,
    val belt: Belt?,
    val tkdSchool: String,
    val swimmingClub: String,
    val branch: CompetitionBranch? = null,
)

/** Estado del formulario de alta. Sobrevive a rotación y muerte de proceso. */
class CreateAthleteState(initial: AthleteDraft = Empty) {
    var firstName by mutableStateOf(initial.firstName)
    var lastName by mutableStateOf(initial.lastName)
    var birthDateMillis by mutableStateOf(initial.birthDateMillis)
    var colorIndex by mutableStateOf(initial.colorIndex)
    var sports by mutableStateOf(initial.sports)
    var belt by mutableStateOf(initial.belt)
    var tkdSchool by mutableStateOf(initial.tkdSchool)
    var swimmingClub by mutableStateOf(initial.swimmingClub)
    var branch by mutableStateOf(initial.branch)

    val canSave: Boolean get() = firstName.isNotBlank() && sports.isNotEmpty()

    /** La rama solo se pide si practica natación o atletismo. */
    val needsBranch: Boolean get() = Sport.SWIMMING in sports || Sport.ATHLETICS in sports

    fun toggleSport(sport: Sport, selected: Boolean) {
        sports = if (selected) sports + sport else sports - sport
    }

    fun toDraft() = AthleteDraft(
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        birthDateMillis = birthDateMillis,
        colorIndex = colorIndex,
        sports = sports,
        belt = belt,
        tkdSchool = tkdSchool.trim(),
        swimmingClub = swimmingClub.trim(),
        branch = branch.takeIf { needsBranch },
    )

    companion object {
        val Empty = AthleteDraft("", "", null, 0, emptySet(), null, "", "")

        val Saver = listSaver<CreateAthleteState, Any?>(
            save = {
                listOf(
                    it.firstName, it.lastName, it.birthDateMillis, it.colorIndex,
                    it.sports.map(Sport::name), it.belt?.name, it.tkdSchool, it.swimmingClub, it.branch?.name,
                )
            },
            restore = {
                @Suppress("UNCHECKED_CAST")
                CreateAthleteState(
                    AthleteDraft(
                        firstName = it[0] as String,
                        lastName = it[1] as String,
                        birthDateMillis = it[2] as Long?,
                        colorIndex = it[3] as Int,
                        sports = (it[4] as List<String>).map(Sport::valueOf).toSet(),
                        belt = (it[5] as String?)?.let(Belt::valueOf),
                        tkdSchool = it[6] as String,
                        swimmingClub = it[7] as String,
                        branch = (it[8] as String?)?.let(CompetitionBranch::valueOf),
                    ),
                )
            },
        )
    }
}

@Composable
fun rememberCreateAthleteState(initial: AthleteDraft = CreateAthleteState.Empty): CreateAthleteState =
    rememberSaveable(saver = CreateAthleteState.Saver) { CreateAthleteState(initial) }
