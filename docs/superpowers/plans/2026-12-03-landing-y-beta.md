# Landing de lockemon.es y beta abierta: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Landing de Lockemon en Astro con descarga del APK limitada a 100, textos legales en web y app, tope de altas por IP y actualizaciones dentro de la app.

**Architecture:** Web estática (`web/`, Astro) que sirve el Caddy común. La lógica de beta, actualizaciones, altas y borrado de cuenta vive en hooks de PocketBase (`server/pb_hooks`) con migraciones nuevas. La app añade aceptación legal en el registro y en el arranque, y en OPCIONES las entradas LEGAL, BORRAR CUENTA y VERSIÓN, además de un actualizador con `PackageInstaller`.

**Tech Stack:** Astro 5 (Node 20), CSS propio, Web Worker + WebCrypto. PocketBase 0.43 con hooks JS y pruebas `unittest` en Python. Kotlin y Compose con Ktor, WorkManager y Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-03-landing-y-beta-design.md`

## Global Constraints

- Rama `web/landing-beta` en el worktree `../lockemon-landing`, creado desde `main`.
- Commits solo a nombre de daespasa, **sin** líneas `Co-Authored-By`.
- **No** se despliega, ni se publica el repo, ni se sube un APK al VPS sin la autorización expresa del usuario en el momento.
- Voz de `BRAND.md`: frases cortas, tuteo, jerga de lockes sin explicar, sin exclamaciones en serie, sin superlativos ni lenguaje de venta. Botones con verbo y objeto.
- Afirmaciones: solo lo que existe en `main`. Torneos, combates, randomizer, otros juegos, iOS y Google Play van solo en «Lo que viene».
- Titular legal: **Daniel Espasa**, contacto **daespasa@gmail.com**. Edad mínima: **14 años**.
- Repo enlazado: `https://github.com/daespasa/lockemon`. Perfil: `https://github.com/daespasa`.
- Web sin cookies, analítica, fuentes remotas ni scripts de terceros.
- Fuente: `app/src/main/res/font/emerald_pixel_vector.ttf` (copiada a `web/public/fonts/`), acreditada en el pie.
- Sin sprites ni medallas de Pokémon sueltos en la web: solo dentro de capturas de la app.
- Límites: `LOCKEMON_BETA_LIMIT=100`. Prueba de trabajo de `bits=20` por defecto (`LOCKEMON_BETA_BITS`). Reto válido 2 min, ticket válido 10 min. 1 ticket por IP cada 24 h. Hashes de IP de la beta purgados a los 30 días. Altas: 3 por IP cada 24 h, purgadas a las 24 h. Actualizaciones: comprobación como mucho cada 12 h.
- Versión de condiciones: `TERMS_VERSION = "2026-12-03"`, igual en servidor (`lib/legal.js`) y app (`data/Legal.kt`).
- Pruebas de servidor: `python3 -m unittest discover -s server/tests` con `LOCKEMON_API` apuntando a PocketBase local (`deploy/README.md`). App: `./gradlew :app:testDebugUnitTest`.

## Review Focus

1. **Peticiones simultáneas en la plaza 100:** con `LIMIT` bajo y varias descargas en paralelo, nunca se canjean más de `LIMIT`. Prueba en la tarea 2.
2. **Usuarios del piloto sin `terms_version`:** al abrir la versión nueva ven las condiciones y pueden seguir; ninguna petición suya falla por no tenerlas. Pruebas en las tareas 4 y 7.
3. **Borrar la cuenta del dueño de una sala con otros jugadores:** la sala sigue y pasa al miembro más antiguo; borrar a un dueño que está solo se lleva la sala. Prueba en la tarea 4.
4. **APK de actualización con hash distinto o `versionCode` menor o igual:** no se instala ni se ofrece. Prueba en la tarea 8.
5. **Navegador sin JS o sin `crypto.subtle` (HTTP, navegadores viejos):** el botón explica qué falta en vez de quedarse girando. Prueba Playwright en la tarea 11.

---

## Estructura de ficheros

**Servidor**
- `server/pb_hooks/lib/iphash.js`: `ipHash(e) -> string` (HMAC-SHA256 de la IP real con `LOCKEMON_IP_SECRET`).
- `server/pb_hooks/lib/beta.js`: `leadingZeroBits(hex) -> number`, `signChallenge(...)`, `verifyChallenge(...)`.
- `server/pb_hooks/beta.pb.js`: endpoints de la beta y purga diaria.
- `server/pb_hooks/lib/legal.js`: `TERMS_VERSION`.
- `server/pb_hooks/signup.pb.js`: tope de altas por IP y aceptación obligatoria.
- `server/pb_hooks/account.pb.js`: `POST /api/lockemon/account/terms` y `POST /api/lockemon/account/delete`.
- `server/pb_hooks/updates.pb.js`: `GET /api/lockemon/app/latest` y `GET /api/lockemon/app/apk`.
- `server/pb_migrations/m014_beta_and_legal.js`: colecciones `beta_downloads`, `beta_nonces` y `signup_ips`, campos `terms_version` y `terms_accepted` en `users`, y reglas de límite.
- `server/tests/test_beta.py` y `server/tests/test_legal.py`: reutilizan `call`, `_env` y el arranque de `test_api.py` (importar `from test_api import call, _env, ApiTest`).
- `deploy/docker-compose*.yml`, `deploy/.env.example` y `deploy/caddy/lockemon.caddy`.

