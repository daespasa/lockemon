# Hoja de ruta post-0.2.6 — Plan maestro para Codex

**Fecha:** 2026-12-10

**Base de partida:** rama `main` en versión `0.2.6` (`versionCode` 9), migraciones del servidor aplicadas hasta `m015_economy.js`.

**Documentos de referencia obligatorios:** [`AGENTS.md`](../../../AGENTS.md), [`docs/RELEVO.md`](../../RELEVO.md), [`DESIGN.md`](../../../DESIGN.md), [`docs/superpowers/specs/2026-12-01-lockemon-design.md`](../specs/2026-12-01-lockemon-design.md) y [`docs/superpowers/plans/2026-12-02-notificaciones-push.md`](2026-12-02-notificaciones-push.md).

---

## Cómo debe trabajar Codex en este plan

1. **Al empezar cada entrega:**
   - Ejecuta `git status -sb`, `git worktree list` y `git log -3 --oneline`.
   - Parte desde `main` actualizado y crea **una rama nueva por entrega** (p. ej. `feat/continuidad-y-gestion-sala`), nunca trabajes directamente en `main`.
   - Lee primero los archivos implicados y los contratos vigentes en `docs/RELEVO.md`.
2. **TDD y alcance acotado:**
   - Escribe primero la prueba que falla en `:core-gen3:test`, `:app:testDebugUnitTest` o `server/tests` antes de implementar.
   - Respeta el diseño Ventanas Esmeralda (`ui/gba/`, contraste WCAG AA con `onSectionColor()`, objetivos táctiles ≥ 44 dp, `EmeraldFont`).
   - Respeta los antiobjetivos: jamás subir o incluir ROMs, no corromper partidas `.sav` (usar `AtomicFile`, `keepReadableBackup` y transacciones en servidor), no añadir servicios de pago.
3. **Numeración reservada de migraciones (no reutilizar ni saltar):**
   - `m016_push_tokens.js` → Entrega 2 (actualiza `9_push_tokens.js` del plan original de push, porque las migraciones `9` a `m015` ya están ocupadas).
   - `m017_event_reactions.js` → Entrega 3.
   - `m018_tournaments.js` → Entrega 4A.
4. **Seguridad y limpieza del entorno:**
   - **Prohibido** leer, mostrar o incluir en Git secretos o credenciales (`.env`, `~/.keystores/`, `app/google-services.json`, `fcm-service-account.json`, ROMs o `.sav` privados).
   - **Prohibido** desplegar en Contabo, publicar en GitHub o hacer `git push` sin autorización explícita del usuario.
   - Al terminar las pruebas, detén cualquier contenedor Docker de prueba, elimina recursos efímeros creados y ejecuta `./gradlew --stop` para no dejar daemons ni procesos huérfanos.
5. **Cierre de cada entrega:**
   - Ejecuta las suites completas afectadas y el lint.
   - Actualiza `docs/RELEVO.md` distinguiendo implementación, pruebas automáticas y comprobaciones manuales pendientes.
   - Para y presenta el resumen para revisión cruzada antes de fusionar o pasar a la entrega siguiente.

---

## Tabla de progreso

| # | Entrega | Rama sugerida | Migración | Estado |
| --- | --- | --- | --- | --- |
| 1 | Continuidad de partida y gestión de sala | `feat/continuidad-y-gestion-sala` | — | [x] Aprobada y publicada en 0.2.7 |
| 2 | Notificaciones push (FCM, tareas 1–3) | `feat/notificaciones-push` | `m016_push_tokens.js` | [x] Validada en móvil de prueba. Puente activo en Contabo y publicado en 0.2.7 |
| 3 | Reacciones rápidas en el Diario | `feat/diario-reacciones` | `m017_event_reactions.js` | [x] Publicada en 0.2.7. Revisión cruzada y prueba manual pendientes |
| 4A | Torneos V1 (cuadro, copiar a Showdown y duelos) | `feat/torneos-showdown` | `m018_tournaments.js` | [x] Implementada y API desplegada en Contabo |
| 4B | Torneos V2 (Showdown propio + combate nativo) | `feat/torneos-showdown` | — | [x] Combate y espectador nativos con motor privado en Contabo |
| 5 | Ediciones principales de Pokémon para GBA | `feat/gen3-mas-juegos` | `m019_gen3_games.js` | [ ] Publicada en 0.2.7. Falta jugar y restaurar copias reales en dispositivo |
| 6 | Calidad de vida del emulador (controles y SAF opcional) | `feat/emulador-qol` | — | [ ] Pendiente |
| 7 | Verificación completa en servidor, lint a 0 y sesión segura | `chore/endurecimiento-y-lint` | — | [ ] Pendiente |

