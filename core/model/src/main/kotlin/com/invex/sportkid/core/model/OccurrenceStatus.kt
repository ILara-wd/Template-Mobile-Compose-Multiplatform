package com.invex.sportkid.core.model

/** Estado de una sesión de entrenamiento en la agenda; `SCHEDULED` = sin marcar (agenda-api.md §3). */
enum class OccurrenceStatus { SCHEDULED, ATTENDED, MISSED, CANCELLED }
