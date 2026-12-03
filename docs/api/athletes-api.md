# API de deportistas y miembros

| Dato | Valor |
|------|-------|
| Para qué | Crear y editar deportistas y sus deportes, y compartirlos con otros tutores con un rol (D-1) |
| Pantallas | P04 Alta / edición, P08 Deportistas y perfil, P17 Compartir QR, P18 Unirse con QR, P19 Miembros |
| Depende de | Reglas de escritura y `/sync` ([sync-api.md](sync-api.md)) |
| Tipos de `/sync` | `athlete`, `athleteSport`, `member` |
| Fecha | 2026-12-02 |

## 1. Endpoints

| Método | Ruta | Rol | Sin conexión | Éxito | Errores |
|--------|------|-----|--------------|-------|---------|
| PUT | `/athletes/{athleteId}` | Crear: cualquiera · Editar: `OWNER`, `EDITOR` | En cola | 201 / 200 `Athlete` | 403, 409 `VERSION_CONFLICT`, 422 |
| DELETE | `/athletes/{athleteId}?baseVersion=` | `OWNER` | En cola | 204 | 403, 409 |
| PUT | `/athletes/{athleteId}/sports/{sport}` | `OWNER`, `EDITOR` | En cola | 201 / 200 `AthleteSport` | 403, 409, 422 |
| DELETE | `/athletes/{athleteId}/sports/{sport}?baseVersion=` | `OWNER`, `EDITOR` | En cola | 204 | 403, 409 `SPORT_IN_USE` |
| POST | `/athletes/{athleteId}/invites` | `OWNER` | **Requiere red** | 201 `Invite` | 403, 409 `MEMBER_LIMIT_REACHED` |
| DELETE | `/athletes/{athleteId}/invites/{code}` | `OWNER` | Requiere red | 204 | 403 |
| GET | `/invites/{code}` | Cualquier usuario con sesión | Requiere red | 200 `InvitePreview` | 404 `INVITE_INVALID`, 409 `INVITE_USED`, 410 `INVITE_EXPIRED`, 429 |
| POST | `/invites/{code}/accept` | Cualquier usuario con sesión | Requiere red | 200 `InviteAcceptance` | 404, 409 `INVITE_USED` / `ALREADY_MEMBER` / `MEMBER_LIMIT_REACHED`, 410 |
| PATCH | `/athletes/{athleteId}/members/{userId}` | `role` (`EDITOR`/`VIEWER`): `OWNER` · `relation`: el propio miembro u `OWNER` | Requiere red | 200 `Member` | 403, 409 `LAST_OWNER`, 422 |
| DELETE | `/athletes/{athleteId}/members/{userId}` | `OWNER` a otros; `EDITOR` y `VIEWER` a sí mismos (salir) | Requiere red | 204 | 403, 409 `LAST_OWNER` |
| POST | `/athletes/{athleteId}/ownership` | `OWNER` | Requiere red | 200 `Member` (el nuevo `OWNER`) | 403, 404, 422 |

**Por qué invitaciones y miembros requieren red:** cambian quién puede ver los datos de un menor. Si se
encolaran, un `VIEWER` recién degradado podría seguir viendo datos hasta que se aplicara la cola, o un código
podría mostrarse como válido sin existir en el servidor. La app deshabilita esos botones sin conexión y lo dice
("Necesitas conexión para invitar").

## 2. Roles

| Acción | `OWNER` | `EDITOR` | `VIEWER` |
|--------|:-------:|:--------:|:--------:|
| Ver perfil, deportes, agenda, resultados y logros | ✓ | ✓ | ✓ |
| Ver gastos y pagos | ✓ | ✓ | — |
| Editar deportista y deportes; registrar entrenamientos, eventos, resultados y gastos | ✓ | ✓ | — |
| Invitar, regenerar código, cambiar roles y quitar miembros | ✓ | — | — |
| Transferir la propiedad | ✓ | — | — |
| Borrar al deportista | ✓ | — | — |
| Salir del deportista | Primero transfiere | ✓ | ✓ |
| Cambiar su propia `relation` | ✓ | ✓ | ✓ |

- Hay **exactamente un `OWNER`** por deportista: quien lo creó, hasta que transfiere la propiedad (§6). `role`
  nunca acepta `OWNER` en `PATCH`; se cambia solo con `POST /ownership`. Por eso `DELETE /me` responde
  `OWNERSHIP_TRANSFER_REQUIRED` cuando el usuario es `OWNER` de un deportista con otros miembros.
- Un `VIEWER` no recibe por `/sync` los tipos `expense` ni `recurringExpense` ("Acceso a calendario y marcas", P19).
  Los costos de un evento sí los ve como dato del evento, sin el estado de pago.