---

## Entrega 1 — Continuidad de partida y gestión de sala

**Objetivo:** evitar pérdidas de partida al cambiar de móvil o reinstalar y cubrir las acciones básicas de administración/salida de sala que hoy obligan a tocar PocketBase a mano.

### 1A. Restaurar `.sav` desde la nube
- [x] **Servidor (`server/pb_hooks/snapshots.pb.js`):**
  - Añadir `GET /api/lockemon/rooms/{id}/backup` autenticado (`$apis.requireAuth()`).
  - Comprobar que el solicitante es miembro de la sala `id` y buscar su última snapshot en `snapshots` (`-@rowid`, límite 1) que tenga fichero `.sav` legible (`readEmeraldProgress` / `progress_verified`).
  - Devolver `404` si no hay respaldo; si existe, devolver metadatos o binario del `.sav` junto con `saveIndex` y `created` (decidir entre endpoint binario con cabeceras `X-Lockemon-Save-Index` o JSON de metadatos + descarga autenticada de archivo; documentarlo en `docs/RELEVO.md`).
  - Añadir prueba en `server/tests/test_api.py` verificando que **solo el dueño** del miembro puede descargar su `.sav` (otro miembro o no miembro recibe `403`/`404`).
- [x] **Android (`PocketBaseClient.kt`, `EmulatorScreen.kt`, `AppNav.kt`, `PartidaScreen.kt`):**
  - Añadir método en `PocketBaseClient` para consultar/descargar el último respaldo de la sala.
  - Cuando el jugador no tenga `.sav` local para esa sala pero el servidor sí tenga snapshot previa (o al recibir conflicto `409` en `UploadConflict`), ofrecer acción explícita `RESTAURAR ÚLTIMO GUARDADO` que valide la integridad Gen 3 (`SaveFile.parse`), guarde copia previa vía `keepReadableBackup` y escriba el `.sav` con `AtomicFile` antes de abrir el emulador.
  - Pruebas unitarias/Compose en `app/src/test/` simulando restauración válida, rechazo de `.sav` corrupto y diálogo tras `409`.

### 1B. Gestión de miembros y salida de sala
- [x] **Servidor (`server/pb_hooks/rooms.pb.js` y `server/pb_hooks/lib/members.js`):**
  - `POST /api/lockemon/rooms/{id}/members/{memberId}/reset-baseline`: solo admin de la sala; marca `reset_baseline = true` en `members` cuando el miembro pertenece a esa sala (hasta hoy el mensaje de conflicto 409 pedía hablar con el admin, pero solo el superusuario podía activarlo).
  - `POST /api/lockemon/rooms/{id}/admins`: solo propietario (`room.owner`) o admin según regla elegida (mantener propietario para quitar admins y evitar auto-bloqueos); añade o quita un miembro en `room.admins`, impidiendo dejar la sala sin ningún admin (`400`/`409`).
  - `POST /api/lockemon/rooms/{id}/kick`: solo admin; impide expulsar al propietario (`room.owner`); si el expulsado era admin, lo retira de `room.admins` y elimina su membresía (o la marca inactiva según reglas de integridad de historial existentes; verificar impacto en `events` y `locke_history` antes de borrar).
  - `POST /api/lockemon/rooms/{id}/leave`: miembro autenticado sale voluntariamente de la sala; si es el único admin y quedan otros miembros, exigir transferir antes o devolver `409` con mensaje claro; en salas `solo`, permitir cerrar o abandonar limpiamente.
  - Pruebas en `server/tests/test_api.py` para permisos, idempotencia, prohibición de dejar sala sin admin y rechazo de expulsión al propietario.
