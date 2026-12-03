# ADR-001: Capa de red y datos (`core:network`, `core:database`, `core:data`)

| Dato | Valor |
|------|-------|
| Estado | **Aceptado** (2026-12-03) |
| Decide | Equipo de SportKid |
| Resuelve | D-6 de [`docs/api/README.md`](../api/README.md): "las librerías se deciden en un ADR al crear `core:network` / `core:data`" |
| Deuda que ataca | TD-SK-002 (sin capa de datos), TD-SK-010 (lecturas del reloj) |
| Contrato | [`docs/api/sportkid-api.yaml`](../api/sportkid-api.yaml) y sus documentos (fases 1–5) |

## 1. Contexto

SportKid es hoy un UI Kit: todas las pantallas leen `*Samples` y guardar es `TODO`. El contrato del API ya está
escrito y fija restricciones que la capa de datos debe cumplir:

| Restricción | De dónde sale |
|-------------|---------------|
| **Offline-first**: la base local es la fuente de verdad; las escrituras van a una cola de salida; `GET /sync` trae cambios con cursor | D-2, [`sync-api.md`](../api/sync-api.md) |
| Ids generados por la app y `PUT` con `baseVersion`; 409 `VERSION_CONFLICT` → el servidor gana | `sync-api.md` §3–§4 |
| Ids deterministas para gastos generados y reglas que la app replica (asistencia, logros, ocurrencias, resumen de gastos) | D-15, D-16, D-22, D-25, D-28 |
| Fotos con subida firmada en tres pasos y caché por `mediaId` | D-31, D-32 |
| Token Bearer con renovación única ante 401, encabezados `X-Installation-Id`, `X-Platform`, `X-App-Version` | `docs/api/README.md` §2 |
| La app **se migrará a Compose Multiplatform** (Android + iOS) | Decisión de producto |

La última restricción pesa más que las demás: cada librería que solo funcione en Android (Retrofit, Room clásico,
Hilt, `java.time` en modelos) es código que habrá que reescribir al migrar.

## 2. Decisión

### 2.1 Librerías

| Necesidad | Elegida | Alternativas descartadas |
|-----------|---------|--------------------------|
| Cliente HTTP | **Ktor Client** (motor OkHttp en Android, Darwin en iOS) con los plugins `ContentNegotiation`, `Auth` (Bearer con renovación), `HttpTimeout`, `HttpRequestRetry` y `DefaultRequest` | Retrofit + OkHttp: solo Android. Ktorfit: agrega KSP y una capa más sobre Ktor sin una ganancia clara para ~40 operaciones |
| JSON | **kotlinx.serialization** | Moshi y Gson: solo JVM |
| Base local | **SQLDelight** (driver Android ahora, nativo en iOS después) con `coroutines-extensions` para `Flow` | Room KMP: viable y con API conocida, pero el modelo offline-first es muy de SQL (upserts por versión, cola de salida, expansión de ocurrencias, sumas por mes). En SQLDelight las consultas se escriben y revisan como SQL, y las migraciones se verifican contra el esquema en el build |
| Fechas y horas | **kotlinx-datetime** en `core:network`, `core:database`, `core:data` y, al migrarlo, `core:model` | `java.time` + desugaring: solo JVM; se queda **únicamente** en `core:ui` y los features hasta la migración de la UI |
| Imágenes | **Coil 3** con su fetcher de Ktor, un interceptor que agrega el token y la llave de caché `{mediaId}/{variant}` (D-32) | Glide: solo Android |
| Trabajo en segundo plano | **WorkManager** en Android detrás de la interfaz `SyncScheduler`; en iOS, `BGTaskScheduler` al migrar | — |
| Tokens | Interfaz `TokenStore`; en Android, **DataStore** cifrado con una llave del Android Keystore (Tink) | `EncryptedSharedPreferences`: obsoleta |
| Inyección de dependencias | **Manual** por ahora: un `AppContainer` en `:app` arma `core:data` | Koin y Hilt se deciden en un ADR propio junto con `ViewModel` y Navigation (TD-SK-003) |

Las versiones exactas se fijan al agregarlas a `gradle/libs.versions.toml`: la última estable compatible con el
Kotlin del proyecto. Si alguna exige subir Kotlin o AGP, la subida va en un PR aparte antes del primero de la capa
de datos.

