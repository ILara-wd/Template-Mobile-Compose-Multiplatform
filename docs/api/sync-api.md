# API de sincronización

| Dato | Valor |
|------|-------|
| Para qué | Que la app funcione sin conexión (D-2) y que los cambios de un tutor lleguen al otro |
| Endpoints | `GET /sync` y la regla de escritura de todos los recursos (`PUT` con `baseVersion`, `DELETE`) |
| Pantallas | Todas; el estado se ve en P20 "Nube familiar" y en el `OfflineBanner` (README §5.5) |
| Fecha | 2026-12-02 |

## 1. Modelo

```
 UI ──► base local (fuente de verdad) ──► cola de salida ──► PUT / DELETE ──► servidor
  ▲             ▲                                                              │
  └─────────────┴──────────────────────── GET /sync?since=cursor ◄─────────────┘
```

- La UI **solo lee de la base local**. Guardar escribe en la base local y deja la operación en la cola de salida;
  la pantalla no espera a la red.
- La cola se envía en orden (FIFO). Una operación sale de la cola solo con una respuesta definitiva (§4).
- `GET /sync` trae lo que cambió desde el último cursor, venga de otro tutor, de otro teléfono del mismo
  usuario o del propio servidor (logros y asistencia, D-3 y D-4).

## 2. `GET /sync`

| Parámetro | Regla |
|-----------|-------|
| `since` | Cursor opaco de la respuesta anterior. Sin él: sincronización completa (todo lo que el usuario puede ver) |
| `limit` | 1–1000, default 500 |

```json
{
  "asOf": "2026-12-02T09:30:00-06:00",
  "cursor": "c_000184",
  "hasMore": false,
  "changes": [
    {
      "type": "athlete",
      "id": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
      "version": 4,
      "updatedAt": "2026-12-01T19:02:11-06:00",
      "updatedBy": "b1536619-a5b2-4199-a506-0b72fe2269c4",
      "deletedAt": null,
      "data": { "...": "el recurso completo, igual que su PUT" }
    }
  ]
}
```

- `changes` va en el orden en que el servidor confirmó los cambios. Si un recurso cambió varias veces desde el
  cursor, solo viene su **último** estado.
- Con `hasMore: true`, la app pide de inmediato la siguiente página con el `cursor` nuevo. Guarda el cursor
  **después** de aplicar la página, en la misma transacción local.
- `deletedAt` con valor → `data` es `null` y la app borra el recurso local (y sus hijos).
- Un `type` que la app no conoce se ignora, pero el cursor avanza igual: agregar un tipo no rompe a las versiones
  anteriores.

### Tipos

| `type` | Fase | Hijos que se borran con él |
|--------|------|----------------------------|
| `me` | 1 | — |
| `athlete` | 2 | Todos los demás tipos con su `athleteId` |
| `athleteSport` (id `{athleteId}/{sport}`) | 2 | — |
| `member` (id `{athleteId}/{userId}`) | 2 | — |
| `training` | 3 | Sus ocurrencias y sus gastos ligados pendientes |
| `trainingOccurrence` (id `{trainingId}/{fecha}`) | 3 | — |
| `event` | 3 | Su resultado, sus logros, su gasto ligado pendiente y sus fotos `EVENT_PHOTO` |
| `eventResult` (id = el del evento) | 3 | — |
| `achievement` (id `{eventId}/{kind}/{n}`) | 3 | — (lo genera el servidor, D-4) |
| `expense` (UUID, `{trainingId}:{date}` o `{recurringExpenseId}:{yyyy-MM}`) | 4 | Sus fotos `RECEIPT` |
| `recurringExpense` | 4 | Sus gastos generados **pendientes**; los pagados se conservan |
| `media` | 5 | — (la app borra también su caché de imágenes, [media-api.md](media-api.md) §5) |

### Acceso que se gana o se pierde (D-1)

- `/sync` solo trae lo que el rol permite ver: un `VIEWER` no recibe `expense` ni `recurringExpense`
  ([athletes-api.md](athletes-api.md) §2). Si un `OWNER` cambia su rol, el siguiente `/sync` agrega o quita esos
  tipos como si fueran altas o bajas.