**App** (`app/src/main/java/dev/lockemon/`)
- `data/Legal.kt`: `TERMS_VERSION` y las URL legales.
- `data/PocketBaseClient.kt`: `register(..., termsVersion)`, `acceptTerms()`, `deleteAccount()`, `latestRelease()` y `downloadApk(...)`.
- `data/Updates.kt`: `Release`, `isNewer` y `UpdateWorker`.
- `ui/welcome/*`: casilla legal en el paso de credenciales.
- `ui/ajustes/OptionsScreen.kt` y `ui/ajustes/LegalScreen.kt`: LEGAL, BORRAR CUENTA y VERSIÓN.
- `ui/AppNav.kt`: puerta de condiciones al arrancar y aviso de actualización.

**Web** (`web/`)
- `package.json`, `astro.config.mjs` y `src/styles/gba.css`: tokens y ventanas.
- `src/components/`: `Window.astro`, `TextBox.astro`, `TabCard.astro`, `Sign.astro`, `Phone.astro`, `BetaPanel.astro`, `Header.astro` y `Footer.astro`.
- `src/scripts/pow-worker.js` y `src/scripts/beta.js`.
- `src/layouts/Base.astro`.
- `src/pages/index.astro`, `aviso-legal.astro`, `privacidad.astro`, `condiciones.astro` y `cookies.astro` (`/s/*` se queda en Caddy).
- `public/fonts/`, `public/media/` y `public/legal/` si hiciera falta.
- `tests/landing.spec.ts` (Playwright).

---

### Task 1: Esquema y utilidades de IP y prueba de trabajo

**Files:**
- Create: `server/pb_migrations/m014_beta_and_legal.js`, `server/pb_hooks/lib/iphash.js`, `server/pb_hooks/lib/beta.js`, `server/pb_hooks/lib/legal.js`
- Modify: `deploy/.env.example` (añade `LOCKEMON_IP_SECRET`, `LOCKEMON_BETA_SECRET`, `LOCKEMON_BETA_LIMIT=100`, `LOCKEMON_BETA_BITS=20` y `LOCKEMON_RELEASE_DIR=/pb/release`)
- Test: `server/tests/test_beta.py`

**Interfaces:**
- Produces:
  - Colección `beta_downloads`: `ip_hash` (texto), `token_hash` (texto, único), `expires` (fecha) y `redeemed` (fecha o vacío), con `created` automático. Todas las reglas a `null` (solo superusuario).
  - Colección `beta_nonces`: `nonce` (texto, único), con `created` automático. Reglas `null`.
  - Colección `signup_ips`: `ip_hash`, con `created` automático. Reglas `null`.
  - En `users`: `terms_version` (texto) y `terms_accepted` (fecha). No los puede escribir el cliente; solo hooks.
  - Reglas de límite que se añaden, al estilo de `m011`: `{label:"/api/lockemon/beta/", maxRequests:10, duration:60}` y `{label:"/api/lockemon/app/", maxRequests:30, duration:60}`.
  - `ipHash(e: RequestEvent) -> string`: hex HMAC-SHA256 de `e.realIP()` con `$os.getenv("LOCKEMON_IP_SECRET")`. Lanza un error si el secreto falta.
  - `leadingZeroBits(hex: string) -> number`.
  - `signChallenge(nonce, bits, expires) -> sig` y `verifyChallenge({nonce,bits,expires,sig}) -> bool`, con HMAC de `nonce|bits|expires` y `LOCKEMON_BETA_SECRET`.
  - `TERMS_VERSION = "2026-12-03"`.

- [ ] **Step 1: Escribir la prueba que falla.** `test_beta.py::test_schema_is_private`: un usuario normal recibe 403 o 404 al listar `beta_downloads`, `beta_nonces` y `signup_ips`. Con un usuario creado por el admin, `PATCH users/{id}` con `terms_version` desde su propio token no cambia el campo.
- [ ] **Step 2:** `python3 -m unittest server.tests.test_beta -v`. Se espera FAIL: la colección no existe y responde 404 por otra razón; la prueba comprueba también que el superusuario sí puede listar.
- [ ] **Step 3: Implementar la migración y las librerías.** Para impedir que el cliente toque los campos `terms_*`, usar `onRecordUpdateRequest` en `users` y reponer los valores originales si el que pide no es superusuario. La reversión de la migración elimina colecciones, campos y reglas.
- [ ] **Step 4:** Reiniciar PocketBase local (`docker compose up -d --build` en `deploy/`) y volver a pasar la prueba. Se espera PASS.
- [ ] **Step 5: Commit** «Añade el esquema de la beta y los campos legales».