- Límite de miembros por deportista, contando la invitación activa: lo manda el servidor en `Athlete.memberLimit`
  (hoy **5**), para cambiarlo sin publicar la app. No hay planes de pago: P19 oculta "Planes familiares".

## 3. `Athlete`

```json
{
  "baseVersion": null,
  "firstName": "Mateo",
  "lastName": "Gómez",
  "birthDate": "2017-05-15",
  "color": "BLUE"
}
```

Respuesta y `data` de `/sync` (agrega los campos que calcula el servidor):

```json
{
  "id": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "firstName": "Mateo",
  "lastName": "Gómez",
  "birthDate": "2017-05-15",
  "color": "BLUE",
  "photoMediaId": null,
  "sports": ["TAEKWONDO", "SWIMMING"],
  "myRole": "OWNER",
  "memberCount": 2,
  "memberLimit": 5,
  "createdAt": "2026-11-01T10:00:00-06:00",
  "updatedAt": "2026-12-01T19:02:11-06:00",
  "updatedBy": "b1536619-a5b2-4199-a506-0b72fe2269c4",
  "version": 4
}
```

| Campo | Regla |
|-------|-------|
| `firstName` | Requerido, 1–40 |
| `lastName` | Opcional, hasta 60 (`null` o vacío → sin apellido). P04 agrega el campo "Apellidos" |
| `birthDate` | Opcional; no futura ni anterior a 1990 (`OUT_OF_RANGE`). La edad y las categorías se calculan con ella |
| `color` | `BLUE`, `PINK`, `MINT`, `ORANGE`, `PURPLE`, `YELLOW`, `SKY`, `RED` (orden del selector de P04). Lo eligen los tutores y es el mismo para todos |
| `photoMediaId` | Foto `ATHLETE_AVATAR` del mismo deportista o `null` (iniciales). Reemplaza al `photoUrl` de la primera versión ([media-api.md](media-api.md) §6) |
| `sports` | Solo lectura: los deportes con `AthleteSport`, en el orden de `Sport` |
| `myRole`, `memberCount`, `memberLimit` | Solo lectura. P19 muestra "(2 de 5 tutores)" con `memberCount` de `memberLimit` |

Las medallas, el próximo compromiso y el "logro del mes" del perfil (P08) no son campos: la app los calcula con
los eventos, resultados y logros de la fase 3.

`DELETE` borra al deportista con todo lo suyo para **todos** los miembros: a los demás les llega por `/sync` con
`reason: DELETED`.

## 4. `AthleteSport`

Un recurso por deportista y deporte. El id en `/sync` es `{athleteId}/{sport}`. P04 guarda primero el
`Athlete` y después un `PUT` por cada deporte marcado; ambos van a la cola en ese orden.

```json
{
  "baseVersion": 2,
  "club": "Doyang Central",
  "coachName": "Profesor Min-Soo Kim",
  "category": null,
  "startedOn": "2023-01-12",
  "taekwondo": {
    "belt": "GREEN",
    "federation": "Federación Mexicana de Taekwondo (FMTKD)",
    "clubAddress": "Av. Universidad 1200, CDMX",
    "beltHistory": [
      { "belt": "WHITE", "achievedOn": "2023-01-12" },
      { "belt": "YELLOW", "achievedOn": "2023-07-15" },
      { "belt": "ORANGE", "achievedOn": "2023-12-10" },
      { "belt": "GREEN", "achievedOn": "2024-05-18" }
    ],
    "fightsWon": 14,
    "fightsTotal": 16,
    "forms": "Taegeuk 1-4",
    "equipment": [
      { "id": "dobok", "kind": "UNIFORM", "name": "Uniforme Dobok Oficial", "detail": "Talla 130 cm · Cuello blanco", "approved": true }
    ]
  }
}
```

Natación lleva `swimming` en lugar de `taekwondo`:

```json
{
  "baseVersion": null,
  "club": "Club Acuático Delfines",
  "coachName": "Coach Andrea Ruiz",
  "category": "Infantil B",
  "startedOn": "2022-09-01",
  "swimming": {
    "styles": [
      { "style": "FREESTYLE", "status": "MASTERED", "since": "2023-03-10", "note": null },
      { "style": "BUTTERFLY", "status": "LEARNING", "since": null, "note": "Trabajar la patada" }
    ],
    "coachNote": { "goal": "Bajar de 40 s en 50 m libre", "text": "Muy buena salida; falta la vuelta.", "writtenOn": "2026-11-20" }
  }
}
```

Atletismo solo usa los campos comunes. Natación y atletismo aceptan además `branch` (rama de competencia).

