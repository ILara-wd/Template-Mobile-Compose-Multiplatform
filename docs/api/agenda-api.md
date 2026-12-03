# API de agenda y resultados

| Dato | Valor |
|------|-------|
| Para qué | Registrar entrenamientos con regla semanal y su pase de lista, eventos sueltos (exámenes, torneos, competencias, carreras) con su resultado, y derivar logros y asistencia |
| Pantallas | P05 Inicio, P06 Agenda, P07 Entrenamiento, O4 Registro rápido, P09–P15 (pestañas y formularios por deporte) |
| Depende de | Deportistas y deportes ([athletes-api.md](athletes-api.md)), reglas de escritura y `/sync` ([sync-api.md](sync-api.md)) |
| Tipos de `/sync` | `training`, `trainingOccurrence`, `event`, `eventResult`, `achievement` |
| Fecha | 2026-12-02 |

## 1. Endpoints

Todos van **en cola** (funcionan sin conexión) y exigen rol `OWNER` o `EDITOR` en el deportista (D-1). Un
`VIEWER` solo los recibe por `/sync`.

| Método | Ruta | Éxito | Errores |
|--------|------|-------|---------|
| PUT | `/trainings/{trainingId}` | 201 / 200 `Training` | 403, 404, 409 `VERSION_CONFLICT` / `TRAINING_HAS_HISTORY`, 422 |
| DELETE | `/trainings/{trainingId}?baseVersion=` | 204 | 403, 409 `VERSION_CONFLICT` / `EXPENSE_PAID` |
| PUT | `/trainings/{trainingId}/occurrences/{date}` | 201 / 200 `TrainingOccurrence` | 403, 404, 409, 422 |
| DELETE | `/trainings/{trainingId}/occurrences/{date}?baseVersion=` | 204 (vuelve a lo que dice la regla) | 403, 409 |
| PUT | `/events/{eventId}` | 201 / 200 `Event` | 403, 404, 409 `VERSION_CONFLICT` / `EXPENSE_PAID`, 422 |
| DELETE | `/events/{eventId}?baseVersion=` | 204 | 403, 409 `VERSION_CONFLICT` / `EXPENSE_PAID` |
| PUT | `/events/{eventId}/result` | 201 / 200 `EventResult` | 403, 404, 409, 422 |

No hay `GET`: la app lee de su base local, que llena `/sync`. Inicio (P05) tampoco tiene endpoint (§8).

## 2. Entrenamientos (`Training`)

Un entrenamiento es una **regla** (D-5): días de la semana, horario y vigencia. La app expande las ocurrencias
localmente para la semana o el mes que muestra; el servidor no guarda una fila por clase, solo las que tienen algo
distinto a la regla (§3).

```json
{
  "baseVersion": null,
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "TAEKWONDO",
  "title": null,
  "weekdays": ["MONDAY", "WEDNESDAY"],
  "startsAt": "17:30",
  "durationMinutes": 90,
  "place": "Doyang Central",
  "validFrom": "2026-12-07",
  "validUntil": null,
  "cost": { "amountCents": 15000, "currency": "MXN" },
  "reminder": "ONE_HOUR",
  "notes": "Llevar dobok limpio, espinilleras y botella de agua"
}
```

| Campo | Regla |
|-------|-------|
| `athleteId` | Requerido; no cambia después de crear (otro valor → 422 `NOT_AVAILABLE`) |
| `sport` | El deportista debe tener ese `AthleteSport`; si no, 422 `NOT_AVAILABLE` |
| `title` | Opcional, hasta 60. `null` → la app muestra "Entrenamiento de Taekwondo" |
| `weekdays` | 0–7 de `MONDAY`…`SUNDAY`, sin repetir (`DUPLICATED`), en orden de la semana. **Vacío = sesión única** en `validFrom` |
| `startsAt` | `HH:mm`, hora local del lugar |
| `durationMinutes` | 15–480 (P07 ofrece 45, 60, 90 y 120) |
| `place` | Requerido, 1–120 |
| `validFrom` | Requerido. Primera fecha de la regla; en sesión única, la fecha de la sesión |
| `validUntil` | Opcional, ≥ `validFrom` (`OUT_OF_RANGE`). `null` = sin fin. En sesión única se ignora |
| `cost` | Opcional; costo **por sesión** (§6). `amountCents` ≥ 0, `currency` ISO 4217 |
| `reminder` | `NONE`, `ONE_HOUR`, `ONE_DAY`, `TWO_DAYS` (`TrainingReminder`) o `null` = la preferencia de la cuenta (`Me.preferences.reminderLead`) |
| `notes` | Opcional, hasta 500 ("Notas y equipo para tutores") |