### Task 2: Descarga de la beta

**Files:**
- Create: `server/pb_hooks/beta.pb.js`
- Modify: `deploy/docker-compose.yml` y `deploy/docker-compose.servidor.yml` (montan `${LOCKEMON_RELEASE_HOST_DIR:-./release}:/pb/release:ro`), `.gitignore` (`deploy/release/`)
- Test: `server/tests/test_beta.py`

**Interfaces:**
- Consumes: Task 1.
- Produces (rutas exactas que usa la web):
  - `GET /api/lockemon/beta` → `200 {open: bool, remaining: int, limit: int}`.
  - `POST /api/lockemon/beta/challenge` → `200 {nonce: string(32 hex), bits: int, expires: int(ms epoch), sig: string}`. Responde 410 `{message}` si la beta está cerrada.
  - `POST /api/lockemon/beta/ticket` con `{nonce, bits, expires, sig, counter: int}` → `200 {url: "/api/lockemon/beta/apk/<token>", expires: int}`. Errores:
    - 400: firma, caducidad o prueba de trabajo incorrectas.
    - 409: nonce usado.
    - 429: la IP ya tiene un ticket en las últimas 24 h.
    - 410: la beta está cerrada.
  - `GET /api/lockemon/beta/apk/{token}` → 200 con el APK (`application/vnd.android.package-archive`, `Content-Disposition: attachment; filename="lockemon-beta.apk"`). 410 si caducó, no existe o el primer canje encuentra la beta llena.
  - El APK es `$LOCKEMON_RELEASE_DIR/lockemon.apk`. Si falta, responde 503 `{message:"La beta aún no está abierta"}` y `open:false`.
  - Prueba de trabajo: `hex(SHA-256(UTF8(nonce + ":" + counter)))` con al menos `bits` ceros iniciales.

- [ ] **Step 1: Escribir las pruebas que fallan** en `test_beta.py`. Cada prueba fija la IP con la cabecera `X-Forwarded-For: 203.0.113.<n>` (distinta por prueba, con `trustedProxy` ya activo) y borra sus registros de `beta_downloads` en la limpieza. El límite y los bits se ajustan desde la prueba con un `.env` de pruebas: `LOCKEMON_BETA_LIMIT=3` y `LOCKEMON_BETA_BITS=8` en el entorno local, documentado en `deploy/README.md`. Un APK falso de 1 KB va en `deploy/release/lockemon.apk`, creado por el `setUpClass` si no existe.
  - `test_status_reports_remaining`: `remaining == limit - canjeados`.
  - `test_ticket_rejects_bad_pow`, `test_ticket_rejects_tampered_sig` y `test_ticket_rejects_expired` (reto con `expires` pasado y firma válida, generada desde la prueba con `LOCKEMON_BETA_SECRET`): 400.
  - `test_nonce_single_use`: el mismo reto resuelto dos veces da 200 y luego 409.
  - `test_one_ticket_per_ip_per_day`: segundo ticket desde la misma IP, 429.
  - `test_token_redownload_does_not_consume`: el mismo token dos veces da 200 y 200, y `remaining` baja solo 1. Los bytes devueltos coinciden con el fichero.
  - `test_closes_exactly_at_limit_under_concurrency`: 6 IPs distintas obtienen ticket, se canjean los 6 a la vez con `ThreadPoolExecutor`, exactamente 3 dan 200 y el resto 410. Después, `GET /beta` devuelve `open:false, remaining:0` y `challenge` da 410.
  - `test_missing_apk_is_closed`: se renombra el fichero; `open:false`, y `challenge` da 503.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL (404 en las rutas).
- [ ] **Step 3: Implementar `beta.pb.js`.**
  - El canje va en `e.app.runInTransaction`: se cuentan los `redeemed != ""` y, si es menor que `LIMIT` o el token ya estaba canjeado, se marca `redeemed` si estaba vacío. Fuera de la transacción se responde con `e.blob(200, mime, $os.readFile(path))` y las cabeceras.
  - El token se genera con `$security.randomString(43)`. Se guarda `$security.sha256(token)`.
  - Purga con `cronAdd("beta_purge", "15 4 * * *", ...)`: `beta_downloads.created` con más de 30 días, `beta_nonces` con más de 1 día y `signup_ips` con más de 1 día.
- [ ] **Step 4:** Ejecutar `test_beta.py` y `test_api.py`. Se espera PASS en todo.
- [ ] **Step 5: Commit** «Abre la descarga de la beta con 100 plazas».

### Task 3: Altas con condiciones y tope por IP

**Files:**
- Create: `server/pb_hooks/signup.pb.js`
- Modify: `server/tests/test_api.py` (el ayudante `user()` crea cuentas como superusuario, al que el hook no afecta)
- Test: `server/tests/test_legal.py`