- [x] **Android (`AdminScreen.kt`, `AppNav.kt`, `RoomRepository.kt`, `PocketBaseClient.kt`):**
  - En `AdminScreen.kt`, convertir la lista de miembros en acciones completas por entrenador (o diálogo de gestión de miembro): **Dar recompensa**, **Reiniciar base de guardado**, **Nombrar/Quitar admin** (cuando corresponda) y **Expulsar** con diálogo de confirmación explícita.
  - Añadir `SALIR DE LA SALA` con confirmación en las opciones/menú de sala (fuera de `Admin` para que cualquier miembro pueda salir) y refresco de `Mis salas`.

### 1C. Recuperación de contraseña en login
- [x] **Android (`app/src/main/java/dev/lockemon/ui/welcome/WelcomeScreen.kt`, `PocketBaseClient.kt`):**
  - En `CredentialsWindow`, añadir opción discreta `¿OLVIDASTE LA CLAVE?` en modo iniciar sesión.
  - Llamar a `POST /api/collections/users/request-password-reset`.
  - Si PocketBase devuelve éxito, mostrar confirmación neutra (sin revelar si el correo existe); si falla por falta de SMTP o red, mostrar mensaje claro sin romper el flujo.
  - **Nota externa:** el envío real de correos depende de configurar SMTP en el panel de PocketBase del VPS (fuera del alcance del código de esta entrega).

---

## Entrega 2 — Notificaciones push (FCM, tareas 1–3)

**Objetivo:** avisar en segundo plano o con la app cerrada de capturas, bajas, medallas, entradas a sala, fin de locke y recompensas pendientes.

- **Plan detallado ya existente:** seguir [`docs/superpowers/plans/2026-12-02-notificaciones-push.md`](2026-12-02-notificaciones-push.md) con **dos actualizaciones obligatorias**:
  1. **Nombre de migración:** usar `server/pb_migrations/m016_push_tokens.js` en lugar de `9_push_tokens.js` (la migración 9 ya es `9_caught_locations.js`).
  2. **Hooks y reglas:** mantener el timeout máximo de 2 s y captura total de errores en `lib/push.js` para no degradar `snapshots.pb.js` ni `edits.pb.js` cuando el servicio `push` no esté levantado.
- **Alcance ejecutable por Codex ahora (Tareas 1, 2 y 3):**
  - Tarea 1: `m016_push_tokens.js`, `server/pb_hooks/push.pb.js`, `server/pb_hooks/lib/push.js` y tests en `server/tests/test_api.py`.
  - Tarea 2: servicio interno `server/push/` (Python stdlib `http.server` + `google-auth` + `requests`), `server/push/test_app.py`, actualización de `deploy/docker-compose.yml`, `deploy/docker-compose.servidor.yml` y `deploy/README.md`.
  - Tarea 3: `PushService.kt`, `PushTokens.kt`, integración condicional en `app/build.gradle.kts` para que **compile y pasen todos los tests sin `app/google-services.json`**, `GameOptions.notifications` en `Preferences.kt` y `OptionsScreen.kt`, permiso en Android 13+ y apertura directa de sala desde el intent `room` en `MainActivity.kt` / `AppNav.kt`.
- **Bloqueo externo (Tarea 4 — NO ejecutar sin el usuario):** crear el proyecto en Firebase y colocar `app/google-services.json` + `/opt/apps/lockemon/deploy/fcm-service-account.json`. Dejar anotado en `docs/RELEVO.md` exactamente qué archivos debe aportar el usuario cuando quiera activarlo en producción.

---

## Entrega 3 — Vida social en el Diario (reacciones rápidas)

**Objetivo:** dar interacción inmediata en el feed del Diario ante bajas, medallas y capturas sin montar un chat libre complejo de moderar.

