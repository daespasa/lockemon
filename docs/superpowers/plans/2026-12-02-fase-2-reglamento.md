# Reglamento y final del locke: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cada sala tiene un reglamento (de serie o ajustado en opciones avanzadas), el locke termina con ganador y clasificación, y cada jugador recibe una entrada de historial.

**Architecture:** El reglamento es un JSON resuelto en `rooms.rules`, validado y completado en el servidor por `lib/rules.js`. El hook de partidas aplica vidas, eliminación y Salón de la Fama, y `lib/ending.js` cierra el locke (clasificación, eventos, historial), tanto desde el hook como desde el cierre del admin. La app elige reglamento al crear la sala y muestra vidas, eliminados y ganador.

**Tech Stack:** Kotlin/JVM (`core-gen3`), PocketBase 0.40 con hooks JS y migraciones, Kotlin + Compose (app), pruebas con JUnit, Robolectric y `unittest` de Python.

**Spec:** `docs/superpowers/specs/2026-12-02-fase-2-reglamento-y-entrenador-design.md` (secciones 5.1, 5.2 y 6.1).

## Global Constraints

- Commits en español a nombre de daespasa, sin líneas de coautoría.
- Textos de la app en español con el tono de `BRAND.md`: jerga de lockes, frases cortas, botones con verbo y objeto. Pantallas con los componentes GBA de `app/.../ui/gba/` (ventanas, menú con cursor) como OPCIONES.
- `rooms`, `members`, `events` y `locke_history` solo los escriben los hooks (las reglas de colección siguen bloqueando la escritura del cliente).
- Un resumen sin `hallOfFame` (app antigua) se trata como `false`.
- Las pruebas del servidor se ejecutan contra la instancia local: `LOCKEMON_API=http://127.0.0.1:8090 python3 -m unittest discover -s server/tests`.

## Review Focus

1. Snapshot de «nueva base» (otra partida o `reset_baseline`) con `hallOfFame = true`: no declara ganador. Prueba en la Task 4.
2. Dos jugadores entran en el Salón de la Fama casi a la vez: gana solo el primero que procesa el servidor y el segundo no reabre ni cambia el resultado. Prueba en la Task 4.
3. Partidas que llegan con la sala ya terminada: se guardan, pero no generan `hall_of_fame`, `eliminated` ni cambian `result`. Prueba en la Task 4.
4. `overrides` con claves desconocidas o valores fuera de rango al crear la sala: 400 con el campo culpable, y la sala no se crea. Prueba en la Task 3.
5. Un no-admin intenta cerrar la sala o cambiar el reglamento: 403. Prueba en la Task 3.

---

### Task 1: Salón de la Fama en el resumen de la partida

**Files:**
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/Model.kt` (`SaveSummary`)
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/SaveReader.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/SaveReaderTest.kt`

**Interfaces:**
- Produces: `SaveSummary.hallOfFame: Boolean` (JSON `hallOfFame`, `@EncodeDefault`, por defecto `false`), leído del indicador `FLAG_SYS_GAME_CLEAR = 0x864` en `B1_FLAGS` (mismo cálculo de bit que las medallas).

- [ ] **Step 1: Escribe las pruebas que fallan**

`readsHallOfFameFlag`: con el bit `0x864` puesto en `b1[0x1270 + 0x864 / 8]`, `s.hallOfFame == true`. `hallOfFameFalseByDefault`: sin el bit, `false`. `oldSummaryJsonWithoutHallOfFameDecodes`: un JSON de `SaveSummary` sin la clave decodifica con `hallOfFame == false`.

- [ ] **Step 2: Ejecuta y comprueba que fallan**

Run: `./gradlew :core-gen3:test --tests '*SaveReaderTest*'` · Expected: FAIL (no existe `hallOfFame`).

- [ ] **Step 3: Añade el campo y la lectura**

Constante `FLAG_GAME_CLEAR = 0x864` en el objeto `Emerald`, junto a `FLAG_BADGE1`.

- [ ] **Step 4: Ejecuta y comprueba que pasan**

Run: `./gradlew :core-gen3:test` · Expected: todo en verde.

