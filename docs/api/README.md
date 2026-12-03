# Plan de endpoints de SportKid

Índice de los documentos de API y del orden para quitar los datos de ejemplo (`<Feature>Samples`, TD-SK-002).
El contrato es [`sportkid-api.yaml`](sportkid-api.yaml) (OpenAPI 3.1); cada documento de esta carpeta explica lo
que el contrato no alcanza a decir (reglas, semántica y por qué). El API aún no existe: todo está **📝 Propuesto**.

| Fecha | 2026-12-02 |
|-------|------------|

> `referencia-kensho/` es el plan y el contrato de otra app de la plantilla (Kensho, un dojo con API ya
> publicado). Se usa como referencia de convenciones; no describe a SportKid y no se edita.

---

## 1. Decisiones

Tomadas el 2026-12-02 antes de escribir el contrato. Cambiar una requiere actualizar esta tabla y los documentos
que la usan.

| # | Decisión | Consecuencia en el API |
|---|----------|------------------------|
| D-1 | **Rol por deportista** (`OWNER`, `EDITOR`, `VIEWER`) | Miembros e invitaciones QR cuelgan de `/athletes/{id}`. Cada respuesta trae `myRole`; un `VIEWER` que escribe recibe 403 `FORBIDDEN_ROLE`. Un deportista nunca se queda sin `OWNER` (409 `LAST_OWNER`) |
| D-2 | **Offline-first** | La base local de la app es la fuente de verdad. Recursos con id del cliente (`PUT`), `version` para detectar conflictos, borrado con marca y `GET /sync` para traer cambios del otro tutor ([sync-api.md](sync-api.md)) |
| D-3 | **El tutor captura los datos "de entrenador"** | Peleas, formas, equipo y nota del entrenador son campos del deporte del deportista. Sin rol `COACH`. La asistencia (%) se calcula de los entrenamientos marcados |
| D-4 | **Logros derivados** | El servidor (y la app sin conexión) los genera al guardar un resultado: examen aprobado, medalla, mejor marca. Solo lectura |
| D-5 | **Regla semanal** | Entrenamientos con días + horario + vigencia que se expanden en ocurrencias (`trainingId` + fecha); mensualidad como gasto recurrente con día de cobro |
| D-6 | **Solo contrato por ahora** | No se agregan librerías. Ktor, kotlinx.serialization, SQLDelight y kotlinx-datetime se deciden en un ADR al crear `core:network` / `core:data`, pensando en Compose Multiplatform. **Resuelta** en [ADR-001](../adr/ADR-001-capa-de-red-y-datos.md) (aceptado 2026-12-03) |
| D-7…D-13 | Fase 2: apellidos en P04, rama en natación y atletismo, invitación por texto, un solo `OWNER` con transferencia, sin invitación por correo, límite de miembros del servidor, estilos dentro de `AthleteSport` | [athletes-api.md](athletes-api.md) §7 |
| D-14…D-23 | Fase 3: sesión única como entrenamiento sin días, solo se guardan las sesiones distintas a la regla, asistencia de 90 días con sesiones marcadas, resultado aparte del evento, tiempos en centésimas, examen aprobado sube la cinta, pago en un gasto ligado, cargo por sesión, récord solo al mejorar una marca, medalla + lugar | [agenda-api.md](agenda-api.md) §9 |
| D-24…D-30 | Fase 4: un gasto por hijo unido con `groupId`, resumen calculado en la app, 10 categorías, un solo pago con fecha y método, ids deterministas para gastos generados, gastos generados solo cambian su pago, el recurrente genera el gasto al empezar el mes | [expenses-api.md](expenses-api.md) §8 |
| D-31…D-34 | Fase 5, fotos: subida firmada en tres pasos, URLs firmadas de 5 minutos detrás de una URL estable con token, sin EXIF, permisos del deportista (recibos solo `OWNER`/`EDITOR`) | [media-api.md](media-api.md) §8 |
| D-35…D-38 | Fase 5, notificaciones: recordatorios y QR por vencer locales en la app; push solo `SYNC_HINT`, `ACTIVITY` (agrupado, con `activityAlerts`) y `PAYMENT_DUE`; textos solo con nombres de pila | [push-api.md](push-api.md) §7 |