- **Servidor:**
  - Migración `server/pb_migrations/m017_event_reactions.js`: colección `event_reactions` con `event` (relación con `events`, cascade delete), `room` (relación con `rooms`), `user` (relación con `users`), `kind` (`f`, `cheer`, `fire`, `wow`), índice único `(event, user, kind)`, reglas de lectura limitadas a miembros de la sala (`room.members_via_room.user ?= @request.auth.id` o patrón equivalente usado en `m011_security_boundaries.js`).
  - Endpoint `POST /api/lockemon/events/{id}/react` con toggle idempotente y validación de membresía en la sala + rate limit razonable.
  - Pruebas en `server/tests/test_api.py` (miembro alterna reacción, recuento agregado, no miembro recibe `403`).
- **Android:**
  - Añadir reacciones al modelo de `RoomRepository.kt` y suscripción SSE sobre `event_reactions` filtrada por sala.
  - En `DiarioScreen.kt`, fila compacta de reacciones bajo eventos de `HOY EN EL GRUPO` / historial con chips accesibles (`≥ 44 dp` de área táctil, `stateDescription` para TalkBack y contraste AA).

---

## Entrega 4 — Combates y Torneos (Fase 5)

Se divide en dos subentregas independientes para validar el flujo de juego entre amigos antes de levantar infraestructura de Showdown.

### Entrega 4A — Torneos V1 (cuadro en sala, copiar equipo y duelos)
- **Servidor:**
  - Migración `server/pb_migrations/m018_tournaments.js`: colecciones `tournaments` (`room`, `name`, `format` p. ej. `libre|level_cap|no_legendaries`, `status` `open|playing|finished`, `size`, `winner`, `created_by`) y `tournament_matches` (`tournament`, `round`, `slot`, `player_a`, `player_b`, `winner`, `reported_by`, `status` `pending|reported|confirmed`).
  - Hooks `server/pb_hooks/tournaments.pb.js` + `server/pb_hooks/lib/tournaments.js`: crear torneo (admin), inscribirse/salirse mientras esté `open`, sortear cuadro eliminatorio (admin, incluyendo `bye` si no es potencia de 2), reportar y confirmar resultado (ambos jugadores o admin), avanzar automáticamente al ganador de ronda, otorgar `rules.coins.duel` por victoria confirmada (idempotente mediante recibos de economía o marca en el match) y crear eventos `duel_win` / `tournament_end`.
  - Pruebas en `server/tests/test_api.py` cubriendo torneo completo de 3 y 4 jugadores, empates/byes, confirmación cruzada y reparto de monedas sin duplicados.
- **Android:**
  - Activar `Section.TORNEOS` en `app/src/main/java/dev/lockemon/ui/gba/SectionTabs.kt` usando `Ink.torneos` (o su variante saturada de carpeta con `onSectionColor()` verificado para AA) e icono apropiado de `ItemSprite` (`vs-seeker` o equivalente disponible en assets; verificar existencia antes en `app/src/main/assets/gamedata/`).
  - Verificar en prueba de UI que **5 pestañas** (`DIARIO`, `PARTIDA`, `PREMIOS`, `TORNEOS`, `ADMIN`) caben sin truncado ilegible a `360 dp`.
  - Crear `app/src/main/java/dev/lockemon/ui/torneos/TournamentsScreen.kt` (y repositorio correspondiente): listado de torneos, inscripción, cuadro por rondas, confirmación de duelo y botón rápido `COPIAR EQUIPO SHOWDOWN` reutilizando `ShowdownExport.team(save.party, data)`.

### Entrega 4B — Torneos V2 (servidor Showdown propio + cliente de combate nativo)

