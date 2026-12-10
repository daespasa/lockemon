# Notificaciones push Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que cada miembro reciba en el móvil los avisos de su sala (capturas, bajas, medallas, final y nuevos miembros) y sus recompensas, con la app cerrada.

**Architecture:** La app registra su token de Firebase Cloud Messaging en una colección `push_tokens`. Un hook de PocketBase, al crearse un evento o una recompensa, llama a un servicio interno `push` (Python, en el mismo Compose), que envía por FCM HTTP v1. Al tocar el aviso se abre la sala.

**Tech Stack:** Firebase Messaging (Android), PocketBase hooks (JSVM), Python 3.12 + `google-auth` + `requests`, Docker Compose.

**Spec:** `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md` (sección 6).

## Global Constraints

- **Firebase:** el proyecto lo crea el usuario. Hacen falta `app/google-services.json` (fuera de Git, en `.gitignore`) y la cuenta de servicio en el VPS (`/opt/apps/lockemon/deploy/fcm-service-account.json`, permisos 600, fuera de Git).
- **Servicio `push`:** sin puertos publicados, en la red interna del Compose, con el secreto compartido `PUSH_SECRET` en `deploy/.env`.
- **Destinatarios:** nunca se avisa a quien provoca el evento.
- **Textos de los avisos** (título = nombre de la sala, cuerpo):
  - `capture`: «<JUGADOR> capturó a <Especie>»
  - `death`: «<JUGADOR> perdió a <Especie>»
  - `badge`: «<JUGADOR> ganó una medalla (<n>/8)»
  - `life_lost`: «<JUGADOR> perdió una vida»
  - `eliminated`: «<JUGADOR> ha sido eliminado»
  - `hall_of_fame`: «¡<JUGADOR> entró en el Salón de la Fama!»
  - `locke_end`: «El locke ha terminado»
  - `joined`: «<JUGADOR> se unió a la sala»
  - recompensa: «Tienes una recompensa: <nombre>. Entra al juego para recibirla.»
- **Despliegue:** desplegar en el VPS requiere autorización explícita del usuario.

## Review Focus

- Un token caducado (`UNREGISTERED`, 404) se borra y no rompe el resto de envíos. Prueba en la tarea 2.
- Si el servicio `push` está caído o tarda, crear el evento (y la subida de la snapshot que lo genera) no puede fallar ni esperar más de 2 s. Prueba en la tarea 1.
- Un usuario con varios móviles recibe el aviso en todos, y el mismo token no se registra dos veces. Prueba en la tarea 1.
- Al cerrar sesión, ese móvil deja de recibir avisos de esa cuenta. Prueba en la tarea 3.
- Con «AVISOS: NO» en OPCIONES no llega nada, y al volver a SÍ se reactiva. Prueba en la tarea 3.

---

### Task 1: Colección de tokens y hook de avisos

**Files:**
- Create: `server/pb_migrations/m016_push_tokens.js`, `server/pb_hooks/push.pb.js`, `server/pb_hooks/lib/push.js`
- Test: `server/tests/test_api.py`

**Interfaces:**
- Produces:
  - **Colección `push_tokens`:** `user` (relación con `users`, obligatoria), `token` (texto, único, máximo 4096 caracteres).
  - **Reglas:** crear solo con `@request.auth.id = user`; leer, ver y borrar solo el dueño; sin actualizar.
  - **`lib/push.js`:**
    - `recipients(app, roomId, exceptUserId) -> string[]` devuelve los tokens de los miembros de la sala, salvo los de `exceptUserId`;
    - `message(app, event) -> {title, body, room}` construye los textos de las restricciones;
    - `send(tokens, msg)` hace `$http.send` POST a `http://push:8080/send` con la cabecera `X-Push-Secret` y `timeout: 2`, y captura y registra cualquier error sin relanzarlo.
  - **Hooks:** `onRecordAfterCreateSuccess` en `events` y en `pending_edits` (este solo al dueño del miembro).

- [x] **Step 1: Write the failing tests:**
  - `test_push_token_owner_only`: A crea su token; B no puede leerlo ni crear uno con `user = A`.
  - `test_push_token_unique`: crear el mismo token dos veces da 400.
  - `test_event_creation_survives_push_down`: sin servicio `push` en la instancia de pruebas, subir una snapshot que genera una captura responde 200 en menos de 3 s.
