# API de gastos

| Dato | Valor |
|------|-------|
| Para qué | Llevar lo que cuesta cada deporte de cada hijo: cuotas de eventos, clases, mensualidades y gastos sueltos, con su estado de pago |
| Pantallas | P16 Gastos; "¿Ya está pagado?" de P07, P10, P11, P13 y P15; gasto por hijo en P05 Inicio (O8) |
| Depende de | Reglas de escritura y `/sync` ([sync-api.md](sync-api.md)); costo de eventos y entrenamientos ([agenda-api.md](agenda-api.md) §6) |
| Tipos de `/sync` | `expense`, `recurringExpense`. Un `VIEWER` no recibe ninguno ([athletes-api.md](athletes-api.md) §2) |
| Fecha | 2026-12-02 |

## 1. Endpoints

| Método | Ruta | Rol | Sin conexión | Éxito | Errores |
|--------|------|-----|--------------|-------|---------|
| PUT | `/expenses/{expenseId}` | `OWNER`, `EDITOR` | En cola | 201 / 200 `Expense` | 403, 409 `VERSION_CONFLICT` / `EXPENSE_MANAGED`, 422 |
| DELETE | `/expenses/{expenseId}?baseVersion=` | `OWNER`, `EDITOR` | En cola | 204 | 403, 409 `VERSION_CONFLICT` / `EXPENSE_MANAGED` |
| PUT | `/expenses/{expenseId}/payment` | `OWNER`, `EDITOR` | En cola | 200 `Expense` | 403, 404, 409 `VERSION_CONFLICT`, 422 |
| DELETE | `/expenses/{expenseId}/payment?baseVersion=` | `OWNER`, `EDITOR` | En cola | 200 `Expense` | 403, 409 `VERSION_CONFLICT` |
| PUT | `/recurring-expenses/{recurringExpenseId}` | `OWNER`, `EDITOR` | En cola | 201 / 200 `RecurringExpense` | 403, 409, 422 |
| DELETE | `/recurring-expenses/{recurringExpenseId}?baseVersion=` | `OWNER`, `EDITOR` | En cola | 204 | 403, 409 |

No hay endpoint de resumen: P16 e Inicio suman los gastos sincronizados (§6, D-25).

## 2. Origen de un gasto

Todo gasto es de **un solo deportista** (D-24) y tiene un `source`:

| `source` | Lo crea | Id | Qué se puede cambiar en el gasto |
|----------|---------|----|----------------------------------|
| `MANUAL` | El tutor ("Registrar gasto" en P16) | UUID de la app | Todo |
| `EVENT` | El servidor (y la app sin conexión) al guardar un evento con `cost` | El id del evento | Solo el pago. Monto, fecha y título salen del evento ([agenda-api.md](agenda-api.md) §6) |
| `TRAINING` | Al llegar la fecha de cada sesión no cancelada de un entrenamiento con `cost` (D-21) | `{trainingId}:{date}` | Solo el pago |
| `RECURRING` | Al empezar cada mes de vigencia de un gasto recurrente | `{recurringExpenseId}:{yyyy-MM}` | El pago; se puede quitar ese mes (§5) |

**Ids deterministas (D-28).** La app y el servidor generan los gastos de `EVENT`, `TRAINING` y `RECURRING` con el
mismo id, así que la app los crea sin conexión y al sincronizar no se duplican: el del servidor reemplaza al
provisional. Un `PUT /expenses/{id}/payment` sobre un id generado que el servidor todavía no había creado lo crea
primero y luego aplica el pago.

`PUT` o `DELETE /expenses/{id}` sobre un gasto que no es `MANUAL` → 409 `EXPENSE_MANAGED`, salvo el `DELETE` de
un mes de `RECURRING` (§5).

## 3. `Expense`

`PUT /expenses/{expenseId}` (solo `MANUAL`):

```json
{
  "baseVersion": null,
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "SWIMMING",
  "category": "EQUIPMENT",
  "title": "Goggles y gorra",
  "concept": "Tienda del club",
  "date": "2026-11-18",
  "amount": { "amountCents": 42000, "currency": "MXN" },
  "groupId": null
}
```

Respuesta y `data` de `/sync`:

```json
{
  "id": "4a2b9c7d-1e3f-4a5b-9c8d-7e6f5a4b3c2d:2026-11",
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "SWIMMING",
  "category": "MONTHLY",
  "title": "Abono Club Acuático Olímpico",
  "concept": "Cuota deportiva mensual",
  "date": "2026-11-05",
  "amount": { "amountCents": 90000, "currency": "MXN" },
  "groupId": "b7e0c1d2-3f4a-4b5c-8d9e-0a1b2c3d4e5f",
  "source": "RECURRING",
  "sourceId": "4a2b9c7d-1e3f-4a5b-9c8d-7e6f5a4b3c2d",
  "status": "PAID",
  "payment": { "paidOn": "2026-11-05", "method": "TRANSFER", "paidBy": "b1536619-a5b2-4199-a506-0b72fe2269c4" },
  "createdAt": "2026-11-01T00:00:00-06:00",
  "updatedAt": "2026-11-05T12:10:00-06:00",
  "updatedBy": "b1536619-a5b2-4199-a506-0b72fe2269c4",
  "version": 2
}
```