- [ ] **Step 5: Commit** `feat(core): leer la entrada en el Salón de la Fama`

### Task 2: Esquema y reglamentos de serie en el servidor

**Files:**
- Create: `server/pb_migrations/6_reglamento.js`
- Create: `server/pb_hooks/lib/rules.js`
- Test: `server/tests/test_api.py` (clase nueva `RulesTest`)

**Interfaces:**
- Produces (migración):
  - `rooms`: `rules` (json), `status` (text, `"playing"` o `"finished"`; vacío se trata como `"playing"`), `result` (json), `finished` (date), `group_lives` (number, vidas restantes del grupo o vacío).
  - `members`: `lives` (number, vidas restantes o vacío si no hay vidas por jugador), `eliminated` (bool), `hall_of_fame` (bool), `usage` (json: `{ "<species>": snapshots en el equipo }`).
  - Colección `locke_history`: `user` (relación a users), `room` (relación a rooms), `member` (relación a members), `place` (number), `winner` (bool), `badges`, `deaths`, `captures`, `play_seconds` (number), `team` (json: especies del equipo final), `usage` (json), `rules_preset` (text), `finished` (date). `listRule`/`viewRule`: `@request.auth.id != ""`. Sin reglas de escritura para el cliente.
- Produces (`lib/rules.js`): `PRESETS` y `resolveRules(input) -> rules` (lanza `BadRequestError("rules.<campo>: ...")`).

Forma del reglamento resuelto (versión 1):

```json
{
  "version": 1, "preset": "clasico",
  "lives": { "mode": "none", "count": 0 },
  "levelCap": { "mode": "leader", "level": 0 },
  "ending": "hall_of_fame",
  "afterBadge": "roulette", "eggEvery": 2, "randomMonEvery": 10, "noLegendaries": true,
  "coins": { "badge": 300, "capture": 20, "cleanStretch": 100, "duel": 150 },
  "shop": { "open": true, "items": [ { "item": "potion", "price": 300 }, { "item": "rare-candy", "price": 1200 }, { "item": "revive", "price": 1500 }, { "item": "mystery-egg", "price": 3000 } ] },
  "roulette": [ { "prize": "rare-candy", "weight": 2 }, { "prize": "mystery-egg", "weight": 1 }, { "prize": "revive", "weight": 2 }, { "prize": "coins-300", "weight": 2 }, { "prize": "lose-item", "weight": 1 }, { "prize": "random-pokemon", "weight": 1 }, { "prize": "nothing", "weight": 2 }, { "prize": "random-tm", "weight": 1 } ]
}
```

Diferencias de cada reglamento de serie sobre `clasico`:
- `tranquila`: `levelCap.mode = "free"`, peso de `lose-item` 0.
- `altomando`: `lives = { "mode": "player", "count": 3 }`, `shop.open = false`, pesos de `lose-item` 3 y `nothing` 3.

Validación de `overrides` (solo claves de primer nivel conocidas; objetos se fusionan clave a clave): `lives.mode` en `none|player|group`, `lives.count` 1–20 si el modo no es `none`; `levelCap.mode` en `free|leader|fixed`, `levelCap.level` 5–100 si es `fixed`; `ending` en `hall_of_fame|admin`; `afterBadge` en `roulette|egg|none`; `eggEvery` y `randomMonEvery` 1–50; montos de `coins` 0–100000; `shop.items[].price` 0–100000; `roulette` de 2 a 12 casillas con pesos 0–9 y al menos uno mayor que 0.

- [ ] **Step 1: Escribe las pruebas que fallan**

`test_room_default_rules`: crear sala sin `rules` devuelve una sala con `rules.preset == "clasico"`, `rules.ending == "hall_of_fame"` y `status` vacío o `"playing"`. `test_room_preset_altomando_gives_player_lives`: con `{"preset":"altomando"}`, el miembro creador tiene `lives == 3`. `test_room_group_lives`: con `overrides.lives = {"mode":"group","count":5}`, `rooms.group_lives == 5` y `members.lives` vacío.