**Interfaces:**
- Consumes: `ipHash`, `TERMS_VERSION` y `signup_ips`.
- Produces: el alta pública en `users` exige `terms_version == TERMS_VERSION` y `terms_accepted_now: true` en el cuerpo. El hook pone `terms_accepted` con la hora del servidor. Si faltan, responde 400 `{message:"Acepta las condiciones para crear la cuenta"}`. La cuarta alta desde la misma IP en 24 h da 429 `{message:"Demasiadas cuentas nuevas desde esta conexión. Prueba mañana."}`. Al superusuario no le afectan ninguna de las dos reglas.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `test_signup_requires_terms`: alta sin campos → 400. Con `terms_version` antigua → 400. Con la actual → 200, y el registro tiene `terms_version` y `terms_accepted` no vacío.
  - `test_signup_caps_three_per_ip_per_day`: cuatro altas válidas desde `X-Forwarded-For: 198.51.100.7` dan 200, 200, 200 y 429. Esperar 61 s no hace falta: el límite de 12 por minuto no salta con 4.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar** `onRecordCreateRequest` para `users`. Si `e.hasSuperuserAuth()`, sigue sin más. Si no, comprueba los campos, cuenta los `signup_ips` de las últimas 24 h, pone los campos legales, llama a `e.next()` y crea el registro en `signup_ips`.
- [ ] **Step 4:** Ejecutar `test_legal.py` y `test_api.py` completos. Se espera PASS.
- [ ] **Step 5: Commit** «Exige las condiciones y limita las altas por conexión».

### Task 4: Aceptar condiciones y borrar la cuenta

**Files:**
- Create: `server/pb_hooks/account.pb.js`
- Test: `server/tests/test_legal.py`

**Interfaces:**
- Produces:
  - `POST /api/lockemon/account/terms` (con sesión) y cuerpo `{terms_version}`. Si es la actual, guarda los campos y responde `200 {terms_version}`. Si no, 400. El campo `terms_version` del usuario es visible para él mismo; la app lo lee del registro de `auth-refresh`.
  - `POST /api/lockemon/account/delete` (con sesión) y cuerpo `{password}`. Si la contraseña no es correcta, 400. Si es correcta, en una transacción, para cada sala con `owner == yo`:
    - Si hay otros miembros, el dueño pasa al usuario del miembro con `created` más antiguo, que se añade a `admins`.
    - Si no los hay, la sala se borra.

    Después se quita al usuario de `admins` en todas las salas y se borra el usuario: miembros, snapshots e historial caen en cascada. Responde 204.
  - Ningún endpoint autenticado rechaza a un usuario por no tener `terms_version`: es la app la que lo pide.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `test_accept_terms_updates_user`.
  - `test_delete_wrong_password_400`.
  - `test_delete_owner_alone_removes_room`.
  - `test_delete_owner_with_members_transfers_room`: la sala sigue, `owner` es el segundo usuario y está en `admins`.
  - `test_pilot_user_without_terms_can_still_use_api`: un usuario creado por el admin sin campos legales hace `GET /api/collections/rooms/records` → 200.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.** La contraseña se comprueba con `user.validatePassword(password)`.
- [ ] **Step 4:** Ejecutar `test_legal.py` y `test_api.py`. Se espera PASS.
- [ ] **Step 5: Commit** «Permite aceptar las condiciones y borrar la cuenta».

### Task 5: Endpoints de actualización

**Files:**
- Create: `server/pb_hooks/updates.pb.js`
- Test: `server/tests/test_beta.py`

**Interfaces:**
- Produces:
  - `$LOCKEMON_RELEASE_DIR/latest.json` = `{versionCode:int, versionName:string, sha256:string(hex), size:int, notes:string}`, escrito a mano al publicar.
  - `GET /api/lockemon/app/latest` (público) → ese JSON con `Cache-Control: public, max-age=300`. Si falta, 404.
  - `GET /api/lockemon/app/apk` (con `$apis.requireAuth()`) → el mismo `lockemon.apk`. No toca `beta_downloads`.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `test_latest_returns_manifest`.
  - `test_apk_requires_auth`: sin token, 401.
  - `test_apk_with_auth_does_not_count`: `remaining` no cambia.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4:** Ejecutarlas. Se espera PASS.
- [ ] **Step 5: Commit** «Sirve la última versión de la app a los jugadores».

