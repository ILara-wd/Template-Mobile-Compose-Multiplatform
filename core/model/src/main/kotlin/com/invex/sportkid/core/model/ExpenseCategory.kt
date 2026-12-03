package com.invex.sportkid.core.model

/** Categoría de un gasto (D-26, `docs/api/expenses-api.md` §4). Una desconocida se trata como [OTHER]. */
enum class ExpenseCategory {
    MONTHLY,
    CLASS,
    EXAM,
    TOURNAMENT,
    COMPETITION,
    RACE,
    EQUIPMENT,
    UNIFORM,
    TRANSPORT,
    OTHER,
    ;

    companion object {
        /** Categorías que el tutor puede elegir al registrar un gasto manual. */
        val manual: List<ExpenseCategory> = listOf(EQUIPMENT, UNIFORM, TRANSPORT, OTHER)

        /** Convierte el código del contrato; uno que la app no conoce es [OTHER]. */
        fun fromCode(code: String?): ExpenseCategory = entries.firstOrNull { it.name == code } ?: OTHER
    }
}
