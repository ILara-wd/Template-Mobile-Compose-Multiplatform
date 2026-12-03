# API de fotos (media)

| Dato | Valor |
|------|-------|
| Para qué | Subir y mostrar fotos de los deportistas (menores de edad) sin exponerlas fuera de su círculo familiar |
| Pantallas | P04 (foto del deportista), P15 / P11 / P13 (foto del evento), P14 (medallas), P16 ("Momentos del mes", "Galería de recibos") y todo avatar de deportista |
| Depende de | Reglas de escritura y `/sync` ([sync-api.md](sync-api.md)); roles ([athletes-api.md](athletes-api.md) §2) |
| Tipo de `/sync` | `media` |
| Fecha | 2026-12-02 |

## 1. Endpoints

| Método | Ruta | Rol | Sin conexión | Éxito | Errores |
|--------|------|-----|--------------|-------|---------|
| PUT | `/media/{mediaId}` | `OWNER`, `EDITOR` | En cola | 201 / 200 `MediaUpload` | 403, 409 `VERSION_CONFLICT`, 413 `MEDIA_TOO_LARGE`, 415 `UNSUPPORTED_MEDIA_TYPE`, 422 |
| *(PUT)* | `upload.url` (almacenamiento, no el API) | — | En cola | 200 | 403 si la URL venció → repetir el `PUT /media` |
| POST | `/media/{mediaId}/complete` | `OWNER`, `EDITOR` | En cola | 200 `Media` | 404, 409 `UPLOAD_MISSING`, 422 `UPLOAD_MISMATCH` |
| GET | `/media/{mediaId}/content?variant=` | Miembro del deportista | Caché de la app | 302 a una URL firmada | 403, 404, 409 `MEDIA_NOT_READY` |
| DELETE | `/media/{mediaId}?baseVersion=` | `OWNER`, `EDITOR` | En cola | 204 | 403, 409 |

## 2. Subida en tres pasos (D-31)

```
app                                API                         almacenamiento
 │ 1. PUT /media/{id} (metadatos) ──►│                                │
 │ ◄── 201 { media, upload.url } ────│                                │
 │ 2. PUT upload.url (bytes) ───────────────────────────────────────►│
 │ 3. POST /media/{id}/complete ────►│── verifica, quita EXIF, ──────►│
 │ ◄── 200 Media (READY) ────────────│   genera variantes             │
```

1. **Registrar.** La app genera el id (UUID), copia la foto a su almacenamiento interno y encola el `PUT`. Antes de
   subirla la reduce a 2560 px por el lado mayor y la guarda como JPEG (calidad 85): así casi nunca llega al límite.

   ```json
   {
     "baseVersion": null,
     "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
     "purpose": "EVENT_PHOTO",
     "eventId": "9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a",
     "expenseId": null,
     "caption": "Meta de la 3K",
     "takenOn": "2026-11-22",
     "contentType": "image/jpeg",
     "sizeBytes": 845123,
     "sha256": "9f2c…e1a0"
   }
   ```

   Respuesta 201 (o 200 si ya existía y sigue `PENDING_UPLOAD`: entrega una URL nueva, así que repetir el paso 1
   también sirve para renovar una URL vencida):

   ```json
   {
     "media": { "id": "…", "status": "PENDING_UPLOAD", "...": "…" },
     "upload": {
       "url": "https://storage.example.com/…?X-Signature=…",
       "method": "PUT",
       "headers": { "Content-Type": "image/jpeg", "x-content-sha256": "9f2c…e1a0" },
       "expiresAt": "2026-12-02T10:15:00-06:00"
     }
   }
   ```

2. **Subir los bytes** a `upload.url` con `method` y **exactamente** los `headers` indicados. La URL dura 15
   minutos y solo acepta ese archivo (tamaño y hash).
3. **Confirmar** con `POST /media/{id}/complete` (sin cuerpo). El servidor verifica tamaño, hash y que el contenido
   sea realmente una imagen del tipo declarado, **quita los metadatos EXIF (incluida la ubicación GPS)**, genera las
   variantes y deja la foto en `READY`. Repetirlo con una foto ya lista responde 200 igual.