La implementación de 4A y 4B se hizo en una sola rama. Para el combate nativo,
Android usa la API HTTPS de PocketBase y el estado del duelo persiste en la
base. PocketBase verifica al jugador antes de pedir la simulación al motor en
una red Docker interna. La pantalla nativa usa los sprites frontales y shiny
empaquetados. El WebSocket de Showdown está disponible en loopback para
diagnóstico. Las tareas de WebSocket público y cliente directo descritas abajo
corresponden al diseño inicial.
- **Infraestructura (`deploy/`):**
  - Añadir servicio `showdown` en `deploy/docker-compose.yml` y `deploy/docker-compose.servidor.yml` con imagen fijada por versión/digest y formato Gen 3 dinámico por torneo/reglas.
  - Exponer WebSocket seguro en `deploy/caddy/lockemon.caddy` (p. ej. `battle.lockemon.es` o ruta dedicada bajo `api.lockemon.es`) y mecanismo autenticado de retorno de resultado Showdown → PocketBase con secreto compartido en `.env`.
- **Android (`app/src/main/java/dev/lockemon/battle/`):**
  - Cliente WebSocket nativo del protocolo de texto de Pokémon Showdown.
  - Pantalla de combate y espectador en Compose usando los sprites locales empaquetados en `gamedata` (frontal/trasero/shiny) y controles accesibles para elegir movimiento/cambio, sin WebView.

---

## Entrega 5 — Ediciones principales de Pokémon para GBA

**Objetivo:** crear salas, jugar y sincronizar las ediciones oficiales de Rubí, Zafiro, Esmeralda, Rojo Fuego y Verde Hoja. El importador admite revisiones de cartucho registradas por No-Intro. La aceptación en dispositivo incluye arrancar, guardar, volver a abrir y restaurar al menos un juego por formato de SRAM.

Después de validar GBA, la siguiente ampliación es Nintendo DS. Boundless Black 2 será la única ROM hack admitida.

- **`core-gen3`:**
  - Extraer `GameProfile` en `SaveFile.kt`, `SaveReader.kt`, `SaveEditor.kt` y `PokemonCodec.kt` separando:
    - Esmeralda (`BPES`, `BPEE`): `SaveBlock1` / `SaveBlock2`, flags de medallas `0x867`, `FLAG_SYS_GAME_CLEAR = 0x864`, offset Guardería `0x3030`.
    - Rubí / Zafiro (`AXV` / `AXP`): SRAM con tamaños propios y sin cifrado de mochila ni dinero.
    - Rojo Fuego / Verde Hoja (`BPRS`, `BPRE`, `BPGS`, `BPGE`): tamaños propios de `SaveBlock1`/`SaveBlock2` (verificar contra `pret/pokefirered` `save.h`/`global.h`), offsets de medallas, Salón de la Fama, mochila por bolsillo y Guardería.
  - Añadir tests JVM cubriendo parsing/escritura de ambos perfiles y exportación Showdown.
- **Servidor (`server/pb_hooks/lib/`):**
  - Generalizar `emerald_progress.js` a `gen3_progress.js` y despachar según `room.game` (`BPES`, `BPEE`, `BPRS`, `BPRE`, `BPGS`, `BPGE`) en `snapshot_progress.js` y `rooms.pb.js`.
- **Assets, Randomizer y UI:**
  - Ampliar `tools/assets/build_assets.py` (tablas por versión de juego, localizaciones y mapa `kanto.webp` para FRLG).
  - Actualizar `RomImporter.kt`, `ZxSettings.kt` (hashes SHA-1 oficiales verificados de cada edición soportada) y `ReglamentoScreen.kt` (selector de juego y topes de nivel por región: Hoenn `[15,19,24,29,31,33,42,46]`, Kanto `[14,21,24,29,43,43,47,50]`).
  - **Dependencia local del usuario:** las pruebas opt-in con ROM/SAV reales de `BPEE`/`BPRS`/`BPRE` quedan condicionadas a variables de entorno locales (`LOCKEMON_TEST_SAVE`, `LOCKEMON_TEST_ROM_*`), nunca dentro de Git.

---

## Entrega 6 — Calidad de vida del emulador (y SAF externo opcional)

- **Controles táctiles configurables (`Preferences.kt`, `OptionsScreen.kt`, `ConsoleShell.kt`):**
  - Añadir en `GameOptions` opacidad de controles, desplazamiento vertical/separación del pad y opción opcional para mantener audio a `2×`.
  - Mantener accesibilidad (áreas táctiles y `contentDescription`) y persistencia en `OptionsStore`.