---

## 2. Reglas comunes

Las mismas de Kensho (`referencia-kensho/README.md` §4) más las que pide D-2:

| Tema | Regla |
|------|-------|
| Autenticación | `Authorization: Bearer <accessToken>` en todo salvo `/app/settings` y `/auth/*`. El usuario sale del token, nunca de la ruta |
| Encabezados de la app | `X-Installation-Id` (UUID v4 por instalación, sobrevive al cierre de sesión), `X-Platform` (`ANDROID`/`IOS`), `X-App-Version` (`versionName`), `Accept-Language: es-MX` |
| Ids | UUID v4. Los **recursos** los genera la app (para crearlos sin conexión y reintentar sin duplicar); los **usuarios** los genera el servidor |
| Escritura | `PUT /{recurso}/{id}` crea o reemplaza. El cuerpo lleva `baseVersion` (`null` al crear); si no coincide con la del servidor → 409 `VERSION_CONFLICT` con el recurso vigente ([sync-api.md](sync-api.md) §4) |
| Metadatos | Cada recurso trae `version` (entero, sube en cada cambio), `updatedAt` y `updatedBy`. `DELETE` deja `deletedAt` para que `/sync` lo propague |
| Idempotencia | `POST` que crea o cambia algo (aceptar invitación, subir media) lleva `Idempotency-Key` (UUID). Los `PUT` ya son idempotentes por el id |
| "Hoy" | Cada respuesta de lectura trae `asOf` (date-time con offset). En línea, la app lo usa como "hoy"; sin conexión, el reloj del teléfono. Nunca `LocalDate.now()` dentro de modelos (TD-SK-010) |
| Fechas | `date` (`2026-11-14`), hora `HH:mm` (`17:30`), `date-time` ISO 8601 con offset. Zona del usuario en `Me.timeZone` (IANA) |
| Dinero | Entero en **centavos** + `currency` ISO 4217 (`65000` + `MXN` = `$650 MXN`). La app formatea (README §7) |
| Catálogos | Códigos en mayúsculas (`TAEKWONDO`, `RED_BLACK`, `GOLD`, `ONE_DAY`). La app los traduce con `strings.xml` y descarta los que no conoce |
| Textos | El API solo manda lo que captura el usuario (nombres, lugares, notas). Etiquetas como "$650 MXN" o "Cinta verde" las arma la app |
| Errores | `{ code, message, fields? }`. `message` en español de México, apto para el usuario. 422 `VALIDATION_FAILED` con `fields[]` (`REQUIRED`, `INVALID_FORMAT`, `OUT_OF_RANGE`, `NOT_AVAILABLE`, `DUPLICATED`) |
| Media | Fotos por URL (`photoUrl`), nunca recursos de la app. Subida firmada en la fase 5 |

### Códigos de error comunes

| HTTP | `code` | Cuándo |
|------|--------|--------|
| 401 | `UNAUTHORIZED` | Token ausente, vencido o revocado. La app renueva una vez con `/auth/refresh` |
| 403 | `FORBIDDEN_ROLE` | El rol del usuario en ese deportista no permite la operación (D-1) |
| 404 | `NOT_FOUND` | No existe o el usuario no tiene acceso (no se distingue, para no filtrar ids) |
| 409 | `VERSION_CONFLICT` | `baseVersion` no coincide; trae `current` |
| 409 | `LAST_OWNER` | El deportista se quedaría sin `OWNER` |
| 410 | `CURSOR_EXPIRED` | El cursor de `/sync` es demasiado viejo; la app hace una sincronización completa |
| 422 | `VALIDATION_FAILED` | Campos inválidos; `fields[]` dice cuáles |
| 426 | `UPGRADE_REQUIRED` | La versión de la app está por debajo de `min_supported` o en `blocked` |

---

## 3. Estado por pantalla