| Respuesta de `complete` | Qué hace la app |
|-------------------------|-----------------|
| 200 | Reemplaza la foto local por la del servidor y saca la operación de la cola |
| 409 `UPLOAD_MISSING` | Los bytes no llegaron: repite desde el paso 1 |
| 422 `UPLOAD_MISMATCH` | El archivo no coincide o no es imagen: marca la foto con error (`ERROR` en P20) |

Una foto que se queda en `PENDING_UPLOAD` más de 7 días se borra sola y llega por `/sync` como borrada.

## 3. `Media`

```json
{
  "id": "1c9e5b2a-7d4f-4e8a-b6c3-2f1a0e9d8c7b",
  "athleteId": "6f1c2a4e-8d0b-4a57-9a43-1f2e3d4c5b6a",
  "purpose": "EVENT_PHOTO",
  "eventId": "9d8c7b6a-5f4e-4d3c-8b2a-1f0e9d8c7b6a",
  "expenseId": null,
  "caption": "Meta de la 3K",
  "takenOn": "2026-11-22",
  "status": "READY",
  "contentType": "image/jpeg",
  "width": 1920,
  "height": 2560,
  "sizeBytes": 845123,
  "contentUrl": "https://api.example.com/api/v1/media/1c9e5b2a-7d4f-4e8a-b6c3-2f1a0e9d8c7b/content",
  "createdAt": "2026-11-22T18:40:00-06:00",
  "updatedAt": "2026-11-22T18:40:09-06:00",
  "updatedBy": "b1536619-a5b2-4199-a506-0b72fe2269c4",
  "version": 2
}
```

| Campo | Regla |
|-------|-------|
| `athleteId` | Requerido; no cambia. Toda foto es de un deportista y hereda sus permisos |
| `purpose` | `ATHLETE_AVATAR`, `EVENT_PHOTO`, `MOMENT`, `RECEIPT` (§4); no cambia |
| `eventId` | Solo en `EVENT_PHOTO` (requerido) y opcional en `MOMENT`; el evento debe ser del mismo deportista (`NOT_AVAILABLE`) |
| `expenseId` | Solo en `RECEIPT` (requerido); el gasto debe ser del mismo deportista |
| `caption` | Opcional, hasta 120 ("Doyang", "Carrera 3K") |
| `takenOn` | Opcional; no futura |
| `contentType` | `image/jpeg`, `image/png`, `image/webp` o `image/heic`; otro → 415 |
| `sizeBytes` | Hasta 10 MB; más → 413 |
| `sha256` | Hex del archivo que se va a subir; solo en el `PUT` |
| `status` | Solo lectura: `PENDING_UPLOAD` o `READY` |
| `contentUrl` | Solo lectura: URL **estable** del API para mostrarla (§5) |

Después de `READY`, un `PUT` con `baseVersion` solo cambia `caption`, `takenOn` y `eventId`; los demás campos se
ignoran.

## 4. Para qué se usa cada foto

| `purpose` | Dónde se ve | Quién la ve |
|-----------|-------------|-------------|
| `ATHLETE_AVATAR` | Avatar del deportista en toda la app. Se asigna con `photoMediaId` en `PUT /athletes/{id}` | Todos los miembros |
| `EVENT_PHOTO` | Foto del evento (P11, P13, P15) y galería de medallas (P14: título, año y medalla salen del evento y su resultado) | Todos los miembros |
| `MOMENT` | "Momentos del mes" de P16 (`caption` = lugar) | Todos los miembros |
| `RECEIPT` | "Galería de recibos" de P16, ligada a su gasto | `OWNER` y `EDITOR` (como los gastos) |

- Borrar un deportista borra sus fotos. Borrar un evento o un gasto borra sus `EVENT_PHOTO` y `RECEIPT`.
- Cambiar el avatar no borra el anterior; la app lo borra después de asignar el nuevo.
- La foto del usuario y de los miembros (`Me.photoUrl`, `Member.photoUrl`) es la de su cuenta de Google y no pasa
  por aquí.