**Ocurrencias de la regla:** cada fecha `d` con `validFrom ≤ d ≤ validUntil` cuyo día de la semana esté en
`weekdays`. Las fechas y horas son de reloj local (sin zona); los recordatorios se calculan con `Me.timeZone` de
cada tutor.

### Editar "solo esta", "esta y las siguientes" o "todas"

| Opción en la app | Qué se envía |
|------------------|--------------|
| Solo esta sesión (cancelar, mover, cambiar lugar) | `PUT /trainings/{id}/occurrences/{date}` (§3) |
| Esta y las siguientes | Dos `PUT` en la cola: el entrenamiento original con `validUntil` = día anterior, y uno **nuevo** (id nuevo) con los cambios y `validFrom` = esa fecha |
| Todas | `PUT /trainings/{id}` con los cambios |
| Dejar de ir | `PUT /trainings/{id}` con `validUntil`: conserva el historial |

Un `PUT` que cambia `weekdays`, `validFrom` o `validUntil` de modo que una ocurrencia con asistencia marcada
(`ATTENDED` o `MISSED`) quede fuera de la regla responde **409 `TRAINING_HAS_HISTORY`** con `dates`. La app usa
entonces "esta y las siguientes" para no perder la asistencia.

`DELETE` es para un entrenamiento capturado por error: borra sus ocurrencias y sus cargos pendientes. Si tiene
algún cargo **pagado** responde **409 `EXPENSE_PAID`**: hay que desmarcar el pago o usar `validUntil`.

## 3. Ocurrencias y pase de lista (`TrainingOccurrence`)

Solo existe una ocurrencia guardada cuando difiere de la regla: tiene asistencia, se canceló o se movió. Id en
`/sync`: `{trainingId}/{date}`, donde `date` es la fecha **original** que da la regla.

```json
{
  "baseVersion": null,
  "status": "ATTENDED",
  "override": null,
  "note": null
}
```

Mover una sesión:

```json
{
  "baseVersion": 1,
  "status": "SCHEDULED",
  "override": { "date": "2026-12-10", "startsAt": "18:00", "durationMinutes": null, "place": "Gimnasio B" },
  "note": "Cambio por posada del doyang"
}
```

| Campo | Regla |
|-------|-------|
| `{date}` | Debe ser una ocurrencia de la regla; si no, 422 `NOT_AVAILABLE` |
| `status` | `SCHEDULED` (sin marcar), `ATTENDED` (asistió), `MISSED` (faltó), `CANCELLED` (no hubo clase) |
| `ATTENDED` / `MISSED` | Solo si la fecha efectiva ya llegó (≤ hoy en la zona del usuario); si no, 422 `OUT_OF_RANGE` |
| `override` | Opcional. Cada campo `null` conserva el de la regla. `date` mueve la sesión (fecha efectiva) |
| `note` | Opcional, hasta 200 |

`DELETE` quita la ocurrencia guardada: vuelve a ser una sesión normal sin marcar.

### Asistencia (`AthleteSport.attendancePercent`, D-3)

La calculan el servidor y la app sin conexión con la misma regla:

1. Se toman las ocurrencias de todos los entrenamientos del deportista **en ese deporte** cuya fecha efectiva
   esté en los **últimos 90 días**, de `hoy − 89` a `hoy` inclusive.
2. Cuentan solo las marcadas: `A` = `ATTENDED`, `M` = `MISSED`. Las `CANCELLED` y las no marcadas no cuentan
   (los tutores no siempre pasan lista).
3. `attendancePercent = round(100 × A / (A + M))`, redondeando .5 hacia arriba. Con `A + M = 0` → `null`.

## 4. Eventos (`Event`)

Un evento es un compromiso de una sola fecha. `kind` define qué detalles lleva y qué resultado acepta.

| `kind` | Deporte | Formulario | Detalles |
|--------|---------|------------|----------|
| `BELT_EXAM` | `TAEKWONDO` | P10 | `targetBelt` |
| `TOURNAMENT` | `TAEKWONDO` | P11 | `modality`, `division` |
| `SWIM_MEET` | `SWIMMING` | P13 | `pool`, `level` |
| `RACE` | `ATHLETICS` | P15 | `distanceMeters`, `raceType` |
| `OTHER` | Cualquiera | — (reservado: junta, festival) | — |