| Pantalla | Datos hoy | Endpoints | Fase | Estado |
|----------|-----------|-----------|------|--------|
| P01 Splash | — | `GET /app/settings` | 1 | 📝 En el contrato |
| P02 Login (Google) | — | `POST /auth/google`, `/auth/refresh`, `/auth/logout`, `/auth/logout-all` | 1 | 📝 En el contrato |
| P03 Bienvenida | — | `Session.isNewUser`; `Me.athleteCount` | 1 | 📝 En el contrato |
| P20 Ajustes (cuenta, notificaciones, nube) | `SettingsSamples` | `GET`/`PATCH`/`DELETE /me`, `GET /sync` | 1 | 📝 En el contrato |
| P04 Alta / edición de deportista | `CreateAthleteState` (guardar es `TODO`) | [athletes-api.md](athletes-api.md): `PUT`/`DELETE /athletes/{id}`, `PUT`/`DELETE /athletes/{id}/sports/{sport}` | 2 | 📝 En el contrato |
| P08 Deportistas y perfil | `AthleteSamples` | `/sync` (tipos `athlete`, `athleteSport`, `member`); medallas y próximo compromiso se calculan con la fase 3 | 2 | 📝 En el contrato |
| P17 Compartir QR | `SharingSamples` | `POST /athletes/{id}/invites`, `DELETE .../invites/{code}` | 2 | 📝 En el contrato |
| P18 Unirse con QR | `SharingSamples` | `GET /invites/{code}`, `POST /invites/{code}/accept` | 2 | 📝 En el contrato |
| P19 Miembros | `MemberSamples` | `/sync` (tipo `member`), `PATCH`/`DELETE /athletes/{id}/members/{userId}` | 2 | 📝 En el contrato |
| P06 Agenda, P07 Entrenamiento | `AgendaSamples`, `NewTrainingState` | [agenda-api.md](agenda-api.md): `PUT`/`DELETE /trainings/{id}`, `PUT`/`DELETE /trainings/{id}/occurrences/{date}`, `PUT`/`DELETE /events/{id}` | 3 | 📝 En el contrato |
| P09–P15 Pestañas y formularios por deporte | `TkdSamples`, `SwimSamples`, `AthleticsSamples` | [agenda-api.md](agenda-api.md): `PUT /events/{id}` y `PUT /events/{id}/result`; cinta, estilos, peleas, equipo y nota del entrenador están en `AthleteSport` (fase 2) | 3 | 📝 En el contrato |
| P05 Inicio | `HomeSamples` | Sin endpoint propio ([agenda-api.md](agenda-api.md) §8, [expenses-api.md](expenses-api.md) §6): `athlete`, `training`, `trainingOccurrence`, `event`, `achievement` y `expense` | 3–4 | 📝 En el contrato |
| P16 Gastos | `ExpensesSamples` | [expenses-api.md](expenses-api.md): `PUT`/`DELETE /expenses/{id}`, `PUT`/`DELETE /expenses/{id}/payment`, `PUT`/`DELETE /recurring-expenses/{id}`; resumen sin endpoint | 4 | 📝 En el contrato |
| Fotos (avatar, medallas, momentos, recibos) | `@DrawableRes` | [media-api.md](media-api.md): `PUT /media/{id}` → subida → `POST /media/{id}/complete`; `GET /media/{id}/content` | 5 | 📝 En el contrato |
| Notificaciones (sin pantalla; preferencias en P20) | — | [push-api.md](push-api.md): `PUT`/`DELETE /me/devices/{installationId}` y `PushData` por FCM; recordatorios locales | 5 | 📝 En el contrato |
| P21 Tema | `ThemePrefs` | Ninguno: el tema es del teléfono, no se sincroniza | — | ✅ Local |

---

## 4. Fases

Cada fase deja pantallas sin datos de ejemplo y desbloquea la siguiente.