- [x] **Step 2: Run** con la instancia local (`deploy/README.md`): `LOCKEMON_API=http://localhost:8090 python3 -m unittest discover -s server/tests` → FAIL.
- [x] **Step 3: Implement** la migración y los hooks. En el hook se llama a `e.next()` primero; los avisos se encolan después y el cron los envía fuera de la petición.
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat(server): tokens de avisos y hook que los envía`.

### Task 2: Servicio `push`

**Files:**
- Create: `server/push/app.py`, `server/push/Dockerfile`, `server/push/requirements.txt` (dependencias fijadas con hashes), `server/push/test_app.py`
- Modify: `deploy/docker-compose.servidor.yml`, `deploy/docker-compose.yml` (servicio `push`, perfil opcional `push`, mismo `env_file`, volumen de solo lectura con la cuenta de servicio, sin puertos), `deploy/README.md`

**Interfaces:**
- Produces:
  - **`POST /send`** con `{"tokens": [...], "title": "...", "body": "...", "room": "<id>", "recipient": "<usuario>"}` y la cabecera `X-Push-Secret`.
  - **Respuesta:** `{"sent": n, "invalid": [tokens]}`.
  - **Mensaje FCM:** `data{room, recipient, title, body}`. Android comprueba la cuenta activa y el ajuste AVISOS antes de publicar en `room_activity`.
  - **Tokens inválidos:** los que FCM devuelve con 404/`UNREGISTERED` los borra el servicio en PocketBase con el superusuario (`PB_ADMIN_EMAIL`/`PB_ADMIN_PASSWORD` del mismo `.env`).

- [x] **Step 1: Write the failing tests** (`unittest` con `requests` simulado):
  - un secreto incorrecto da 401;
  - con dos tokens y FCM respondiendo 200 y 404, la respuesta es `sent == 1` e `invalid == [token2]`, y se pide a PocketBase borrar `token2`;
  - el cuerpo enviado a FCM lleva la cuenta destinataria y los datos del aviso sin el campo `notification`.
- [x] **Step 2: Run** `python3 -m unittest server/push/test_app.py` → FAIL.
- [x] **Step 3: Implement** con `http.server` de la stdlib (sin framework). El token OAuth se pide con `google.oauth2.service_account.Credentials` (scope `https://www.googleapis.com/auth/firebase.messaging`) y se reutiliza hasta que caduca. El envío va a `https://fcm.googleapis.com/v1/projects/<project_id>/messages:send`.
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat(server): servicio push con FCM`.

### Task 3: La app recibe avisos

**Files:**
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts` y `app/build.gradle.kts` (plugin `com.google.gms.google-services`, `firebase-messaging`), `.gitignore` (`app/google-services.json`), `app/src/main/AndroidManifest.xml` (servicio, permiso `POST_NOTIFICATIONS`)
- Create: `app/src/main/java/dev/lockemon/push/PushService.kt` (`FirebaseMessagingService`), `app/src/main/java/dev/lockemon/push/PushTokens.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/AppNav.kt` (registrar al iniciar sesión, borrar al cerrar, pedir permiso al entrar en una sala, abrir la sala del intent), `app/src/main/java/dev/lockemon/ui/ajustes/OptionsScreen.kt` (AVISOS)
- Test: `app/src/test/java/dev/lockemon/push/PushTokensTest.kt`, `app/src/test/java/dev/lockemon/ui/AppNavTest.kt`

**Interfaces:**
- Produces:
  - `class PushTokens(pb: PocketBaseClient)` con `suspend fun register(userId: String, token: String)` (crea, y si ya existe, 400 por único, lo ignora) y `suspend fun unregister(token: String)` (busca por token y borra);
  - `GameOptions.notifications: Boolean = true`;
  - el intent del aviso lleva el extra `room`.

- [x] **Step 1: Write the failing tests:**
  - `PushTokensTest` con `pb` falso: `register` dos veces no lanza; `unregister` borra el registro con ese token.
  - `AppNavTest`:
    - `logoutUnregistersToken`: cerrar sesión llama a `unregister`;
    - `notificationsOffUnregisters`: AVISOS en NO llama a `unregister`, y al volver a SÍ, a `register`;
    - `notificationIntentOpensRoom`: arrancar con el extra `room` abre esa sala.
- [x] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*PushTokensTest*' --tests '*AppNavTest*'` → FAIL.
- [x] **Step 3: Implement.**
  - El canal `room_activity` («Actividad de la sala») se crea en `Application`/`MainActivity`.
  - El icono pequeño es `ic_launcher_monochrome`.
  - `onNewToken` registra si hay sesión.
  - El permiso se pide la primera vez que se abre una sala en Android 13 o superior, tras un `TextBox`: «¿Quieres enterarte cuando tus amigos capturen, caigan o ganen medallas?».
  - **Sin `google-services.json`, el build debe seguir funcionando:** aplica el plugin solo si el archivo existe y deja el registro de tokens en no-op.
- [x] **Step 4: Run** → PASS.
- [x] **Step 5: Commit** `feat(app): avisos push de la sala`.

### Task 4: Firebase, despliegue y prueba real · bloqueada por los ficheros de Firebase

- [ ] **Step 1: El usuario** crea el proyecto en Firebase:
  - añade la app Android `dev.lockemon` con la huella SHA-256 de release;
  - descarga `google-services.json` y lo deja en `app/`;
  - crea una clave de cuenta de servicio y la deja en el equipo para copiarla al VPS.
  - Hasta entonces esta tarea queda bloqueada y se anota en el relevo.
- [ ] **Step 2:** Con autorización explícita del usuario:
  - copia `server/` y `deploy/` al VPS, la cuenta de servicio con permisos 600 y `PUSH_SECRET` en `.env`;
  - ejecuta `docker compose -f docker-compose.servidor.yml --profile push up -d --build`;
  - comprueba con `docker compose ps` que `push` está healthy y que la migración 16 se aplicó.
- [ ] **Step 3:** En el CPH2797 con el release, y con una segunda cuenta en el emulador de Android o en otro móvil:
  - la segunda cuenta da una recompensa → llega el aviso al CPH2797 con la app cerrada;
  - al tocarlo se abre la sala;
  - una captura en la otra cuenta → aviso en el CPH2797.
- [ ] **Step 4:** Actualiza `docs/RELEVO.md` y `deploy/README.md`. Commit `docs: avisos push desplegados`.