```json
{
  "baseVersion": null,
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "TAEKWONDO",
  "kind": "BELT_EXAM",
  "name": "Examen oficial de promoción a cinta azul",
  "place": "Gimnasio Doyang Central (Pista B)",
  "date": "2026-12-14",
  "startsAt": "09:00",
  "endsAt": "11:30",
  "cost": { "amountCents": 65000, "currency": "MXN" },
  "reminder": null,
  "notes": "Llegar 30 min antes",
  "beltExam": { "targetBelt": "BLUE" }
}
```

Los demás `kind` llevan su objeto en lugar de `beltExam`:

```json
{ "tournament": { "modality": "COMBAT", "division": "Infantil -30 kg" } }
{ "swimMeet": { "pool": "SHORT_25", "level": "Estatal" } }
{ "race": { "distanceMeters": 3000, "raceType": "FLAT" } }
```

| Campo | Regla |
|-------|-------|
| `athleteId`, `kind` | Requeridos; no cambian después de crear (422 `NOT_AVAILABLE`) |
| `sport` | Debe corresponder al `kind` (tabla de arriba) y el deportista debe tenerlo; si no, 422 `NOT_AVAILABLE` |
| `name` | Opcional en `BELT_EXAM` (la app muestra "Examen de cinta"); requerido en los demás, hasta 120 |
| `place` | Requerido, 1–120 (sede, pista o alberca) |
| `date` | Requerida |
| `startsAt`, `endsAt` | `HH:mm` opcionales; `endsAt` > `startsAt` (`OUT_OF_RANGE`) |
| `cost` | Opcional (cuota, inscripción, derechos de examen). Genera un gasto ligado (§6) |
| `reminder` | Como en `Training` |
| `notes` | Opcional, hasta 500. Es el `tip` que la Agenda muestra al elegir el día |
| `beltExam.targetBelt` | Requerido; debe ser posterior a la cinta actual del deportista (`OUT_OF_RANGE`) |
| `tournament.modality` | `COMBAT` o `FORMS` (`TournamentModality`) |
| `tournament.division` | Opcional, hasta 60 (categoría en P11) |
| `swimMeet.pool` | `SHORT_25` o `LONG_50` (`PoolLength`) |
| `swimMeet.level` | Opcional, hasta 40 ("Estatal", "Interclubes") |
| `race.distanceMeters` | 50–100000 (P15 ofrece 100, 400, 1000, 3000, 5000 u "Otra") |
| `race.raceType` | `FLAT` o `HURDLES` (`RaceType`) |

Solo lectura en la respuesta: `id`, `hasResult` y `ResourceMeta`. La Agenda pinta como "Torneo / Especial"
(`AgendaEvent.special`) todo evento cuyo `kind` no es `OTHER`.

`DELETE` borra el evento con su resultado, sus logros y su gasto ligado pendiente. Si el gasto ya está pagado,
**409 `EXPENSE_PAID`**.

## 5. Resultados (`EventResult`)

El resultado es un recurso aparte, con su propia versión. Id en `/sync` = `eventId`.

**Por qué aparte:** casi siempre se captura después del evento y a veces lo captura el otro tutor. Si viviera
dentro del evento, corregir la hora del torneo y registrar la medalla al mismo tiempo chocaría
(`VERSION_CONFLICT`). Los formularios P10, P11, P13 y P15 guardan ambos: el `PUT` del evento y después el del
resultado, en ese orden en la cola.

```json
{ "baseVersion": null, "beltExam": { "status": "PASSED" } }
```

```json
{ "baseVersion": null, "tournament": { "medal": "GOLD" } }
```

```json
{
  "baseVersion": 2,
  "swimMeet": {
    "races": [
      { "style": "FREESTYLE", "distanceMeters": 50, "relay": false, "timeCentis": 3885, "medal": "GOLD", "place": 1 },
      { "style": "BACKSTROKE", "distanceMeters": 50, "relay": false, "timeCentis": 4612, "medal": "PARTICIPATION", "place": 5 },
      { "style": "MEDLEY", "distanceMeters": 100, "relay": true, "timeCentis": null, "medal": "PENDING", "place": null }
    ]
  }
}
```

```json
{ "baseVersion": null, "race": { "timeCentis": 172100, "medal": "BRONZE", "place": 3 } }
```

