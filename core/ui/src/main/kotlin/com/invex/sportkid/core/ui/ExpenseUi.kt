package com.invex.sportkid.core.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.invex.sportkid.core.model.ExpenseCategory
import com.invex.sportkid.core.model.PaymentMethod

/** Etiqueta en minúsculas de la categoría ("mensualidad"); el desglose la une con "y". */
@get:StringRes
val ExpenseCategory.labelRes: Int
    get() = when (this) {
        ExpenseCategory.MONTHLY -> R.string.expense_category_monthly
        ExpenseCategory.CLASS -> R.string.expense_category_class
        ExpenseCategory.EXAM -> R.string.expense_category_exam
        ExpenseCategory.TOURNAMENT -> R.string.expense_category_tournament
        ExpenseCategory.COMPETITION -> R.string.expense_category_competition
        ExpenseCategory.RACE -> R.string.expense_category_race
        ExpenseCategory.EQUIPMENT -> R.string.expense_category_equipment
        ExpenseCategory.UNIFORM -> R.string.expense_category_uniform
        ExpenseCategory.TRANSPORT -> R.string.expense_category_transport
        ExpenseCategory.OTHER -> R.string.expense_category_other
    }

/** Icono de la categoría (tintable); el gasto no trae icono propio (D-26). */
@get:DrawableRes
val ExpenseCategory.iconRes: Int
    get() = when (this) {
        ExpenseCategory.MONTHLY -> R.drawable.ic_expenses_monthly
        ExpenseCategory.CLASS -> R.drawable.ic_expenses_class
        ExpenseCategory.EXAM -> R.drawable.ic_expenses_exam
        ExpenseCategory.TOURNAMENT -> R.drawable.ic_expenses_tournament
        ExpenseCategory.COMPETITION -> R.drawable.ic_expenses_competition
        ExpenseCategory.RACE -> R.drawable.ic_expenses_race
        ExpenseCategory.EQUIPMENT -> R.drawable.ic_expenses_equipment
        ExpenseCategory.UNIFORM -> R.drawable.ic_expenses_uniform
        ExpenseCategory.TRANSPORT -> R.drawable.ic_expenses_transport
        ExpenseCategory.OTHER -> R.drawable.ic_expenses_other
    }

/** Nombre del método de pago. */
@get:StringRes
val PaymentMethod.labelRes: Int
    get() = when (this) {
        PaymentMethod.CASH -> R.string.payment_method_cash
        PaymentMethod.CARD -> R.string.payment_method_card
        PaymentMethod.TRANSFER -> R.string.payment_method_transfer
        PaymentMethod.OTHER -> R.string.payment_method_other
    }