### 2.2 DTO escritos a mano, sin generador

Los DTO de `core:network` se escriben a mano con `@Serializable`, uno por esquema del contrato, con el sufijo
`Dto` (`AthleteDto`, `SyncPageDto`). No se usa `openapi-generator`:

- Su salida para Kotlin Multiplatform maneja mal `type: [string, 'null']`, `anyOf`, `allOf` y los enums abiertos
  (un valor desconocido debe ignorarse, no romper la deserialización).
- El contrato es estable y mediano (~40 operaciones); el costo de escribirlos es una vez.

Para que no se separen del contrato, los **ejemplos del YAML son las fixtures de prueba**: un script los extrae a
`core/network/src/commonTest/resources/fixtures/` y cada DTO tiene una prueba que deserializa su ejemplo (ver §5).

Reglas de los DTO:

- `Json { ignoreUnknownKeys = true; explicitNulls = false }`: un campo nuevo del servidor no rompe a la app.
- Enums del contrato como `String` en el DTO y mapeados a `enum` de `core:model` en `core:data`; un valor
  desconocido se descarta o cae al valor por omisión que dice el contrato (`OTHER`, `HOME`).
- Dinero como `Long` de centavos; fechas como `LocalDate`, `LocalTime` e `Instant` de kotlinx-datetime con
  serializadores ISO 8601.

### 2.3 Módulos

```
core:model      Kotlin puro → Kotlin Multiplatform (commonMain). Enums y modelos de dominio
core:network    KMP. Ktor + DTO + SportKidApi por área + manejo de token y errores. No conoce la base
core:database   KMP. Esquema SQLDelight, tablas de recursos, cola de salida y cursor de /sync. No conoce la red
core:data       KMP. Repositorios, motor de sincronización, mapeos DTO ↔ fila ↔ modelo y reglas replicadas
core:ui         Android (Compose) hasta la migración. Sin cambios
feature:*       Android. Consumen los repositorios de core:data (interfaces) cuando lleguen los ViewModel
:app            AppContainer, WorkManager, TokenStore y Coil de Android
```

**Reglas de dependencia** (se agregan a las de `CLAUDE.md`):

- `core:network` y `core:database` dependen solo de `core:model`; no se conocen entre sí.
- `core:data` depende de `core:network`, `core:database` y `core:model`, y expone **interfaces** de repositorio y
  modelos de `core:model`; nunca DTO ni filas.
- `feature:*` puede depender de `core:data`, **nunca** de `core:network` ni de `core:database`.
- `core:designsystem` sigue sin dominio y sin datos.

Los tres módulos nuevos se crean con el plugin `kotlin-multiplatform` y `androidTarget()` + `jvm()` (este último para
correr las pruebas en la JVM sin emulador). Agregar `iosArm64()` / `iosSimulatorArm64()` el día de la migración solo
exige las implementaciones `actual` de iOS (driver de SQLDelight, motor Darwin, `TokenStore`).

### 2.4 Piezas de `core:data`

| Pieza | Responsabilidad |
|-------|-----------------|
| Repositorios (`AthleteRepository`, `AgendaRepository`, `ExpenseRepository`, `MediaRepository`, `AccountRepository`) | Leer de la base como `Flow` y escribir **en la base + la cola** en una transacción. Nunca esperan a la red |
| `Outbox` | Tabla de operaciones (`PUT`, `DELETE`, `POST`) con id de recurso, cuerpo, `baseVersion`, intentos y error. FIFO por recurso |
| `SyncEngine` | Vacía la cola y luego pide `/sync` con el cursor; aplica cada página y guarda el cursor en la misma transacción; maneja 409, 410, 401 y 426 según `sync-api.md` §4 |
| `SyncStatus` | `Flow` con `SYNCED`, `SYNCING`, `OFFLINE`, `ERROR` (README §5.5) y la hora del último `/sync` sin error |
| Reglas replicadas | Expansión de ocurrencias, asistencia, logros, gastos generados con id determinista y resumen del mes. Funciones puras en `commonMain`, con las mismas pruebas que documentan los `docs/api/*-api.md` |
| `Clock` | `kotlinx.datetime.Clock` inyectado; "hoy" sale de ahí o de `asOf`, nunca de `Clock.System` dentro de la lógica (TD-SK-010) |