| Campo | Regla |
|-------|-------|
| `athleteId` | Requerido; no cambia después de crear. El usuario debe ser `OWNER` o `EDITOR` de ese deportista |
| `sport` | Opcional: `null` para gastos que no son de un deporte (transporte compartido). En el desglose de P16 van en "Otros" |
| `category` | Ver §4. En `EVENT`, `TRAINING` y `RECURRING` la pone el servidor |
| `title` | Requerido, 1–120 |
| `concept` | Opcional, hasta 200 ("Cuota federada y cinta") |
| `date` | Requerido. Fecha a la que pertenece el gasto: la del evento, la de la sesión o el día de cobro del mes. Define en qué mes cuenta (§6) |
| `amount` | `amountCents` > 0 y `currency` ISO 4217 (hoy siempre `MXN`) |
| `groupId` | Opcional. Une los gastos de un mismo pago repartido entre hijos (§3.1) |
| `source`, `sourceId` | Solo lectura (§2) |
| `status` | Solo lectura: `PAID` si hay `payment`, si no `PENDING` (`PaymentStatus` de `core:model`). "Vencido" lo deduce la app (`PENDING` con `date` anterior a hoy) |
| `payment` | Solo lectura aquí; se cambia con `/payment` (§3.2) |

### 3.1 Gastos compartidos (D-24)

"Abono Club Acuático · Mateo y Sofía · $1,800" son **dos** gastos de $900 con el mismo `groupId`:

- La app reparte el total en partes iguales; el centavo que sobra va al primer hijo. P16 permite editar cada parte.
- Cada gasto respeta los permisos de su deportista: un tutor que solo es miembro de Mateo ve únicamente el de
  Mateo, sin saber que había otra parte.
- P16 junta los gastos con el mismo `groupId` en una fila con la suma y los nombres de los hijos que el usuario ve.
- "Pagar ahora" en una fila agrupada manda un `/payment` por cada gasto del grupo.
- La app solo ofrece los hijos donde el usuario es `OWNER` o `EDITOR`.

### 3.2 Pago

```http
PUT /api/v1/expenses/9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a/payment
```

```json
{ "baseVersion": 1, "paidOn": "2026-11-14", "method": "CASH" }
```

| Campo | Regla |
|-------|-------|
| `baseVersion` | Versión del gasto; `null` solo para materializar un gasto generado que el servidor aún no tenía (§2) |
| `paidOn` | Requerido; no futura (`OUT_OF_RANGE`) |
| `method` | Opcional: `CASH`, `CARD`, `TRANSFER`, `OTHER` |

- Un solo pago por gasto, sin abonos parciales (D-27). Volver a mandar `/payment` corrige la fecha o el método.
- `paidBy` lo pone el servidor con el usuario del token.
- `DELETE /expenses/{id}/payment?baseVersion=` lo deshace: el gasto vuelve a `PENDING`. Responde 200 con el gasto.
- "¿Ya está pagado?" de los formularios de eventos encola el `/payment` después del `PUT` del evento.

## 4. Categorías (D-26)

| `category` | Se asigna | Etiqueta en P16 |
|------------|-----------|-----------------|
| `MONTHLY` | Gasto recurrente (por defecto) | mensualidad |
| `CLASS` | Sesión de un entrenamiento con costo | clases |
| `EXAM` | Evento `BELT_EXAM` | examen |
| `TOURNAMENT` | Evento `TOURNAMENT` | torneo |
| `COMPETITION` | Evento `SWIM_MEET` | competencia |
| `RACE` | Evento `RACE` | inscripciones |
| `EQUIPMENT` | Manual | equipo |
| `UNIFORM` | Manual | uniforme |
| `TRANSPORT` | Manual | transporte |
| `OTHER` | Manual | otros |

Una categoría que la app no conoce se muestra como `OTHER`. La app elige el icono por categoría (hoy
`ic_expenses_exam`, `ic_expenses_pool`), no por gasto.

## 5. `RecurringExpense`

```json
{
  "baseVersion": null,
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "sport": "TAEKWONDO",
  "category": "MONTHLY",
  "title": "Mensualidad Doyang Central",
  "concept": "Entrenamientos del mes",
  "amount": { "amountCents": 75000, "currency": "MXN" },
  "dayOfMonth": 14,
  "startMonth": "2026-09",
  "endMonth": null,
  "groupId": null
}
```