- [ ] **Step 2: Ejecuta y comprueba que fallan**

Run: `LOCKEMON_API=http://127.0.0.1:8090 python3 -m unittest server.tests.test_api.RulesTest -v` (desde la raíz, o `discover` filtrando). Expected: FAIL.

- [ ] **Step 3: Implementa la migración y `resolveRules`**

`resolveRules({ preset, overrides })` copia en profundidad `PRESETS[preset || "clasico"]`, aplica `overrides` validando y devuelve el resultado con `version: 1`. Preset desconocido: `BadRequestError("rules.preset: desconocido")`.

- [ ] **Step 4: Aplica la migración en local y ejecuta**

Run: `cd deploy && docker compose restart pocketbase` y las pruebas del Step 2 · Expected: PASS (las de la Task 3 aún no existen).

- [ ] **Step 5: Commit** `feat(server): reglamento de la sala y reglamentos de serie`

### Task 3: Crear sala con reglamento, cambiarlo y cerrar el locke

**Files:**
- Modify: `server/pb_hooks/join.pb.js` (`POST /api/lockemon/rooms`)
- Modify: `server/pb_hooks/lib/members.js` (`addMember` pone `lives` según `rules.lives`)
- Create: `server/pb_hooks/rooms.pb.js` (rutas de admin)
- Create: `server/pb_hooks/lib/ending.js`
- Test: `server/tests/test_api.py` (`RulesTest`)

**Interfaces:**
- Consumes: `resolveRules` (Task 2).
- Produces:
  - `POST /api/lockemon/rooms` con cuerpo opcional `rules: { preset, overrides }`.
  - `POST /api/lockemon/rooms/{id}/rules` con `{ preset, overrides }`: solo admins (`403`), solo si la sala no ha empezado (`409 "El locke ya ha empezado"`). Ha empezado si existe algún evento `badge`, `capture` o `death` en la sala. Actualiza `rules`, `group_lives` y las `lives` de cada miembro.
  - `POST /api/lockemon/rooms/{id}/close`: solo admins (`403`); si ya está terminada, `409`. Termina el locke sin ganador por Salón de la Fama.
  - `lib/ending.js`: `finishRoom(app, room, winnerMemberId | null, reason)` donde `reason` es `"hall_of_fame" | "all_eliminated" | "admin"`. Clasifica (ganador primero; después más medallas, menos muertos, menos `playSeconds` del último resumen), guarda `room.result = { reason, winner, ranking: [{ member, place, badges, deaths, playSeconds }] }`, `status = "finished"`, `finished = ahora`, crea el evento `locke_end` con `{ reason, winner }` y una fila de `locke_history` por miembro (con `captures` = número de eventos `capture` del miembro en la sala y `team` = especies del equipo del último resumen).

- [ ] **Step 1: Escribe las pruebas que fallan**

`test_bad_overrides_rejected`: `overrides.lives = {"mode":"player","count":0}` → 400 cuyo mensaje contiene `rules.lives.count`, y la sala no existe (lista de salas del usuario sin ella). `test_unknown_override_key_rejected`: `overrides.foo = 1` → 400 con `rules.foo`. `test_non_admin_cannot_change_rules_or_close`: un miembro unido por código recibe 403 en `/rules` y en `/close`. `test_rules_locked_after_start`: tras un evento `capture`, `/rules` → 409. `test_admin_close_ranks_and_writes_history`: dos jugadores (uno con 3 medallas y 1 muerto, otro con 3 medallas y 0 muertos); el admin cierra; `result.reason == "admin"`, `result.winner` vacío, el de 0 muertos va primero, hay dos filas en `locke_history` con `place` 1 y 2 y existe el evento `locke_end`. `test_close_twice_conflicts`: segundo cierre → 409.

- [ ] **Step 2: Ejecuta y comprueba que fallan** (mismo comando que la Task 2).

- [ ] **Step 3: Implementa las rutas y `finishRoom`**

`finishRoom` corre dentro de la transacción que la llama (recibe `app` de `runInTransaction`).

- [ ] **Step 4: Ejecuta toda la suite del servidor** · Expected: las 30 anteriores y las nuevas en verde.