Las operaciones que **requieren red** (invitaciones, miembros, transferencia, dispositivo de push y login) no van
a la cola: el repositorio las llama directo y devuelve un `Result` que la UI muestra.

### 2.5 Errores

`core:network` traduce cada respuesta a un `ApiResult<T>` sellado: `Success`, `Failure(ApiError)` y
`NetworkUnavailable`. `ApiError` lleva el código HTTP, `code`, `message` (que la UI muestra tal cual, en español) y
los `fields` de 422. Nada de excepciones de Ktor sale del módulo.

## 3. Consecuencias

**Positivas**

- Lo que se construye ahora se reutiliza tal cual en iOS: red, base, sincronización y reglas viven en `commonMain`.
- Las reglas que app y servidor deben calcular igual (asistencia, logros, ids de gastos) tienen pruebas en la JVM.
- Los features no cambian de arquitectura dos veces: pasan de `*Samples` a repositorios una sola vez.

**Negativas y riesgos**

- El equipo usa Retrofit y Room en otros proyectos (Kensho); Ktor y SQLDelight tienen curva de aprendizaje.
- Convivirán `java.time` (UI) y kotlinx-datetime (datos) hasta migrar la UI: los mapeos viven en un solo archivo
  de `core:ui` (`DateInterop.kt`) para no regarlos.
- Más módulos (3) y un plugin nuevo (`kotlin-multiplatform`) en el build.
- Los DTO a mano pueden separarse del contrato si nadie corre las pruebas de fixtures: las pruebas entran al CI
  (TD-SK-008).

## 4. Plan de adopción

Cada paso es un PR que compila y deja la app funcionando:

| # | PR | Resultado |
|---|----|-----------|
| 1 | Agregar las librerías al catálogo y convertir `core:model` a KMP | Sin cambios visibles |
| 2 | `core:network` con autenticación (`/auth/google`, `/auth/refresh`, `/me`) y pruebas con `MockEngine` | Login real detrás de un flag de debug |
| 3 | `core:database` + `core:data`: cola, `SyncEngine`, `/sync` con el tipo `me` | P20 muestra cuenta y estado de sincronización reales |
| 4 | Fase 2 del contrato: deportistas, deportes y miembros | P04, P08 y P19 sin `*Samples` |
| 5 | Fases 3 y 4: agenda, resultados, logros y gastos con sus reglas replicadas | P05–P16 sin `*Samples` |
| 6 | Fase 5: Coil + `MediaRepository` y dispositivo de push | Fotos y avisos reales |

Los pasos 4 a 6 traen los `ViewModel` (`Screen` stateful → `Content` stateless, ya previsto en `CLAUDE.md`), que
necesitan antes el ADR de inyección de dependencias y navegación.

## 5. Cómo se prueba

| Qué | Cómo |
|-----|------|
| DTO contra el contrato | Fixtures extraídas de los `example` de `sportkid-api.yaml`; cada DTO las deserializa y vuelve a serializar |
| Llamadas HTTP | Ktor `MockEngine`: rutas, encabezados, `Idempotency-Key`, renovación del token ante 401 (una sola vez) |
| Base y cola | SQLDelight con el driver en memoria de la JVM: upsert por versión, cascadas de borrado, FIFO de la cola |
| `SyncEngine` | `MockEngine` + base en memoria: 409 (gana el servidor), 410 (sincronización completa sin vaciar la cola), `ACCESS_REVOKED` |
| Reglas replicadas | Pruebas de tabla con los mismos casos de los documentos del API (D-15, D-16, D-22, D-28, D-30) |
| Asincronía | `kotlinx-coroutines-test` y Turbine para los `Flow` |

Esto también empieza a pagar TD-SK-001 (sin tests).

## 6. Al aceptar este ADR

- Cambiar el estado a **Aceptado** con la fecha.
- Registrar las librerías y las nuevas reglas de dependencia en `CLAUDE.md` (sección "Dependencias" y "Reglas de
  dependencia") y correr `python3 .github/scripts/sync_claude_to_copilot.py`.
- Marcar D-6 como resuelta en `docs/api/README.md` con enlace a este ADR.