### Task 6: App: casilla legal en el registro

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/Legal.kt`
- Modify: `data/PocketBaseClient.kt` (`register`), `data/AuthRepository.kt`, `ui/welcome/WelcomeFlow.kt`, `ui/welcome/WelcomeScreen.kt` y `ui/AppNav.kt:317`
- Test: `app/src/test/java/dev/lockemon/ui/welcome/WelcomeScreenTest.kt` y un `WelcomeFlowTest` si existe (si no, en el mismo fichero), además de `data/PocketBaseClientRegisterTest.kt`

**Interfaces:**
- Produces:
  - `object Legal { const val TERMS_VERSION = "2026-12-03"; const val BASE = "https://lockemon.es"; val TERMS = "$BASE/condiciones"; val PRIVACY = "$BASE/privacidad"; val NOTICE = "$BASE/aviso-legal"; val COOKIES = "$BASE/cookies" }`.
  - `PocketBaseClient.register(email, password, name, avatar)` envía además `terms_version = Legal.TERMS_VERSION` y `terms_accepted_now = true`.
  - `WelcomeFlow.accepted: Boolean` (por defecto `false`) y `fun accept(value: Boolean)`. `submitted()` no avanza si `registering && !accepted`.
  - En el paso Credentials, cuando `registering`: una fila de casilla («Tengo 14 años o más y acepto las condiciones y la privacidad») con rol `Checkbox` y 44 dp. Los textos «condiciones» y «privacidad» abren su URL con `Intent.ACTION_VIEW`. El profesor dice «Antes, acepta las condiciones.» si se intenta enviar sin marcarla.
  - Una respuesta 429 en el registro muestra el mensaje del servidor.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `registerSendsTermsVersion` (MockEngine): el cuerpo contiene `"terms_version":"2026-12-03"` y `"terms_accepted_now":true`.
  - `cannotSubmitRegistrationWithoutAccepting` (puro, sobre `WelcomeFlow`).
  - `loginDoesNotNeedAccepting`.
  - En `WelcomeScreenTest`, `termsCheckboxShownOnlyWhenRegistering`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*Welcome*' --tests '*Register*'`. Se espera FAIL.
- [ ] **Step 3: Implementar.** Usar los componentes de `ui/gba/`; si no hay casilla, crear `GbaCheckbox` en `ui/gba/Windows.kt` con un ▶ o un cuadro de tinta en píxeles enteros.
- [ ] **Step 4:** Ejecutar `./gradlew :app:testDebugUnitTest`. Se espera PASS.
- [ ] **Step 5: Commit** «Pide aceptar las condiciones al crear la cuenta».

### Task 7: App: condiciones al arrancar, LEGAL y BORRAR CUENTA

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/ajustes/LegalScreen.kt`
- Modify: `data/PocketBaseClient.kt`, `data/AuthRepository.kt` (`restore()` devuelve además `termsVersion: String`, leído del `record` de `auth-refresh`), `ui/ajustes/OptionsScreen.kt` y `ui/AppNav.kt`
- Test: `app/src/test/java/dev/lockemon/ui/ajustes/OptionsAndCreditsTest.kt` y `data/AuthRepositoryTest.kt`

**Interfaces:**
- Consumes: Task 4 y `Legal`.
- Produces:
  - `PocketBaseClient.acceptTerms(): Unit` → `POST /api/lockemon/account/terms`.
  - `PocketBaseClient.deleteAccount(password: String): Unit` → `POST /api/lockemon/account/delete`.
  - `Session` sin cambios. Nuevo `AuthRepository.termsVersion: StateFlow<String?>`, actualizado en `restore()` y `login()`.
  - `AppNav`: si hay sesión y `termsVersion != Legal.TERMS_VERSION`, antes de la sala se muestra `TermsGate`: una `DialogBox` del profesor con los enlaces y el menú ACEPTAR / CERRAR SESIÓN. Al aceptar, llama a `acceptTerms()` y continúa.
  - OPCIONES gana `OptionRow("legal", "LEGAL")`, que abre `LegalScreen` (menú: AVISO LEGAL, PRIVACIDAD, CONDICIONES, COOKIES y BORRAR CUENTA, más SALIR). BORRAR CUENTA pide la contraseña con el teclado GBA, confirma con «Se borrarán tu cuenta y tus partidas. Las salas que lleves pasan a otro jugador.» (SÍ / NO), llama a `deleteAccount`, cierra la sesión y vuelve al título.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `restoreExposesTermsVersion`.
  - `pilotUserWithoutTermsSeesGate`.
  - `acceptingGateCallsServerAndContinues`.
  - `optionsHasLegalRow`.
  - `deleteAccountAsksPasswordThenConfirm`.
  - `deleteAccountLogsOut`.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4:** Ejecutar `./gradlew :app:testDebugUnitTest`. Se espera PASS.
- [ ] **Step 5: Commit** «Añade los textos legales y el borrado de cuenta a OPCIONES».

### Task 8: App: actualizaciones

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/Updates.kt` y `app/src/main/java/dev/lockemon/ui/ajustes/VersionScreen.kt` (o una sección dentro de OPCIONES)
- Modify: `AndroidManifest.xml` (`REQUEST_INSTALL_PACKAGES` y un `FileProvider` si se usa archivo; preferible la sesión de `PackageInstaller` sin `FileProvider`), `data/PocketBaseClient.kt`, `ui/ajustes/OptionsScreen.kt`, `ui/AppNav.kt` y `app/build.gradle.kts` (`versionCode = 3`, `versionName = "0.2.0"`)
- Test: `app/src/test/java/dev/lockemon/data/UpdatesTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class Release(val versionCode: Int, val versionName: String, val sha256: String, val size: Long, val notes: String)`.
  - `fun Release.isNewerThan(installed: Int): Boolean`.
  - `PocketBaseClient.latestRelease(): Release?`: 404 → `null`.
  - `PocketBaseClient.downloadApk(target: java.io.File): Unit`, en streaming a fichero.
  - `class UpdateChecker(pb, prefs, clock, installedCode)` con `suspend fun check(force: Boolean): Release?`. Respeta las 12 h salvo `force` y guarda `updates/last_check`.
  - `fun verifiedApk(file: File, expectedSha256: String): Boolean`. Si es `false`, se borra el fichero.
  - `UpdateWorker` (WorkManager, `NetworkType.CONNECTED`): descarga en `cacheDir/updates/lockemon-<code>.apk` y comprueba el hash.
  - `fun installApk(context, file)`: sesión de `PackageInstaller` con `setRequireUserAction(USER_ACTION_NOT_REQUIRED)` en API 31 o superior. Si `!packageManager.canRequestPackageInstalls()`, abre `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` para el paquete.
  - Aviso en `AppNav` con una `DialogBox`: «Hay versión nueva (0.2.1). ¿Actualizar?» con SÍ / LUEGO.
  - OPCIONES → VERSIÓN: «Versión 0.2.0», «Última comprobación: hoy, 18:20» y el menú BUSCAR ACTUALIZACIÓN / SALIR.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `newerOnlyWhenCodeGreater` (con 2, 3 y 3).
  - `checkSkipsWithin12h`.
  - `forceChecksAnyway`.
  - `latest404IsNull` (MockEngine).
  - `wrongHashDeletesFile`.
  - `rightHashKeepsFile`.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4:** Ejecutar `./gradlew :app:testDebugUnitTest`. Se espera PASS.