- [ ] **Step 5: Commit** `feat(server): crear sala con reglamento y cerrar el locke`

### Task 4: Vidas, eliminación y Salón de la Fama en el hook de partidas

**Files:**
- Modify: `server/pb_hooks/snapshots.pb.js`
- Test: `server/tests/test_api.py` (`RulesTest`; ampliar el ayudante `summary()` con `hall_of_fame=False` y `play_seconds=0`)

**Interfaces:**
- Consumes: `finishRoom` (Task 3), campos de la Task 2.
- Produces: eventos `life_lost` (`{ pid, species, lives }`), `eliminated` (`{}`), `hall_of_fame` (`{}`).

Reglas, solo con la sala en curso y fuera de una snapshot de nueva base:
- Cada evento `death` con `lives.mode == "player"` resta 1 a `member.lives`; con `"group"`, resta 1 a `room.group_lives`. Con 0 vidas: `player` elimina al miembro (evento `eliminated`); `group` elimina a todos.
- Si todos los miembros quedan eliminados: `finishRoom(app, room, null, "all_eliminated")`.
- `hallOfFame` pasa de `false` a `true` en el miembro (no eliminado) y `rules.ending == "hall_of_fame"`: `member.hall_of_fame = true`, evento `hall_of_fame` y `finishRoom(app, room, member.id, "hall_of_fame")`.
- Con la sala terminada, la snapshot se guarda y genera `badge`, `capture` y `death` como siempre (memoria del grupo), pero nada de lo anterior.
- En toda snapshot que no es de nueva base, suma 1 en `member.usage[species]` por cada Pokémon del equipo (sin huevos). Es la base del «Pokémon más usado».

- [ ] **Step 1: Escribe las pruebas que fallan**

`test_player_lives_and_elimination`: reglamento `altomando` (3 vidas); tres muertes en snapshots sucesivas → `lives` 2, 1, 0, eventos `life_lost` ×3 y `eliminated` ×1; con un único jugador, la sala acaba con `result.reason == "all_eliminated"`. `test_group_lives_shared`: vidas de grupo 2 y dos jugadores; una muerte de cada uno → `group_lives == 0`, ambos eliminados, sala terminada. `test_hall_of_fame_wins`: la snapshot con `hallOfFame: true` da `result.reason == "hall_of_fame"`, `result.winner` = ese miembro, `place` 1 en `locke_history` y `winner == true`. `test_hall_of_fame_on_baseline_ignored` (Review Focus 1): primera snapshot o `reset_baseline` con `hallOfFame: true` → sala en curso. `test_second_hall_of_fame_does_not_change_result` (Review Focus 2): tras ganar A, B sube `hallOfFame: true` → `result.winner` sigue siendo A y no hay segundo `locke_end`. `test_snapshots_after_finish_keep_result` (Review Focus 3): con la sala terminada, una muerte genera `death`, pero no `life_lost` ni cambia `result`. `test_usage_counts_party_species`: dos snapshots con Torchic en el equipo → `usage["255"] == 2`.

- [ ] **Step 2: Ejecuta y comprueba que fallan.**

- [ ] **Step 3: Implementa las reglas en el hook**, después del cálculo de bajas y antes de guardar los eventos.

- [ ] **Step 4: Ejecuta toda la suite del servidor** · Expected: todo en verde.

- [ ] **Step 5: Commit** `feat(server): vidas, eliminación y Salón de la Fama`