| Campo | Regla |
|-------|-------|
| `athleteId`, `sport`, `title`, `concept`, `amount`, `groupId` | Como en `Expense` |
| `category` | `MONTHLY` por defecto; cualquiera de §4 que no sea de evento |
| `dayOfMonth` | 1–28: el día de cobro. Es la `date` de cada gasto generado |
| `startMonth` | Requerido, `yyyy-MM` |
| `endMonth` | Opcional, `yyyy-MM`, no anterior a `startMonth`. `null` = sin fin |

- **Generación (D-30).** Al empezar cada mes de vigencia, en la zona del usuario que lo creó (`Me.timeZone`), se
  genera el gasto `{recurringExpenseId}:{yyyy-MM}`. Así P16 muestra la mensualidad pendiente todo el mes. La app
  hace lo mismo sin conexión con el mismo id.
- Crear uno con `startMonth` pasado genera solo el mes en curso, no los anteriores: el historial viejo se captura
  como gastos manuales si se quiere.
- **Cambiar** monto, día, título o categoría afecta a los meses que aún no se generan; los generados se quedan
  como estaban (un pagado no debe cambiar de monto).
- **Quitar un mes** ("este mes no hubo clases"): `DELETE /expenses/{recurringExpenseId}:{yyyy-MM}`. Si está pagado,
  409 `EXPENSE_PAID`. El borrado queda registrado y ese mes no se vuelve a generar.
- **Terminar**: `endMonth`. `DELETE` del recurrente borra la regla y los gastos generados **pendientes**; los
  pagados se quedan (su `sourceId` sigue apuntando al recurrente borrado).
- Una mensualidad compartida (abono familiar) son dos recurrentes con el mismo `groupId`, uno por hijo.

## 6. Resumen del mes (sin endpoint, D-25)

La app calcula P16 y el bloque de Inicio con los gastos sincronizados, con estas reglas:

| Dato | Regla |
|------|-------|
| Mes de un gasto | El de su `date` |
| "Gasto total acumulado" | Suma de `amount` de los gastos del mes con los filtros (hijo, deporte), pagados y pendientes |
| Desglose por deporte | Mismo total agrupado por `sport` (`null` = "Otros"), con las categorías presentes entre paréntesis |
| "Pendiente de pago" | Gastos `PENDING` del mes, el de `date` más cercana primero; un grupo cuenta como uno |
| Gasto por hijo (Inicio, O8) | Suma por `athleteId` y `sport` del mes en curso |
| Moneda | Si llegara a haber más de una, cada total se muestra por moneda; no se convierte |

## 7. Del modelo de la app al contrato

| Hoy (`ExpensesModels.kt`) | En el contrato |
|---------------------------|----------------|
| `Expense.athleteIds: List<String>` | `athleteId` + `groupId` (D-24) |
| `amountPesos: Int` | `amount` (`amountCents` + `currency`) |
| `status: PaymentStatus` | `status` + `payment` |
| `@DrawableRes icon` | Se deduce de `category` |
| `ExpenseCategory` (4 valores) | 10 valores (§4) |
| `ExpenseAthlete.colorIndex` | `Athlete.color` |
| `ExpenseMoment` (`@DrawableRes`) | Fotos de la fase 5 (`media-api.md`), no son gastos |

## 8. Decisiones de esta fase (2026-12-02)

| # | Decisión |
|---|----------|
| D-24 | Un gasto por deportista; los compartidos se unen con `groupId` y la app los agrupa |
| D-25 | Sin endpoint de resumen: la app suma los gastos sincronizados (§6) |
| D-26 ✅ | Catálogo de 10 categorías (§4). Confirmada con el equipo el 2026-12-02 |
| D-27 ✅ | Un solo pago por gasto con `paidOn` y `method` opcional; sin abonos. Confirmada con el equipo el 2026-12-02 |
| D-28 | Ids deterministas para los gastos generados (`eventId`, `{trainingId}:{date}`, `{recurringExpenseId}:{yyyy-MM}`) |
| D-29 | Los gastos generados solo cambian su pago; un mes de un recurrente se puede quitar |
| D-30 | El recurrente genera el gasto del mes al empezar el mes, con `date` = `dayOfMonth` (1–28) |

## 9. Pendiente

- "Galería de recibos" y "Momentos del mes": fotos de la fase 5 (`media-api.md`), con un `expenseId` opcional en
  la foto para ligar un recibo a su gasto.
- "Exportar" el historial y "Comprobantes fiscales" (CFDI): necesitan diseño de producto.
- Cambiar el monto de un solo mes de un recurrente ya generado (hoy: quitar el mes y capturar un gasto manual).
- Recordatorio de pago pendiente por push (`PushType` de la fase 5).