- [ ] **Step 5: Comprobar en el móvil** (CPH2797 por adb, si está conectado). Instalar un `release` 0.2.0, poner en el servidor local un 0.2.1 firmado con `latest.json`, abrir la app y aceptar. Debe quedar instalada la 0.2.1. Si no hay móvil, se anota como pendiente en el relevo.
- [ ] **Step 6: Commit** «Busca e instala las actualizaciones desde la app».

### Task 9: Web: base de Astro y sistema de ventanas

**Files:**
- Create: `web/package.json` (con `astro@^5` y `@playwright/test` en dev; scripts `dev`, `build`, `preview` y `test`), `web/astro.config.mjs` (`site: "https://lockemon.es"`, salida estática), `web/src/styles/gba.css`, `web/src/layouts/Base.astro`, `web/src/components/{Window,TextBox,TabCard,Sign,Header,Footer}.astro`, `web/public/fonts/emerald_pixel_vector.ttf` (y `.woff2` convertido con `fonttools`), el favicon a partir del candado y `web/.gitignore`
- Modify: `.gitignore` en la raíz si hace falta y `BRAND.md` (excepción de la fuente en la landing, decisión del 3 de diciembre de 2026)
- Test: `web/tests/landing.spec.ts`

**Interfaces:**
- Produces:
  - Variables CSS copiadas de `DESIGN.md`: `--sky:#58A8B8`, `--ink:#383838`, `--shadow:#B8B8C0`, `--paper:#F2F4EE`, `--tag:#F8D030`, `--diario:#48A040`, `--partida:#D85838`, `--premios:#D8A820` y `--admin:#7880A0`.
  - Unidad `--px` (un píxel GBA): 3 px en el móvil y 4 px a partir de 900 px.
  - Componentes con `slot`:
    - `<Window cursor?>`: menú.
    - `<TextBox more?>`: caja de texto.
    - `<TabCard color title>`: ficha con pestaña.
    - `<Sign>`: letrero.
  - `Base.astro` recibe `title`, `description` y `path`, y precarga la fuente. SEO en la cabecera:
    - `<html lang="es">` y `<link rel="canonical" href="https://lockemon.es{path}">`.
    - `og:title`, `og:description`, `og:url`, `og:type=website`, `og:locale=es_ES` y `og:image=/og.png` (1200×630), además de `twitter:card=summary_large_image`.
    - `theme-color` #58A8B8.
    - En la portada, JSON-LD `SoftwareApplication`: `name` Lockemon, `operatingSystem` Android, `applicationCategory` GameApplication, `offers.price` 0 y `author` Person Daniel Espasa con `url` `https://github.com/daespasa`.
    - Un `h1` por página y títulos de menos de 60 caracteres. Descripciones de 120 a 160 caracteres, escritas con la voz de `BRAND.md`.
  - `Header` con un menú plegable en el móvil, hecho con `<details>` y sin JS.
  - `Footer` con el aviso de fan-made, los créditos, los enlaces legales, el contacto y el repo.