- Al **aceptar una invitación**, el siguiente `/sync` trae el deportista y todo su historial, aunque sea anterior
  al cursor.
- Al **perder el acceso** (te quitan de miembros o borran al deportista), llega `{ type: "athlete", deletedAt,
  "reason": "ACCESS_REVOKED" }` y la app borra al deportista con todo lo suyo, incluidas operaciones pendientes en
  la cola.

### 410 `CURSOR_EXPIRED`

El servidor guarda el historial de cambios 30 días. Con un cursor más viejo, responde 410 y la app hace una
sincronización completa **sin vaciar la cola de salida**: reemplaza los datos sincronizados y vuelve a aplicar
encima las operaciones pendientes.

## 3. Escritura

Todos los recursos de las fases 2–4 siguen esta regla; el contrato de cada uno solo agrega sus campos.

```http
PUT /api/v1/athletes/6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a
Authorization: Bearer <accessToken>
Content-Type: application/json

{ "baseVersion": 3, "...": "el recurso completo" }
```

| Caso | Respuesta |
|------|-----------|
| Crear (`baseVersion: null`) | 201 con el recurso (`version: 1`) |
| Reemplazar con la versión vigente | 200 con el recurso (`version` + 1) |
| Reenviar un crear que ya se aplicó (mismo usuario, mismo cuerpo) | 200 con el recurso vigente: reintentar no duplica |
| `baseVersion` distinta de la vigente, o crear un id que ya existe con otro cuerpo | 409 `VERSION_CONFLICT` con `current` |
| `DELETE /…/{id}?baseVersion=3` | 204. Si ya estaba borrado, también 204 |

Los campos calculados por el servidor (`version`, `updatedAt`, `updatedBy`, `myRole`, conteos) se ignoran si
vienen en el cuerpo.

## 4. Respuestas y la cola de salida

| Respuesta | Qué hace la app | Estado en P20 |
|-----------|-----------------|---------------|
| 2xx | Reemplaza el recurso local con el de la respuesta y saca la operación de la cola | `SYNCED` si la cola queda vacía |
| 409 `VERSION_CONFLICT` | **El servidor gana**: aplica `current`, descarta la operación y avisa "Otro tutor actualizó a Mateo. Revisa los cambios." | `SYNCED` |
| 403 `FORBIDDEN_ROLE`, 404 | Descarta la operación y avisa (el rol cambió o el recurso ya no existe) | `SYNCED` |
| 422 | Deja la operación marcada con error para que el usuario la corrija; la cola sigue con las demás | `ERROR` |
| 401 | Renueva el token una vez y reintenta; si `/auth/refresh` responde 401, cierra sesión **conservando la cola** hasta que vuelva a entrar el mismo usuario | — |
| 426 | Detiene la cola y muestra el aviso de actualización de `/app/settings` | `ERROR` |
| Sin red, 5xx, 429 | Reintenta con espera exponencial (2 s → 5 min, respetando `Retry-After`) | `OFFLINE` / `SYNCING` |

"Sincronizado hace 2 min" es la hora local del último `/sync` sin error con la cola vacía.

## 5. Cuándo sincronizar

- Al abrir la app y al volver a primer plano.
- Al guardar (con unos segundos de espera para juntar cambios seguidos).
- Con "Sincronizar ahora" (P20) y al deslizar para refrescar.
- Al recibir una notificación silenciosa `SYNC_HINT` (fase 5, `push-api.md`).

## 6. Datos que calcula el servidor

Los logros (D-4), el porcentaje de asistencia (D-3) y la cinta tras un examen aprobado los calcula el servidor y
llegan por `/sync`. Sin conexión, la app calcula una versión provisional con las mismas reglas; la del servidor la
reemplaza al sincronizar. Las reglas están en [agenda-api.md](agenda-api.md) §3, §5 y §7 para que ambos lados den
el mismo resultado.

## 7. Pendiente

- Fusión por campo en lugar de "el servidor gana" (§4), si en pruebas los conflictos son frecuentes.
- Límite de tamaño de la sincronización completa para familias con muchos años de historial.
- Decidir la base local en el ADR de `core:data` (D-6).
