# Compartir el código de sala Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Invitar con el menú de compartir, un QR y un enlace `https://lockemon.es/s/<CÓDIGO>` que abre la app y une a la sala.

**Architecture:** Una ventana INVITAR genera el QR en el móvil con zxing y comparte con `Intent.ACTION_SEND`. Un App Link verificado lleva el código a `AppNav`, que se une con `POST /api/lockemon/join` (idempotente). Caddy sirve `assetlinks.json` y una página de respaldo.

**Tech Stack:** Compose, `com.google.zxing:core:3.5.3`, `com.google.android.gms:play-services-code-scanner:16.1.0`, Caddy.

**Spec:** `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md` (sección 2). Requiere el plan de coherencia visual terminado (usa `InfoTag`, `MenuWindow` y `TextBox`).

## Global Constraints

- Enlace: `https://lockemon.es/s/<CÓDIGO>`. Código de 6 caracteres del alfabeto `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`.
- Texto compartido: `¡Únete a mi locke «<SALA>» en Lockemon! Código: <CÓDIGO> https://lockemon.es/s/<CÓDIGO>`.
- Huella SHA-256 de release para assetlinks: `CC:9F:FD:61:79:4F:58:4E:3A:4F:27:15:12:37:F8:64:37:F3:C5:E5:2B:40:48:33:15:CE:10:45:56:6D:24:09`.
- Tocar el VPS (Caddy) requiere autorización explícita del usuario antes de recargar.
- Commits solo a nombre de daespasa.

## Review Focus

- Un enlace con el código en minúsculas o con espacios (`/s/Zx987q`, `/s/ZX987Q/`) debe unir igual. Prueba en la tarea 2.
- Un enlace abierto sin sesión debe unir después de la bienvenida, no perderse. Prueba en la tarea 2.
- Un enlace a un código inexistente muestra «Ese código de sala no existe.» y deja al usuario en Mis salas. Prueba en la tarea 2.
- Abrir el enlace con la app ya en una partida no debe cerrar el emulador sin guardar: el código espera a que salga del juego. Prueba en la tarea 2.
- El QR tiene que leerse en un móvil real a 30 cm, con un margen blanco de 4 módulos. Comprobación manual en la tarea 3.

---

### Task 1: Ventana INVITAR con QR y compartir

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/sala/InviteWindow.kt`, `app/src/main/java/dev/lockemon/share/Invite.kt`
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/java/dev/lockemon/ui/AppNav.kt` (`onShareCode` abre la ventana)
- Test: `app/src/test/java/dev/lockemon/share/InviteTest.kt`, `app/src/test/java/dev/lockemon/ui/sala/InviteWindowTest.kt`

**Interfaces:**
- Produces:
  - `fun inviteLink(code: String): String`
  - `fun inviteText(room: String, code: String): String`
  - `fun qrMatrix(text: String): BitMatrix` (zxing `QRCodeWriter`, corrección M, margen 4)
  - `@Composable fun InviteWindow(room: String, code: String, onShare: (String) -> Unit, onCopy: () -> Unit, onClose: () -> Unit)` — testTags `invite-qr`, `menu-share`, `menu-copy`.

- [ ] **Step 1: Write the failing tests:**
  - `inviteLink("ZX987Q") == "https://lockemon.es/s/ZX987Q"`.
  - `inviteText("PILOTO","ZX987Q")` es exactamente el de las restricciones.
  - Leer de vuelta `qrMatrix(link)` con `QRCodeReader` devuelve `link`.
  - `InviteWindowTest`: el click en `menu-share` llama a `onShare` con el texto, y existe `invite-qr`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*InviteTest*' --tests '*InviteWindowTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - `InviteWindow` es un `GbaWindow` con el código en grande, el QR pintado en un `Canvas` (módulos de tinta #383838 sobre blanco, tamaño entero de módulo) y un `MenuWindow` con ENVIAR, COPIAR y CERRAR.
  - `onShare` lanza `Intent.createChooser(Intent(ACTION_SEND).setType("text/plain").putExtra(EXTRA_TEXT, …), "Invitar a <SALA>")`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): invitar a la sala con QR y menú de compartir`.

### Task 2: Abrir el enlace y unirse

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/lockemon/MainActivity.kt`, `app/src/main/java/dev/lockemon/ui/AppNav.kt`
- Create: `app/src/main/java/dev/lockemon/share/InviteLink.kt`
- Test: `app/src/test/java/dev/lockemon/share/InviteLinkTest.kt`, `app/src/test/java/dev/lockemon/ui/AppNavTest.kt`