### Task 5: Modelo de reglamento y estado del locke en la app

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/Rules.kt`
- Modify: `app/src/main/java/dev/lockemon/data/RoomRepository.kt` (`RoomDto`, `MemberRecord`, `MemberView`, `create`, nuevas `changeRules` y `close`)
- Test: `app/src/test/java/dev/lockemon/data/RulesTest.kt` y las pruebas existentes de `RoomRepository`

**Interfaces:**
- Produces:
  - `@Serializable data class Rules(...)` con los campos del JSON de la Task 2 (los que la app no usa todavía pueden quedarse como `JsonObject` por defecto vacío) y `enum class RulesPreset(val id: String, val title: String, val blurb: String) { TRANQUILA("tranquila", "Ruta tranquila", ...), CLASICO("clasico", "Nuzlocke clásico", ...), ALTOMANDO("altomando", "Alto Mando", ...) }`. Los textos de `blurb` salen de la tabla 5.1 del spec.
  - `data class RulesChoice(val preset: RulesPreset, val lives: LivesRule? = null, val levelCap: LevelCapRule? = null, val ending: String? = null)` con `fun toJson(): JsonObject` que solo incluye en `overrides` lo que no es `null`.
  - `RoomDto`: `rules: Rules?`, `status: String = ""`, `result: RoomResult?`, `groupLives: Int?` (`group_lives`). `val RoomDto.finished: Boolean get() = status == "finished"`.
  - `MemberView`: `lives: Int?`, `eliminated: Boolean`, `hallOfFame: Boolean`.
  - `RoomRepository.create(name: String, romSha1: String, rules: RulesChoice): String`, `changeRules(roomId: String, rules: RulesChoice)`, `close(roomId: String)`.

- [ ] **Step 1: Escribe las pruebas que fallan**

`RulesTest.choiceOnlySendsOverrides`: `RulesChoice(CLASICO).toJson()` es `{"preset":"clasico","overrides":{}}`; con `lives = LivesRule("player", 3)` incluye `overrides.lives`. `RulesTest.decodesServerRoom`: un JSON de sala con `rules`, `status:"finished"` y `result` decodifica y `finished == true`. `RulesTest.decodesOldRoomWithoutRules`: una sala sin esos campos decodifica con `rules == null` y `finished == false`.

- [ ] **Step 2: Ejecuta** `./gradlew :app:testDebugUnitTest --tests '*RulesTest*'` · Expected: FAIL.

- [ ] **Step 3: Implementa el modelo y los métodos del repositorio.** Actualiza la llamada existente a `create` en `AppNav.kt` para pasar `RulesChoice(RulesPreset.CLASICO)` hasta la Task 6.

- [ ] **Step 4: Ejecuta toda la suite de la app** · Expected: en verde.

- [ ] **Step 5: Commit** `feat(app): reglamento y estado del locke en el modelo de sala`

### Task 6: Elegir reglamento al crear la sala y opciones avanzadas

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/sala/ReglamentoScreen.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/sala/SalaPickerScreen.kt` (`onCreate: (String, Uri, RulesChoice) -> Unit`)
- Modify: `app/src/main/java/dev/lockemon/ui/AppNav.kt`
- Test: `app/src/test/java/dev/lockemon/ui/sala/ReglamentoScreenTest.kt`

**Interfaces:**
- Consumes: `RulesPreset`, `RulesChoice` (Task 5).
- Produces: `@Composable fun ReglamentoScreen(onChoose: (RulesChoice) -> Unit, onBack: () -> Unit)`.

Flujo de «CREAR SALA»: nombre → ROM → reglamento. La pantalla, con el estilo de OPCIONES (fondo `GbaMenuSky`, ventanas GBA, cursor ▶, cruceta y A/B):

```text
ELIGE EL REGLAMENTO
▶ RUTA TRANQUILA     Sin vidas ni nivel máximo.
  NUZLOCKE CLÁSICO   El de siempre.
  ALTO MANDO         Tres vidas. Sin tienda.
  OPCIONES AVANZADAS
```

«OPCIONES AVANZADAS» abre filas de valor con ◀ ▶ (como VELOCIDAD TEXTO): VIDAS (NINGUNA · POR JUGADOR · DEL GRUPO), NÚMERO DE VIDAS (1–20, solo si hay vidas), NIVEL MÁXIMO (LIBRE · AS DEL LÍDER · FIJO), NIVEL (5–100, solo si es fijo), FINAL (SALÓN DE LA FAMA · LO CIERRA EL ADMIN) y CREAR SALA. Parte de los valores del reglamento de serie resaltado.

- [ ] **Step 1: Escribe las pruebas que fallan**