| # | Fase | Documento | Por qué en este orden |
|---|------|-----------|------------------------|
| 1 | **Base**: reglas comunes, sesión con Google, `/me` y el sobre de `/sync` | Este README, [sync-api.md](sync-api.md), `sportkid-api.yaml` | Todo lo demás necesita sesión, usuario y el mecanismo de sincronización |
| 2 | **Deportistas y miembros**: deportista, sus deportes, roles e invitaciones QR | [athletes-api.md](athletes-api.md), `sportkid-api.yaml` | Es el recurso del que cuelga todo y el que define los permisos (D-1) |
| 3 | **Agenda y resultados**: entrenamientos recurrentes, pase de lista, eventos y su resultado por deporte, logros | [agenda-api.md](agenda-api.md), `sportkid-api.yaml` | Genera la asistencia, las medallas, las cintas y los costos |
| 4 | **Gastos**: cargos, mensualidad recurrente y pagos | [expenses-api.md](expenses-api.md), `sportkid-api.yaml` | Junta los costos de la fase 3 con los gastos sueltos |
| 5 | **Media y push**: fotos y notificaciones | [media-api.md](media-api.md), [push-api.md](push-api.md), `sportkid-api.yaml` | Mejoran lo anterior pero no lo bloquean |

**Fuera de alcance por ahora:** rol de entrenador, calendarios externos (Google Calendar), exportar gastos,
comparar deportistas entre familias, pagos con pasarela. Cada uno necesita diseño de producto antes que endpoint.

---

## 5. Del modelo de la app al contrato

Lo que hay que ajustar en los modelos cuando llegue la capa de datos (TD-SK-002):

| Hoy en la app | En el contrato | Dónde |
|---------------|----------------|-------|
| `costPesos: Int`, `amountPesos`, `feePesos` | `amountCents` + `currency` | Agenda, Home, Expenses, Tkd, Swim, Athletics |
| `costLabel`, `levelLabel`, `badge`, `highlight` (texto armado) | Se calculan en la app desde datos | Agenda, Home, Athlete |
| `colorIndex: Int` | `color` (`BLUE`, `PINK`… en el orden de `AthleteColors.all`) | Todos los `*Athlete` |
| `AthleteDraft.name` (un campo) | `firstName` + `lastName` | Athlete (P04) |
| `Equipment.icon` (`@DrawableRes`) | `kind` (`UNIFORM`, `CHEST_GUARD`…) y la app elige el icono | Athlete |
| `JoinPreview.tutorRelation` ("Mamá") | `relation` (`MOTHER`…) traducido en la app | Sharing |
| `InviteCode.generate()` en la app | El servidor genera el código; la app solo lo formatea y normaliza | Sharing |
| `MemberSamples.MAX_MEMBERS` | `Athlete.memberLimit` | Athlete (P19) |
| `Expense.athleteIds` (varios hijos) | `athleteId` + `groupId` (un gasto por hijo) | Expenses (P16) |
| `ExpenseCategory` (4 valores) e `icon` por gasto | 10 categorías; el icono sale de la categoría | Expenses |
| `TrainingDraft` (una fecha) | `Training` con `weekdays` vacío = sesión única; `TrainingReminder` → `NONE`, `ONE_HOUR`… | Agenda (P07) |
| `ExamResult.Pending/Passed/Failed`, `TournamentModality.Combat/Forms`, `RaceType.Flat/Hurdles`, `PoolLength.Short25/Long50` | `PENDING`/`PASSED`/`FAILED`, `COMBAT`/`FORMS`, `FLAT`/`HURDLES`, `SHORT_25`/`LONG_50` | Tkd, Athletics, Swimming |
| `RaceOutcome` (natación: `Gold`…`Finalist`) y `RaceResult.place` | `medal` (`MedalResult`, Finalista = `PARTICIPATION`) + `place` opcional | Swimming (P13) |
| `timeDigits` (`SwimTime` en centésimas, `RaceTime` en **segundos**) | `timeCentis` entero en centésimas para los dos deportes (D-18) | Swimming, Athletics |
| `feePesos`, `costPesos` + `paid` en los borradores | `cost` (`Money`) en el evento; el pago va en el gasto ligado (D-20) | Agenda, Tkd, Swimming, Athletics |
| `Race.isRecord`, `BestMark.isRecord` | `personalBest` (solo lectura) y logros `RECORD` | Athletics, Swimming |
| `AgendaEvent.special`, `tip`, `subtitle` | `kind` ≠ `OTHER`, `notes`; el subtítulo lo arma la app | Agenda |
| `HomeAchievement.title/subtitle/footer` | `Achievement` con datos; la app arma el texto | Home |
| `@DrawableRes` en fotos de deportistas, medallas y momentos (`avatarRes`, `photoRes`, `MedalPhoto`, `ExpenseMoment`) | `Athlete.photoMediaId` y recursos `Media` ([media-api.md](media-api.md) §7) | Athlete, Sharing, Expenses, Athletics |
| `@DrawableRes` en fotos de tutores (`FamilyMember.photoRes`, `SettingsAccount.photoRes`) | `photoUrl` de la cuenta de Google | Members, Settings |
| Enums en PascalCase (`RaceType.Flat`, `TournamentModality.Combat`, `ExamResult.Pending`, `AgendaView`) | Códigos en mayúsculas (`FLAT`, `COMBAT`, `PENDING`); se mapean en `core:data` | Tkd, Athletics |
| `birthDateMillis: Long?` (`AthleteDraft`) | `birthDate` (`date`) | Athlete |
| `InviteCode.expiresAtMillis` | `expiresAt` (`date-time`) | Sharing |
| `LocalDate.now()` en `*Samples` y `System.currentTimeMillis()` | `asOf` de la respuesta o "hoy" inyectado | TD-SK-010 |
| `java.time` | Igual en el contrato (ISO 8601); en KMP, `kotlinx-datetime` (D-6) | Todos |