**Interfaces:**
- Produces:
  - `fun codeFromLink(uri: Uri?): String?` — acepta `https://lockemon.es/s/<código>`, con o sin barra final y en mayúsculas o minúsculas. Devuelve el código en mayúsculas o null.
  - `MainActivity` guarda el código en un `MutableStateFlow<String?>` (`pendingInvite`) en `onCreate` y en `onNewIntent`. AppNav lo consume.

- [ ] **Step 1: Write the failing tests:**
  - `codeFromLink` con `https://lockemon.es/s/Zx987q/` → `"ZX987Q"`; `https://lockemon.es/x/ZX987Q` → null; `https://evil.es/s/ZX987Q` → null; un código de 5 caracteres → null.
  - En `AppNavTest`, con un `pb` falso:
    - `inviteJoinsWhenLoggedIn`: hay sesión y una invitación pendiente → se llama a `join("ZX987Q")` y se abre la sala.
    - `inviteWaitsForWelcome`: sin sesión, la invitación se mantiene y tras el login se une.
    - `inviteUnknownCode`: `join` da 404 → texto «Ese código de sala no existe.».
    - `inviteWaitsForGameExit`: con `playing != null`, no se une hasta que `playing == null`.
- [ ] **Step 2: Run** `--tests '*InviteLinkTest*' --tests '*AppNavTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Manifest:** `<intent-filter android:autoVerify="true">` con VIEW, DEFAULT, BROWSABLE, `https` y host `lockemon.es`, `pathPrefix="/s/"`. `launchMode="singleTask"` para recibir `onNewIntent`.
  - **AppNav:** un `LaunchedEffect(session, playing, invite)` que se une cuando hay sesión y no se está jugando, y luego limpia la invitación.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): abrir enlaces de invitación y unirse a la sala`.

### Task 3: Escanear QR, web de respaldo y prueba en el móvil

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/sala/SalaPickerScreen.kt`, `gradle/libs.versions.toml`, `app/build.gradle.kts`
- Create: `deploy/web/assetlinks.json`, `deploy/web/invitacion.html`, `deploy/caddy/lockemon.caddy` (copia versionada del sitio del VPS)
- Test: `app/src/test/java/dev/lockemon/ui/sala/SalaPickerScreenTest.kt`

- [ ] **Step 1: Write the failing test** `scanOptionWhenAvailable`: con `scannerAvailable = true`, «Unirse con un código» muestra `menu-scan`; con false no lo muestra.
- [ ] **Step 2: Run** `--tests '*SalaPickerScreenTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - `GmsBarcodeScanning.getClient(context, options QR).startScan()`, y con el resultado `codeFromLink(Uri.parse(raw))` o el texto bruto si es un código válido.
  - `scannerAvailable` sale de `GoogleApiAvailability.isGooglePlayServicesAvailable == SUCCESS`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Web.** Escribe `assetlinks.json` (relación `delegate_permission/common.handle_all_urls`, paquete `dev.lockemon`, huella de las restricciones) y `invitacion.html`. Es una página GBA sencilla: el código en grande, «Abre Lockemon y únete con este código» y «Si no tienes la app, pídele el APK a quien te invitó».
  - En `lockemon.caddy` añade, dentro de `lockemon.es`:
    - `handle /.well-known/assetlinks.json` con `header Content-Type application/json` y `file_server` desde `/srv/lockemon-web`;
    - `handle_path /s/*` que sirva `invitacion.html`;
    - montar `deploy/web` en el Caddy común exige añadir el volumen en `/opt/proxy`.
  - **Pide autorización al usuario antes de tocar el VPS.** Con autorización:
    - copia `deploy/web` a `/opt/proxy/web/lockemon`;
    - añade el volumen de solo lectura en el compose del proxy;
    - recarga Caddy;
    - comprueba desde el VPS `curl -s https://lockemon.es/.well-known/assetlinks.json` y `curl -sI https://lockemon.es/s/ZX987Q` (200).
- [ ] **Step 6:** En el CPH2797 con el release:
  - `adb shell pm verify-app-links --re-verify dev.lockemon` y `adb shell pm get-app-links dev.lockemon` → `lockemon.es: verified`;
  - abre `https://lockemon.es/s/<código de PILOTO>` con `adb shell am start -a android.intent.action.VIEW -d …` y comprueba que entra en la sala;
  - escanea el QR de la ventana INVITAR con otro móvil o con la cámara.
- [ ] **Step 7: Commit** `feat: escanear QR de invitación y web de respaldo con App Links` y actualiza `docs/RELEVO.md`.