| Campo | Regla |
|-------|-------|
| `{sport}` | `TAEKWONDO`, `SWIMMING`, `ATHLETICS` (mayúsculas o minúsculas) |
| `club` | Opcional, hasta 120. Escuela (TKD) o club |
| `coachName` | Opcional, hasta 120 (D-3: lo captura el tutor) |
| `category` | Opcional, hasta 60 ("Infantil B") |
| `branch` | Solo natación y atletismo (en TKD → 422 `NOT_AVAILABLE`): `FEMALE`, `MALE` o `null`. Rama de competencia para las categorías oficiales; no se pide en el alta general ni es un dato de identidad |
| `startedOn` | Opcional |
| `taekwondo` / `swimming` | Solo en su deporte; en otro → 422 `NOT_AVAILABLE` |
| `taekwondo.belt` | Requerido en TKD. `WHITE` … `BLACK` (`Belt` de `core:model`). Un examen aprobado (fase 3) lo cambia y agrega el paso a `beltHistory` |
| `taekwondo.beltHistory` | Hasta 30, en orden de fecha, sin repetir cinta (`DUPLICATED`). El último paso debe ser `belt` |
| `taekwondo.fightsWon`, `fightsTotal` | Enteros ≥ 0, `fightsWon` ≤ `fightsTotal` (`OUT_OF_RANGE`) |
| `taekwondo.forms` | Opcional, hasta 60 |
| `taekwondo.equipment` | Hasta 20. `id` slug único (`^[a-z0-9][a-z0-9-]{0,39}$`); `kind`: `UNIFORM`, `CHEST_GUARD`, `HEADGEAR`, `GLOVES`, `SHIN_GUARD`, `OTHER` (la app elige el icono); `name` requerido (80); `detail` (120); `approved` booleano |
| `swimming.styles` | Hasta 5, sin repetir `style` (`FREESTYLE`, `BACKSTROKE`, `BREASTSTROKE`, `BUTTERFLY`, `MEDLEY`). Un estilo que no viene vale `PENDING` |
| `swimming.styles[].status` | `MASTERED`, `LEARNING`, `PENDING`; `since` y `note` (200) opcionales |
| `swimming.coachNote` | Opcional; `goal` (120), `text` (500), `writtenOn` |

Solo lectura en la respuesta: `athleteId`, `sport`, `attendancePercent` (`null` hasta la fase 3; se calcula con los
entrenamientos, D-3), `createdAt`, `updatedAt`, `updatedBy`, `version`.

`DELETE` quita el deporte. Si tiene entrenamientos, eventos o gastos, responde **409 `SPORT_IN_USE`** con
conteos: el historial no se borra por accidente al desmarcar un chip en P04.

## 5. Invitaciones (P17, P18)

### `POST /athletes/{athleteId}/invites`

```json
{ "role": "EDITOR" }
```

Headers: `Idempotency-Key`. Respuesta 201:

```json
{
  "code": "K7QM4PZX",
  "qrPayload": "SPORTKID:K7QM4PZX",
  "shareUrl": null,
  "role": "EDITOR",
  "expiresAt": "2026-12-03T09:30:00-06:00",
  "createdBy": "b1536619-a5b2-4199-a506-0b72fe2269c4"
}
```

- `role`: `EDITOR` (default, "Lectura y edición" en P17) o `VIEWER`. Nunca `OWNER`.
- El servidor genera el código: 8 caracteres de `ABCDEFGHJKMNPQRSTUVWXYZ23456789` (sin 0/O ni 1/I/L), de un solo
  uso, válido **24 horas**. La app lo muestra como `K7QM-4PZX` (`InviteCode.format`).
- Hay **una invitación activa por deportista**: crear una nueva ("Generar nuevo código") revoca la anterior.
- Cuenta para `memberLimit`; si ya está lleno, 409 `MEMBER_LIMIT_REACHED`.
- `shareUrl` es `null` en el MVP: "Compartir enlace de invitación" (P17) manda el texto con el código
  (`share_link_message`). Queda reservado para un deep link cuando haya dominio y App Links.
- `DELETE /athletes/{athleteId}/invites/{code}` la revoca sin crear otra. Si ya no existe, también 204.

### `GET /invites/{code}`

El código se normaliza como en la app (`InviteCode.normalize`: mayúsculas, sin guion). Respuesta 200, la vista
previa de P18:

```json
{
  "asOf": "2026-12-02T09:31:00-06:00",
  "code": "K7QM4PZX",
  "role": "EDITOR",
  "expiresAt": "2026-12-03T09:30:00-06:00",
  "invitedBy": { "displayName": "Mariana Gómez", "relation": "MOTHER", "photoUrl": null },
  "athlete": {
    "firstName": "Mateo",
    "lastName": "Gómez",
    "birthDate": "2017-05-15",
    "color": "BLUE",
    "photoUrl": null,
    "sports": [
      { "sport": "TAEKWONDO", "belt": "GREEN" },
      { "sport": "SWIMMING", "stylesMastered": 3, "stylesTotal": 5 },
      { "sport": "ATHLETICS" }
    ]
  },
  "medals": 4,
  "events": 12
}
```