| Campo | Regla |
|-------|-------|
| Objeto | Solo el del `kind` del evento; otro → 422 `NOT_AVAILABLE`. `OTHER` no acepta resultado |
| `beltExam.status` | `PENDING`, `PASSED`, `FAILED` (`ExamResult`, README §5.3) |
| `medal` | `GOLD`, `SILVER`, `BRONZE`, `PARTICIPATION`, `PENDING` (`MedalResult`, README §5.4). En P13 "Finalista" = `PARTICIPATION`; en P15 "Finalista" = `PARTICIPATION` y "Por definir" = `PENDING` |
| `place` | Opcional, 1–999. Si es 1, 2 o 3, `medal` debe ser `GOLD`, `SILVER` o `BRONZE` respectivamente (`OUT_OF_RANGE`) |
| `timeCentis` | Tiempo en **centésimas de segundo**, entero > 0. Natación hasta 359999 (59:59.99); atletismo hasta 35999999 (9:59:59.99) |
| `swimMeet.races` | 1–20 pruebas. `style` (`SwimStyle`), `distanceMeters` 25, 50, 100, 200, 400, 800 o 1500, `relay` booleano |
| Fecha | Un resultado distinto de `PENDING` exige que el evento ya haya ocurrido (`date` ≤ hoy en la zona del usuario); si no, 422 `OUT_OF_RANGE` en `date` |

Solo lectura en la respuesta: `personalBest` en cada prueba con tiempo (§7) y `ResourceMeta`.

### Examen aprobado

Al guardar `beltExam.status: PASSED`, el servidor actualiza el `AthleteSport` de Taekwondo del deportista en la
misma transacción:

- `taekwondo.belt` = `targetBelt` del evento.
- Agrega `{ belt, achievedOn: event.date, eventId }` a `beltHistory`.

Si después el resultado deja de ser `PASSED` (corrección), quita ese paso de `beltHistory` (lo identifica por
`eventId`) y `belt` vuelve al último paso que quede. Ambos cambios llegan por `/sync` como un `athleteSport` nuevo.
Sin conexión, la app hace lo mismo en su base local y la versión del servidor la reemplaza al sincronizar.

## 6. Costo y pago

- El costo vive en el evento o el entrenamiento (`cost`). El **estado de pago no**: vive en el gasto ligado, para
  que Gastos (P16) tenga una sola fuente (fase 4, `expenses-api.md`).
- Un evento con `cost` genera un gasto ligado con **el mismo id que el evento** (`source: EVENT`). Cambiar el costo
  actualiza el gasto; quitarlo lo borra, salvo que ya esté pagado (409 `EXPENSE_PAID`).
- Un entrenamiento con `cost` genera un gasto ligado **por sesión no cancelada al llegar su fecha**, con id
  `{trainingId}:{date}` (`source: TRAINING`; `:` y no `/` porque el id va en la ruta `/expenses/{expenseId}`). La mensualidad no va aquí: es un gasto recurrente (fase 4).
- "¿Ya está pagado?" de P07, P10, P11, P13 y P15 encola, después del `PUT` del evento, el pago del gasto ligado
  (`PUT /expenses/{id}/payment`, fase 4). En P07 aplica a la primera sesión.
- Un `VIEWER` ve `cost` pero no recibe el gasto ligado, así que no ve si está pagado ([athletes-api.md](athletes-api.md) §2).

## 7. Logros (`Achievement`, D-4)

Los genera el servidor al guardar resultados; nadie los escribe. Sin conexión, la app los calcula con las mismas
reglas y la versión del servidor los reemplaza. Id determinista, para que los dos lados den el mismo:
`{eventId}/{kind}/{n}`, con `n` = índice de la prueba en `swimMeet.races` (0 en los demás).

```json
{
  "id": "1b7e9c34-5a2d-4f6e-8b1c-0d9e8f7a6b5c/RECORD/0",
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "SWIMMING",
  "kind": "RECORD",
  "eventId": "1b7e9c34-5a2d-4f6e-8b1c-0d9e8f7a6b5c",
  "occurredOn": "2026-11-29",
  "medal": "GOLD",
  "belt": null,
  "record": { "style": "FREESTYLE", "distanceMeters": 50, "pool": "SHORT_25", "raceType": null, "timeCentis": 3885, "previousCentis": 4010 },
  "updatedAt": "2026-11-29T14:10:00-06:00",
  "version": 1
}
```