`choosingPresetReturnsIt`: tocar «ALTO MANDO» llama a `onChoose(RulesChoice(ALTOMANDO))`. `advancedOptionsBuildOverrides`: en opciones avanzadas, VIDAS → POR JUGADOR y NÚMERO → 5, después CREAR SALA → `RulesChoice(CLASICO, lives = LivesRule("player", 5))`. `livesCountHiddenWithoutLives`: con VIDAS = NINGUNA no aparece NÚMERO DE VIDAS. `backReturns`: B llama a `onBack`.

- [ ] **Step 2: Ejecuta** `./gradlew :app:testDebugUnitTest --tests '*ReglamentoScreenTest*'` · Expected: FAIL.

- [ ] **Step 3: Implementa la pantalla y conecta el flujo** en `SalaPickerScreen` y `AppNav`.

- [ ] **Step 4: Ejecuta toda la suite de la app** · Expected: en verde.

- [ ] **Step 5: Commit** `feat(app): elegir reglamento al crear la sala`

### Task 7: Vidas, eliminados, ganador y cierre en la sala

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt` (y su feed de eventos)
- Modify: `app/src/main/java/dev/lockemon/ui/AppNav.kt` (cabecera de la sala, OPCIONES de la sala)
- Modify: `app/src/main/java/dev/lockemon/ui/ajustes/OptionsScreen.kt` (fila «CERRAR EL LOCKE» solo para admins)
- Test: `app/src/test/java/dev/lockemon/ui/diario/DiarioScreenTest.kt`, `app/src/test/java/dev/lockemon/ui/ajustes/OptionsScreenTest.kt`

**Interfaces:**
- Consumes: `RoomDto.finished`, `RoomDto.result`, `RoomDto.groupLives`, `MemberView.lives/eliminated/hallOfFame` (Task 5), `RoomRepository.close` (Task 5).

Qué se ve:
- En la lista de jugadores del Diario, junto a cada uno: corazones con sus vidas si las hay (`♥♥♡`), y «Eliminado» en `Ink.alert` si lo está.
- Con vidas de grupo, una línea «Vidas del grupo: N» sobre la lista.
- Eventos nuevos en el feed: `life_lost` («Marcos pierde una vida. Le quedan 2.»), `eliminated` («Marcos está fuera del locke.»), `hall_of_fame` («Lucía entra en el Salón de la Fama.»), `locke_end` («Se acabó el locke. Gana Lucía.» o «Se acabó el locke.» si no hay ganador).
- Con la sala terminada, una ventana GBA arriba del Diario: «LOCKE TERMINADO · Gana <nombre>» y la clasificación (puesto, nombre, medallas, muertos).
- En OPCIONES de una sala en curso, solo para admins, «CERRAR EL LOCKE» pide confirmación con el diálogo SÍ/NO («¿Cerrar el locke? Se queda la clasificación de ahora.») y llama a `close`.

- [ ] **Step 1: Escribe las pruebas que fallan**

`DiarioScreenTest.showsLivesAndEliminated`: un miembro con `lives = 2` y otro `eliminated` muestran `♥♥` y «Eliminado». `DiarioScreenTest.finishedRoomShowsWinnerAndRanking`: sala con `result.winner` muestra «Gana Lucía» y la clasificación en orden. `DiarioScreenTest.lockeEventsHaveCopy`: los cuatro eventos nuevos muestran los textos de arriba. `OptionsScreenTest.closeOnlyForAdmins`: «CERRAR EL LOCKE» aparece para admin y no para jugador; confirmar llama a `onClose`.

- [ ] **Step 2: Ejecuta** las pruebas nuevas · Expected: FAIL.

- [ ] **Step 3: Implementa las vistas y la fila de cierre.**

- [ ] **Step 4: Ejecuta las suites completas** `./gradlew :core-gen3:test :app:testDebugUnitTest` y la del servidor · Expected: en verde.

- [ ] **Step 5: Actualiza `docs/RELEVO.md`** (estado del subproyecto 1, contratos nuevos de la API y del reglamento) **y commit** `feat(app): vidas, ganador y cierre del locke en la sala`.
