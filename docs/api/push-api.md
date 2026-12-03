# API de notificaciones

| Dato | Valor |
|------|-------|
| Para qué | Avisar a tiempo de entrenamientos, eventos y pagos, y de lo que registra el otro tutor |
| Pantallas | P20 Ajustes ("Notificaciones y alertas"); sin pantalla propia |
| Depende de | `Me.preferences` (fase 1), `/sync` ([sync-api.md](sync-api.md)), roles ([athletes-api.md](athletes-api.md) §2) |
| Referencia | Registro del dispositivo igual al de Kensho (`referencia-kensho/kensho-api.yaml`, `DeviceRegistration`) |
| Fecha | 2026-12-02 |

## 1. Quién avisa qué (D-35, D-36)

| Aviso | Lo genera | Cuándo | Preferencia en P20 |
|-------|-----------|--------|--------------------|
| Recordatorio de entrenamiento o evento | **La app** (notificación local) | `reminderLead` antes, o el `reminder` propio del entrenamiento o evento | "Eventos y pagos pendientes" (`remindersEnabled`) y "Anticipación de aviso" (`reminderLead`) |
| Código QR por vencer | **La app** (local), solo en el teléfono que lo generó | 1 hora antes de `Invite.expiresAt`, si no se usó | "Vencimiento de pases QR" (`qrExpiryAlerts`) |
| `SYNC_HINT` | **El servidor** (push silencioso) | Al confirmar un cambio que otro usuario puede ver | Ninguna: no se muestra |
| `ACTIVITY` | **El servidor** (push visible) | Cuando otro miembro registra algo relevante (§4) | "Actividad de los tutores" (`activityAlerts`, nueva) |
| `PAYMENT_DUE` | **El servidor** (push visible) | 09:00 del día del gasto pendiente, en la zona del usuario | "Eventos y pagos pendientes" (`remindersEnabled`) |

**Por qué los recordatorios son locales:** funcionan sin conexión, salen aunque el servidor o FCM fallen, y la app
ya tiene todos los datos sincronizados. La app reprograma sus notificaciones locales después de cada `/sync` que
cambia entrenamientos, ocurrencias o eventos, y al cambiar las preferencias.

## 2. Endpoints

| Método | Ruta | Éxito | Errores |
|--------|------|-------|---------|
| PUT | `/me/devices/{installationId}` | 200 `Device` | 401, 422 |
| DELETE | `/me/devices/{installationId}` | 204 | 401 |

`installationId` es el mismo UUID de `X-Installation-Id`.

```json
{
  "fcmToken": "eXaMpLe:APA91bHkL0",
  "platform": "ANDROID",
  "appVersion": "0.3.0",
  "locale": "es-MX",
  "notificationsEnabled": true
}
```

| Campo | Regla |
|-------|-------|
| `fcmToken` | Requerido. Nunca se escribe en logs. Un token que ya tenía otra instalación se mueve a esta |
| `platform` | `ANDROID` o `IOS` |
| `appVersion` | `versionName` |
| `locale` | BCP 47; default `es-MX` |
| `notificationsEnabled` | `false` si el sistema no da permiso de notificaciones; el servidor deja de mandar pushes visibles a este dispositivo, pero sí `SYNC_HINT` |

- La app lo llama después del login, cuando FCM entrega un token nuevo, al cambiar el permiso del sistema y al
  actualizar la app. Requiere red, pero no va en la cola de salida: se repite en el siguiente arranque si falla.
- `DELETE` al cerrar sesión, **antes** de `/auth/logout`. `logout-all` y `DELETE /me` borran todos los dispositivos
  del usuario.
- FCM responde que un token ya no es válido → el servidor borra el dispositivo.

## 3. Contenido de un push

Bloque `data` del mensaje de FCM (todos los valores son string, como pide FCM):

```json
{
  "v": "1",
  "id": "ntf_01JD8X2Q9M",
  "type": "ACTIVITY",
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "screen": "ATHLETE",
  "targetId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a"
}
```

| Campo | Regla |
|-------|-------|
| `v` | Versión de este esquema (`"1"`) |
| `id` | Id del envío; no se muestra |
| `type` | `SYNC_HINT`, `ACTIVITY`, `PAYMENT_DUE`. Abierto: un tipo desconocido abre Inicio |
| `athleteId` | Deportista del aviso; si el usuario ya no tiene acceso, la app ignora el push |
| `screen` | `HOME`, `AGENDA`, `ATHLETE`, `EXPENSES`. A dónde lleva el toque; desconocido → `HOME` |
| `targetId` | Opcional: id del evento, entrenamiento o gasto para enfocar dentro de la pantalla |