## 5. Mostrar una foto: URLs firmadas que caducan (D-32)

`contentUrl` es estable y **requiere el token**:

```http
GET /api/v1/media/{mediaId}/content?variant=THUMB
Authorization: Bearer <accessToken>

302 Found
Location: https://storage.example.com/…?X-Expires=300&X-Signature=…
Cache-Control: private, no-store
```

| `variant` | Tamaño | Uso |
|-----------|--------|-----|
| `THUMB` | 256 px | Avatares, listas, chips |
| `DISPLAY` (default) | 1280 px | Galerías, detalle |
| `ORIGINAL` | El subido (sin EXIF) | Ver en grande, compartir |

- El servidor revisa el acceso **en cada petición**; la URL firmada dura **5 minutos**. Una URL copiada fuera de la
  app deja de servir enseguida, y quien pierde el acceso deja de poder ver las fotos aunque las tuviera en caché del
  servidor.
- La app carga las imágenes con su cliente HTTP autenticado y las guarda en **su caché de disco con la llave
  `{mediaId}/{variant}`** (no la URL firmada, que cambia): así se ven sin conexión. Al recibir `ACCESS_REVOKED` o un
  borrado por `/sync`, borra esas entradas.
- Mientras la foto está en `PENDING_UPLOAD`, la app muestra su copia local; el servidor responde 409
  `MEDIA_NOT_READY`.
- La vista previa de una invitación (`GET /invites/{code}`, P18) trae `athlete.photoUrl` como URL firmada directa de
  `THUMB` con la misma vigencia que la vista previa: quien se va a unir aún no es miembro.

## 6. Cambios en recursos de fases anteriores

| Recurso | Cambio |
|---------|--------|
| `Athlete` | `photoUrl` (solo lectura) se reemplaza por `photoMediaId` (escribible, `ATHLETE_AVATAR` del mismo deportista, o `null`). La app arma la URL con `contentUrl` de esa foto |
| `InviteAcceptance.totals.media` | Número de fotos `READY` del deportista que el nuevo miembro puede ver |
| `/sync` | Nuevo tipo `media` (id UUID); hijo de `athlete` |

## 7. Del modelo de la app al contrato

| Hoy | En el contrato |
|-----|----------------|
| `AthleteProfile.avatarRes`, `photoRes`, `ShareAthlete.photoRes`, `AthleticsAthlete.photoRes` (`@DrawableRes`) | `Athlete.photoMediaId` → `contentUrl` |
| `MedalPhoto(title, year, medal, photoRes)` | `Media` `EVENT_PHOTO` + su `Event` (título, fecha) y `EventResult` (medalla) |
| `Race.photoRes` | `Media` `EVENT_PHOTO` del evento |
| `ExpenseMoment(athleteId, place, photoRes)` | `Media` `MOMENT` (`caption` = lugar) |
| `onPickPhoto` / `onCamera` de P04 y P15 | Photo Picker y cámara → copia local → `PUT /media` |

## 8. Decisiones de esta fase (2026-12-02)

| # | Decisión |
|---|----------|
| D-31 | Subida firmada en tres pasos (registrar, subir directo al almacenamiento, confirmar); en cola sin conexión |
| D-32 | Fotos servidas con URL firmada de 5 minutos detrás de una URL estable con token; la app cachea por `mediaId` |
| D-33 | El servidor quita EXIF (incluida la ubicación) al confirmar; la app reduce a 2560 px JPEG antes de subir |
| D-34 | Toda foto es de un deportista y hereda sus permisos; los recibos solo los ven `OWNER` y `EDITOR` |

## 9. Pendiente

- Cuota de almacenamiento por deportista o por cuenta.
- Video (P15 solo pide foto).
- Compartir una foto fuera de la app (hoy: `ORIGINAL` y la hoja de compartir del sistema, que manda el archivo,
  no la URL).