- **Modo emulador externo con SAF (solo si el usuario lo quiere activar en esta fase):**
  - Permitir asociar carpeta/fichero `.sav` mediante `ActivityResultContracts.OpenDocumentTree` en `ExternalEmulators.kt` / `AppNav.kt` para leer progreso al volver a primer plano o al pulsar `SINCRONIZAR`, y aplicar `pending_edits` únicamente cuando el usuario confirme que el emulador externo está cerrado (con copia previa `.sav.prev`).

---

## Entrega 7 — Verificación completa en servidor, lint a 0 y sesión segura

- **Antitrampas en servidor (`server/pb_hooks/lib/gen3_progress.js` + `snapshots.pb.js`):**
  - Leer también el equipo (y si es viable por tamaño/tiempo en JSVM, cajas/bajas y `caught_locations`) directamente desde el `.sav` verificado para no depender de lo que envíe el cliente en el JSON `summary`.
  - Medir latencia en pruebas antes y después para no superar los objetivos de subida fluida.
- **Lint Android a 0 errores (`:app:lintRelease`):**
  - Corregir el `RestrictedApi` en `app/src/main/java/dev/lockemon/MainActivity.kt` y los 6 falsos positivos/avisos `ProduceStateDoesNotAssignValue` en `Sprites.kt`, `AppNav.kt`, `EconomyPanel.kt`, `CreditsScreen.kt`, `EmulatorPicker.kt` y `HoennMap.kt` (o justificar/migrar al patrón `LaunchedEffect` + `remember` limpio).
  - Dejar `:app:lintRelease` sin errores nuevos ni preexistentes.
- **Sustituir APIs deprecadas de sesión (`app/src/main/java/dev/lockemon/data/AuthRepository.kt`):**
  - Reemplazar `EncryptedSharedPreferences` y `MasterKey` por cifrado explícito con Android Keystore + DataStore (o Google Tink AEAD), migrando automáticamente los tokens ya guardados en el dispositivo sin cerrar sesión al actualizar.
- **Checklist manual final en dispositivo físico (dos móviles o móvil + emulador):**
  - Prueba completa de sala randomizada entre dos jugadores.
  - Compra en tienda + tirada de ruleta → `save_apply` dentro del emulador mGBA.
  - Ganar primera medalla y confirmar evento/notificación en el otro jugador en tiempo real.

---

## Comandos de verificación estándar para Codex

### Android y núcleo Gen 3
```bash
./gradlew :core-gen3:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
./gradlew --stop
```
*(Si se modifica algo en `tools/assets/`, ejecutar también `python3 tools/assets/build_assets.py --check --out app/src/main/assets/gamedata`.)*

### Servidor PocketBase (instancia efímera aislada en Docker)
1. Nunca ejecutes `server/tests` contra producción ni contra un contenedor que persista datos reales.
2. Monta tanto `server/pb_migrations` como `server/pb_hooks` (y `deploy/release` en lectura si ejecutas `test_beta.py`), habilita `trustedProxy` si pruebas cabeceras `X-Forwarded-For` y separa las pruebas `test_zz*` de límites de tasa del resto de la suite.
3. Ejecuta desde `LOCKEMON_API=http://127.0.0.1:<puerto>`:
   ```bash
   LOCKEMON_API=http://127.0.0.1:<puerto> python3 -m unittest server/tests/test_api.py server/tests/test_legal.py
   ```
4. Recuerda que el Python del sistema es `3.10` (no uses `hashlib.file_digest` en scripts propios) y **elimina los contenedores y directorios temporales al terminar**.

### Web (solo si alguna entrega toca `web/`)
```bash
PATH="$HOME/.local/opt/node-v24.13.1/bin:$PATH" npm --prefix web run build
PATH="$HOME/.local/opt/node-v24.13.1/bin:$PATH" npm --prefix web test
```
*(Ajustar la subcarpeta exacta de `node-v24*` disponible en `~/.local/opt/`.)*