- `SYNC_HINT` va **sin** bloque `notification` y con prioridad normal y `collapse_key: sync`: varios cambios
  seguidos llegan como un solo aviso. La app responde con un `/sync`.
- `ACTIVITY` y `PAYMENT_DUE` llevan `notification` con título y cuerpo en español escritos por el servidor, y el
  canal de Android: `activity` o `payments`. Al tocarla, la app sincroniza antes de abrir `screen`.
- **Privacidad:** el texto lleva solo el **nombre de pila** del deportista y del tutor; nunca apellidos, montos,
  lugares ni fotos, porque se ve en la pantalla bloqueada.

## 4. Reglas por tipo

### `ACTIVITY` (D-37)

Se avisa a los **demás** miembros del deportista (nunca a quien hizo el cambio) cuando:

| Cambio | Ejemplo de texto | Quién lo recibe |
|--------|------------------|-----------------|
| Evento nuevo | "Carlos agregó un torneo de Mateo" | Todos los miembros |
| Resultado con medalla, cinta o récord (logro D-4) | "¡Nueva medalla de Sofía!" | Todos los miembros |
| Gasto nuevo o pagado | "Carlos registró un pago de Mateo" | `OWNER` y `EDITOR` |
| Un miembro se unió o salió | "Carlos se unió a Mateo" | `OWNER` |

- Los cambios de un mismo autor sobre un mismo deportista se juntan durante **10 minutos** en un solo aviso
  ("Carlos registró 3 cambios de Mateo").
- Máximo un aviso `ACTIVITY` por deportista cada hora por destinatario; los demás quedan solo como `SYNC_HINT`.
- No se avisan ediciones menores (cambiar notas, corregir una hora) ni pases de lista.

### `PAYMENT_DUE`

- A las 09:00 (zona de `Me.timeZone`) del día de `date` de cada gasto `PENDING`, a sus `OWNER` y `EDITOR` con
  `remindersEnabled`.
- Varios gastos el mismo día → un aviso ("2 pagos pendientes hoy"). Lleva a `EXPENSES`.
- Si alguien lo marca pagado antes de las 09:00, no se manda.

## 5. Notificaciones locales de la app

| Aviso | Regla |
|-------|-------|
| Entrenamiento | Por cada ocurrencia no cancelada de los próximos 14 días: `ONE_HOUR` = 1 h antes de `startsAt`; `ONE_DAY` y `TWO_DAYS` = 09:00 del día anterior o dos días antes; `NONE` no avisa |
| Evento | Igual, con la hora del evento |
| Anticipación | La del entrenamiento o evento (`reminder`); si es `null`, `Me.preferences.reminderLead` |
| QR | 1 hora antes de `expiresAt` de la invitación que creó este teléfono, si `qrExpiryAlerts` y no se ha usado |
| Canal de Android | `reminders` |

Al cerrar sesión la app cancela todas sus notificaciones locales.

## 6. Cambio en `Me.preferences`

Se agrega `activityAlerts` (booleano, default `true`): "Actividad de los tutores" en la sección de notificaciones
de P20. `PATCH /me` lo acepta como las demás preferencias.

## 7. Decisiones de esta fase (2026-12-02)

| # | Decisión |
|---|----------|
| D-35 | Recordatorios de entrenamientos y eventos, y aviso de QR por vencer: notificaciones locales de la app |
| D-36 | El servidor manda tres tipos de push: `SYNC_HINT` (silencioso), `ACTIVITY` y `PAYMENT_DUE` |
| D-37 | `ACTIVITY` agrupado (10 minutos por autor y deportista, máximo uno por hora) y con su propia preferencia `activityAlerts` |
| D-38 | Los textos de push solo llevan nombres de pila: nada de apellidos, montos, lugares ni fotos |

## 8. Pendiente

- Notificaciones en iOS (APNs vía FCM): mismo `data`; falta el equivalente de canales.
- Horario silencioso (no avisar de noche) por usuario.
- Resumen semanal ("Esta semana: 4 entrenamientos, 1 torneo").