| Respuesta | Mensaje de P18 (README §5.6) |
|-----------|------------------------------|
| 200 | Vista previa y "Unirme" |
| 404 `INVITE_INVALID` | "Código no válido. Revisa e intenta de nuevo." (también si fue revocado) |
| 409 `INVITE_USED` | "Este código ya fue usado." |
| 410 `INVITE_EXPIRED` | "Este código expiró. Pide uno nuevo." |
| 429 `TOO_MANY_ATTEMPTS` | Más de 10 códigos inválidos en una hora por usuario; `Retry-After` en segundos |

La vista previa no trae el id del deportista: solo se obtiene al aceptar.

### `POST /invites/{code}/accept`

Headers: `Idempotency-Key`. Cuerpo opcional: `{ "relation": "FATHER" }`. Respuesta 200:

```json
{
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "role": "EDITOR",
  "totals": { "profile": 1, "events": 12, "media": 12, "reminders": 3 }
}
```

- Marca la invitación como usada y agrega al usuario como miembro.
- El siguiente `/sync` trae al deportista con todo su historial ([sync-api.md](sync-api.md) §2). `totals` permite
  a P18 mostrar el avance de la descarga por bloque (`SyncSection`: `PROFILE`, `EVENTS`, `MEDIA`, `REMINDERS`).
- Si el usuario ya es miembro: 409 `ALREADY_MEMBER` con `athleteId`, y la invitación sigue activa.
- Repetir con la misma `Idempotency-Key` responde lo mismo sin marcar error de "usado".

## 6. Miembros (P19)

`data` de `/sync` con `type: member` e id `{athleteId}/{userId}`:

```json
{
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "userId": "0d6c5f1e-3b2a-4c9d-8e7f-6a5b4c3d2e1f",
  "displayName": "Carlos Mendoza",
  "email": "carlos.mendoza@example.com",
  "photoUrl": null,
  "role": "EDITOR",
  "relation": "FATHER",
  "joinedAt": "2024-10-12T18:20:00-06:00",
  "updatedAt": "2024-10-12T18:20:00-06:00",
  "version": 1
}
```

| Campo | Regla |
|-------|-------|
| `role` | `OWNER`, `EDITOR`, `VIEWER` (`FamilyRole`). Solo el `OWNER` cambia el de otros, y solo entre `EDITOR` y `VIEWER`. Cambiar el suyo o quitarse a sí mismo → 409 `LAST_OWNER` |
| `relation` | `MOTHER`, `FATHER`, `GRANDPARENT`, `RELATIVE`, `TUTOR`, `COACH`, `OTHER` o `null`. La app lo traduce ("Mamá", "Abuelo/a"…) |
| `joinedAt` | "Vinculado el 12 oct 2024" en P19; para quien creó al deportista, su fecha de creación ("Tú · Creadora del perfil") |
| `email` | Lo ven todos los miembros del deportista |

`PATCH` acepta `{ "role": "VIEWER" }` y/o `{ "relation": "GRANDPARENT" }` con fusión (como `PATCH /me`).

### `POST /athletes/{athleteId}/ownership`

```json
{ "userId": "0d6c5f1e-3b2a-4c9d-8e7f-6a5b4c3d2e1f" }
```

Headers: `Idempotency-Key`. El miembro indicado pasa a `OWNER` y el anterior queda como `EDITOR`, en una sola
transacción. Responde 200 con el `Member` del nuevo `OWNER`; ambos cambios llegan por `/sync`. Un `userId` que no
es miembro → 422 `NOT_AVAILABLE` en `userId`. P19 agrega la acción "Transferir propiedad" con confirmación.

### Quitar y salir

`DELETE` quita al miembro. Al quitado le llega `{ type: athlete, deletedAt, reason: ACCESS_REVOKED }` y su app
borra al deportista con todo lo suyo, incluida su cola de salida.

## 7. Decisiones de esta fase (2026-12-02)

| # | Decisión |
|---|----------|
| D-7 | P04 agrega el campo "Apellidos" (opcional); el contrato separa `firstName` y `lastName` |
| D-8 | Rama de competencia (`branch`) solo en `AthleteSport` de natación y atletismo |
| D-9 | Invitación por texto con el código en el MVP; `shareUrl` reservado para un deep link futuro |
| D-10 | Un solo `OWNER` por deportista, con transferencia explícita (`POST /ownership`) |
| D-11 | Sin "Solicita una invitación por correo" en el MVP: P18 oculta el enlace |
| D-12 | Límite de miembros fijo enviado por el servidor (`memberLimit`, hoy 5); sin planes: P19 oculta "Planes familiares" |
| D-13 | Los estilos de natación se quedan dentro de `AthleteSport`; si los conflictos son frecuentes en pruebas, se separan |