| `kind` | Se genera cuando | Campos |
|--------|------------------|--------|
| `MEDAL` | `medal` es `GOLD`, `SILVER` o `BRONZE` en un torneo, una carrera o cada prueba de natación | `medal` |
| `BELT` | Un examen pasa a `PASSED` | `belt` (= `targetBelt`) |
| `RECORD` | Un tiempo mejora la marca personal anterior (abajo) | `record` con `timeCentis` y `previousCentis` |

**Marca personal.** La clave es, en natación, `style` + `distanceMeters` + `pool`, sin relevos; en atletismo,
`distanceMeters` + `raceType`. Las marcas se ordenan por fecha del evento, luego `startsAt` (sin hora va al
final del día) y luego `eventId`. Un tiempo es `RECORD` si es **estrictamente menor** que todas las marcas
anteriores con la misma clave **y existe al menos una anterior**: la primera marca no es récord.
`personalBest` en el resultado es otra cosa: marca si ese tiempo es hoy el mejor de su clave (la insignia
"Récord" de P14 y `BestMark` de P12).

Cambiar o borrar un resultado recalcula los logros del deportista en esa clave: un logro que ya no aplica llega
por `/sync` con `deletedAt`. El texto ("¡Nuevo récord personal en 50 m de crol! (-1.25)") lo arma la app.

Las medallas del perfil (P08, `Medals`) y de la vista previa de invitación son el conteo de logros `MEDAL` por
`medal`.

## 8. Inicio (P05) sin endpoint

Inicio se arma con lo que ya está en la base local:

| Bloque de P05 | Tipos de `/sync` |
|---------------|------------------|
| Chips por hijo | `athlete` |
| Banner de la semana y próximo compromiso | Ocurrencias de `training` (expandidas, con `trainingOccurrence`) y `event` desde ahora |
| Logros recientes (O7) | `achievement`, por `occurredOn` descendente |
| Gasto del mes por deporte (O8) | `expense` (fase 4); un `VIEWER` no ve este bloque |

## 9. Decisiones de esta fase (2026-12-02)

Tomadas al redactar el contrato. D-16, D-20, D-21 y D-22 se revisaron con el equipo y quedaron confirmadas
sin cambios el 2026-12-02.

| # | Decisión |
|---|----------|
| D-14 | Entrenamiento con `weekdays` vacío = sesión única, para que P07 (que hoy solo pide una fecha) quepa en el mismo recurso |
| D-15 | Solo se guardan las ocurrencias que difieren de la regla; "esta y las siguientes" divide el entrenamiento en dos. Cambiar la regla sobre asistencia ya marcada → 409 `TRAINING_HAS_HISTORY` |
| D-16 ✅ | Asistencia = `ATTENDED / (ATTENDED + MISSED)` de los últimos 90 días; las sesiones sin marcar no cuentan |
| D-17 | El resultado es un recurso aparte del evento (`eventResult`), con su propia versión |
| D-18 | Tiempos de natación **y atletismo** en centésimas (`timeCentis`): una carrera de 100 m necesita centésimas. Cambia `RaceTime` (hoy en segundos) |
| D-19 | Un examen `PASSED` actualiza cinta e historial en el servidor; la corrección lo deshace por `eventId` |
| D-20 ✅ | El estado de pago vive en un gasto ligado (fase 4) con el id del evento; quitar el costo o borrar un evento con gasto pagado → 409 `EXPENSE_PAID` |
| D-21 ✅ | Entrenamiento con costo: un cargo por sesión no cancelada al llegar su fecha. La mensualidad va como gasto recurrente |
| D-22 ✅ | `RECORD` exige una marca anterior que mejorar (la primera marca no es récord); en natación la clave incluye la alberca y excluye relevos |
| D-23 | `medal` + `place` opcional en cada resultado; "Finalista" es `PARTICIPATION` |

## 10. Pendiente

- P07 no tiene selector de días ni de vigencia: hoy solo puede crear sesiones únicas (D-14). Falta el diseño de
  "Repetir cada…" y del diálogo "Solo esta / Esta y las siguientes / Todas".
- La Agenda no tiene acción para pasar lista ni para cancelar o mover una sesión.
- Atletismo: formato de tiempos con centésimas por debajo de un minuto ("13.45") en README §7.
- Fotos de carreras y medallas (`MedalPhoto`, `Race.photoRes`): fase 5 (`media-api.md`).
- Peleas ganadas por torneo: hoy `fightsWon`/`fightsTotal` son totales manuales en `AthleteSport` (D-3); decidir
  si cada torneo registra sus combates.