- [ ] **Step 1: Escribir las pruebas que fallan** `seo head`: canonical, `og:image`, un solo `h1`, `lang=es` y JSON-LD que se puede analizar como JSON. Además, `home has no third-party requests`: Playwright abre `/` y todas las peticiones son al mismo origen. Y `layout fits at 360px`: `document.documentElement.scrollWidth <= 360`.
- [ ] **Step 2:** `cd web && npm install && npx playwright install chromium && npm run build && npx playwright test`. Se espera FAIL (la página no existe).
- [ ] **Step 3: Implementar** la base y un `index.astro` mínimo con cabecera y pie. Invocar las skills `design-taste-frontend` y `no-ai-slop` antes de escribir el CSS; manda la sección 6 del diseño cuando choquen.
- [ ] **Step 4:** Ejecutar `npm run build && npx playwright test`. Se espera PASS.
- [ ] **Step 5: Commit** «Crea la web en Astro con las ventanas de la app».

### Task 10: Web: contenido, capturas y movimiento

**Files:**
- Modify: `web/src/pages/index.astro`
- Create: `web/src/components/Phone.astro`, `web/src/scripts/typewriter.js`, `web/public/media/*` (pósteres `.webp`, vídeos `.mp4` y `.webm`) y `tools/web/capture.sh` (`adb exec-out screencap -p` y `adb shell screenrecord --time-limit 10`, más `ffmpeg` a H.264 y VP9 sin audio a 720 px de alto)
- Test: `web/tests/landing.spec.ts`

**Interfaces:**
- Consumes: Task 9.
- Produces:
  - Las secciones 1–7 y 9 del diseño (5.2), con estos `id`: `#inicio`, `#como-va`, `#que-hace`, `#proyecto`, `#lo-que-viene`, `#equipo`, `#beta` y `#preguntas`.
  - Textos que manda el diseño:
    - Titular: «Juega tus lockes con tus amigos.»
    - Pasos: «Crea la sala, pon las reglas y pasa el código.»
    - Equipo: «Daniel Espasa», con `github.com/daespasa` y el repo.
  - Lo que viene: torneos y combates, ROM randomizada con semilla común, más juegos (GBA y luego DS) y Google Play, sin fechas.
  - `Phone.astro` recibe `poster`, `mp4`, `webm` y `alt`. Usa `<video autoplay muted loop playsinline preload="none" poster>`. Con `prefers-reduced-motion`, solo `<img>`.
  - `typewriter.js`: `IntersectionObserver` que escribe cada `[data-type]` una vez, desactivado con movimiento reducido. Sin JS, el texto ya está completo en el HTML.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `sections present`: existen los `id`.
  - `no unbuilt features advertised`: el texto fuera de `#lo-que-viene` no contiene «torneo», «combate», «randomiz», «iOS» ni «Google Play».
  - `reduced motion shows posters`: con `reducedMotion: 'reduce'` no hay `<video>` reproduciéndose.
  - `copy has no exclamation runs`: no aparece `!!` ni `¡…!¡`.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Grabar los medios** con `tools/web/capture.sh`, en una sala de pruebas local con los nombres Dani, Lucía, Marcos e Irene: Diario en directo, una captura que llega, reglamento, ruleta, Dar recompensa, ficha de entrenador, mundo y OPCIONES → EMULADOR. Si no hay móvil, pósteres provisionales y anotarlo.
- [ ] **Step 4: Implementar las secciones.** La redacción final sigue `BRAND.md`; los textos se revisan con la skill `no-ai-slop` contra su TELLS.md.
- [ ] **Step 5:** Ejecutar `npm run build && npx playwright test`. Se espera PASS. Revisar visualmente con capturas de Playwright a 360, 768 y 1280 px.
- [ ] **Step 6: Commit** «Cuenta qué es Lockemon con capturas de la app».

### Task 11: Web: panel de la beta

**Files:**
- Create: `web/src/components/BetaPanel.astro`, `web/src/scripts/beta.js` y `web/src/scripts/pow-worker.js`
- Modify: `web/src/pages/index.astro` (`#beta`) y `web/astro.config.mjs` (en desarrollo, proxy de `/api` a `http://localhost:8090`)
- Test: `web/tests/beta.spec.ts`

**Interfaces:**
- Consumes: las rutas de la tarea 2, servidas desde el mismo origen (Caddy enruta `lockemon.es/api/lockemon/beta*` a PocketBase en la tarea 12).
- Produces:
  - Panel `<Window>` con las plazas: «Quedan 37 de 100».
  - Botón «Descargar el APK» con estos estados de texto:
    - «Comprobando que no eres un bot…»
    - «Listo. Si no empieza, toca aquí.»
    - «Beta cerrada. Las 100 plazas están cogidas.»
    - «Ya descargaste hoy desde esta conexión.»
    - «Este navegador no puede hacer la comprobación. Prueba con Chrome o Firefox actualizados.»
  - `<noscript>`: «Para descargar hace falta JavaScript.»
  - El worker recibe `{nonce, bits}`, prueba contadores desde 0 con `crypto.subtle.digest("SHA-256", ...)` y devuelve `{counter}`. Contar los bits igual que `leadingZeroBits` del servidor.
  - Instrucciones de instalación: permitir «instalar apps desconocidas» para el navegador, abrir el APK y tener tu ROM de Esmeralda en español.