---

## 6. Cambios de UI que pide el contrato

| Pantalla | Cambio | Decisión | Estado |
|----------|--------|----------|--------|
| P04 Alta / edición | Campo "Apellidos" opcional; `AthleteDraft.name` → `firstName` + `lastName` | D-7 | ✅ 2026-12-02 |
| P04 Alta / edición | Rama de competencia (Femenil / Varonil, opcional) si practica natación o atletismo (`CompetitionBranch` en `core:model`) | D-8 | ✅ 2026-12-02 |
| P18 Unirse con QR | Quitar "¿Problemas al escanear? Solicita una invitación por correo" | D-11 | ✅ 2026-12-02 |
| P19 Miembros | "Transferir propiedad" con confirmación (`onTransferOwnership`); sin "Planes familiares"; el "de 5" sale de `maxMembers` (= `memberLimit`) | D-10, D-12 | ✅ 2026-12-02 |
| Pestañas de natación y atletismo | Mostrar la rama junto a la categoría ("Cat. Infantil A · Varonil"); se edita en P04 cuando tenga modo edición | D-8 | ✅ 2026-12-03 |
| P17, P18, P19 | Deshabilitar invitar, unirse y cambiar miembros sin conexión, con su aviso | [athletes-api.md](athletes-api.md) §1 | Pendiente (requiere detectar la conexión) |
| P07 Entrenamiento | Selector de días y vigencia; diálogo "Solo esta / Esta y las siguientes / Todas" al editar | [agenda-api.md](agenda-api.md) §10 | ✅ 2026-12-03 |
| P06 Agenda | Pasar lista (asistió / faltó) y cancelar o mover una sesión | [agenda-api.md](agenda-api.md) §10 | ✅ 2026-12-03 |
| P14, P15 Atletismo | `RaceTime` en centésimas; "13.45 s" por debajo de un minuto (README §7); P15 captura `mm:ss.cc` en pruebas de menos de 1000 m | D-18 | ✅ 2026-12-03 |
| P16 Gastos | Agrupar por `groupId` en una fila; "Registrar gasto" con reparto entre hijos; categorías nuevas; fecha y método al pagar; quitar un mes de una mensualidad | D-24, D-26, D-27, D-29 | ✅ 2026-12-03 |
| P04, P15 (y P11, P13) | Photo Picker y cámara reales: copia local y subida en cola (`PUT /media` → bytes → `complete`) | D-31, D-33 | Pendiente |
| P20 Ajustes | Interruptor "Actividad de los tutores" (`activityAlerts`) en notificaciones | D-37 | ✅ 2026-12-03 |
| App | Notificaciones locales de recordatorios y QR por vencer; canales `reminders`, `activity`, `payments` | D-35, D-36 | Pendiente |
