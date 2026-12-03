package com.invex.sportkid.core.ui

import androidx.annotation.StringRes
import com.invex.sportkid.core.model.CompetitionBranch

/** Nombre visible de la rama de competencia ("Femenil", "Varonil"). */
@get:StringRes
val CompetitionBranch.labelRes: Int
    get() = when (this) {
        CompetitionBranch.FEMALE -> R.string.competition_branch_female
        CompetitionBranch.MALE -> R.string.competition_branch_male
    }