- [ ] **Step 1: Escribir las pruebas que fallan** (contra PocketBase local con `LOCKEMON_BETA_LIMIT=3` y `BITS=8`).
  - `shows remaining`.
  - `downloads apk`: el `download` de Playwright se llama `lockemon-beta.apk`.
  - `second attempt same ip shows already-downloaded`.
  - `closed when full`.
  - `no subtle shows unsupported`: con `page.addInitScript` que borra `crypto.subtle`.
  - `no js shows noscript`.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.**
- [ ] **Step 4:** Ejecutarlas. Se espera PASS. Medir en el móvil (o con Chrome con la CPU ralentizada ×4) que `bits=20` resuelve en menos de 5 s; si no, bajar el valor por defecto en `.env.example` y anotarlo.
- [ ] **Step 5: Commit** «Añade el panel de descarga de la beta».

### Task 12: Web: páginas legales, invitación y despliegue preparado

**Files:**
- Create: `web/src/pages/{aviso-legal,privacidad,condiciones,cookies}.astro`, `tools/web/deploy.sh`. `/s/*` se queda en Caddy tal cual (una web estática no puede generar rutas dinámicas) (rsync de `web/dist/` y de `deploy/release/` al VPS; **no se ejecuta en este plan**)
- Modify: `deploy/caddy/lockemon.caddy` y `deploy/README.md` (sección «Landing y beta»: cómo publicar un APK con `latest.json`, variables y orden de despliegue de la sección 5.6 del diseño)
- Test: `web/tests/legal.spec.ts`

**Interfaces:**
- Produces:
  - SEO del sitio:
    - `web/public/robots.txt`: `Allow: /`, `Disallow: /s/` y la línea `Sitemap: https://lockemon.es/sitemap.xml`.
    - `sitemap.xml` generado en la compilación con un endpoint estático `src/pages/sitemap.xml.ts` que lista las cinco páginas, sin dependencias nuevas.
    - `public/og.png` de 1200×630: rótulo LOCKEMON en pixel y una captura del Diario sobre `--sky`, compuesto con la skill `app-preview-craft` o con `sharp`.
    - `/s/*` con `noindex`: se añade `<meta name="robots" content="noindex">` a la página de invitación de `lockemon.caddy`.
    - Las páginas legales se indexan (sin `noindex`).
  - Las cuatro páginas con los contenidos de la sección 5.6 del diseño. Titular Daniel Espasa, daespasa@gmail.com, servidor Contabo (UE), AEPD, 14 años y GPL-3.0 con enlace al repo. Fecha «Última actualización: 3 de diciembre de 2026», igual a `TERMS_VERSION`.
  - Bloque de `lockemon.caddy` para `lockemon.es`:
    - Se mantienen `/.well-known/assetlinks.json` y `/s/*`.
    - `handle /api/lockemon/beta*` hace `reverse_proxy lockemon-pocketbase:8090`.
    - `handle` final: `root * /srv/lockemon-web`, `file_server`, `encode zstd gzip`, `try_files {path} {path}/ {path}.html` y cabeceras `Content-Security-Policy "default-src 'self'; img-src 'self' data:; media-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; worker-src 'self'; frame-ancestors 'none'"`, `X-Content-Type-Options nosniff` y `Referrer-Policy strict-origin-when-cross-origin`.
    - El montaje `/opt/apps/lockemon/web:/srv/lockemon-web:ro` en el compose del proxy común se documenta en el README; no se toca el VPS.

- [ ] **Step 1: Escribir las pruebas que fallan.**
  - `legal pages exist and link from footer`.
  - `privacy names controller and contact`: contiene «Daniel Espasa» y «daespasa@gmail.com».
  - `cookies says no cookies`: tras navegar por todo el sitio, `context.cookies()` está vacío.
  - `robots and sitemap`: `/robots.txt` enlaza el sitemap, y `/sitemap.xml` lista las cinco URL absolutas y ninguna de `/s/`.
  - `og image is 1200x630`.
- [ ] **Step 2:** Ejecutarlas. Se espera FAIL.
- [ ] **Step 3: Implementar.** Validar Caddy con `docker run --rm -v $PWD/deploy/caddy:/c caddy:2-alpine caddy validate --config /c/lockemon.caddy --adapter caddyfile` (con un Caddyfile de prueba que lo importe si hace falta).
- [ ] **Step 4:** Ejecutar `npx playwright test` completo y Lighthouse sobre `npm run preview` (rendimiento y accesibilidad ≥ 90, SEO ≥ 95, en móvil). Se espera PASS.
- [ ] **Step 5:** Actualizar `docs/RELEVO.md`: qué está hecho, las pruebas, lo pendiente (repo público, despliegue y apertura de la beta, que requieren autorización) y la siguiente acción.
- [ ] **Step 6: Commit** «Añade los textos legales y prepara el despliegue de la landing».
