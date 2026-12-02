# Editor de partida y premios pendientes: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** El admin (y más adelante la ruleta y la tienda) puede dar objetos, Pokémon y huevos a un jugador; la app los aplica a su partida al arrancar el juego, sin corromperla, y lo confirma al servidor.

**Architecture:** El paquete de datos gana movimientos por nivel, PP, ciclos de huevo y bolsillo de cada objeto. `core-gen3` gana `SaveEditor`, que aplica una lista de operaciones sobre una SRAM y escribe una partida nueva con `SaveFile.withBlocks` (la ranura anterior queda como respaldo). El servidor guarda las operaciones en `pending_edits`; la app las aplica en `EmulatorScreen` antes de cargar la SRAM y las confirma.

**Tech Stack:** Kotlin/JVM (`core-gen3`), Python (`tools/assets`), PocketBase con hooks JS, Kotlin + Compose.

**Spec:** `docs/superpowers/specs/2026-12-02-fase-2-reglamento-y-entrenador-design.md` (sección 5.4) y la spec principal, sección 5.2 («Cuándo se aplican las ediciones»).

## Global Constraints

- Commits en español a nombre de daespasa, sin líneas de coautoría.
- Toda escritura de partida pasa por `SaveFile.withBlocks` y por `writeSave` de la app, que conserva la copia `.sav.prev`. Después de aplicar, la app vuelve a leer la partida antes de confirmar.
- Los Pokémon regalados van a la primera plaza libre de las cajas (de la 1 a la 13; la 14 es la caja de muertos), nunca al equipo: el juego recalcula sus estadísticas al sacarlos.
- Los Pokémon nuevos son del jugador: su `otId`, su nombre de entrenador, idioma español (7), juego de origen Esmeralda (3), Poké Ball (4), nivel de encuentro = su nivel (0 en huevos).
- Textos de la app con el tono de `BRAND.md`.

## Review Focus

1. Mochila o cajas llenas: la operación falla con motivo y la partida no cambia (ni a medias). Prueba en la Task 3.
2. Partida ilegible o sin pendientes: el juego arranca igual, sin escribir nada. Prueba en la Task 5.
3. Sin red al arrancar: el juego arranca con la partida tal cual y las pendientes siguen pendientes. Prueba en la Task 5.
4. Confirmar una pendiente ajena o ya confirmada: 403 / 409. Prueba en la Task 4.
5. Un Pokémon regalado se lee igual que uno capturado (especie, nivel, movimientos, OT) al volver a leer la partida. Prueba en la Task 3.

---

### Task 1: Datos para editar partidas en el paquete de Esmeralda

**Files:**
- Modify: `tools/assets/build_assets.py` (función `build` y `check`)
- Regenerate: `app/src/main/assets/gamedata/emerald.db`

**Interfaces:**
- Produces (SQLite): `species.egg_cycles INTEGER NOT NULL`, `moves.pp INTEGER NOT NULL`, `items.pocket TEXT NOT NULL` (`items|key|balls|tms|berries`, desde `.pocket = POCKET_ITEMS|POCKET_KEY_ITEMS|POCKET_POKE_BALLS|POCKET_TM_HM|POCKET_BERRIES` de `src/data/items.h`), tabla `learnsets(species INTEGER, level INTEGER, move INTEGER)` desde `src/data/pokemon/level_up_learnsets.h` (`LEVEL_UP_MOVE(nivel, MOVE_X)`) y `level_up_learnset_pointers.h` (`[SPECIES_X] = sXLevelUpLearnset`).

- [ ] **Step 1:** Añade a `check(out)` las comprobaciones que fallan hoy: Torchic (interno 280) tiene Arañazo (MOVE_SCRATCH = 10) y Gruñido (45) a nivel 1; `moves.pp` de Arañazo = 35; `species.egg_cycles` de Torchic = 20; `items.pocket` de Poción (13) = `items`, Caramelo raro (68) = `items`, Poké Ball (4) = `balls`, MT01 (289) = `tms`, Baya Zreza (133) = `berries`.
- [ ] **Step 2:** Ejecuta `python3 tools/assets/build_assets.py --check-only` (o el modo de comprobación existente) sobre el paquete actual · Expected: falla.
- [ ] **Step 3:** Amplía `build` y regenera `emerald.db`.
- [ ] **Step 4:** Ejecuta la comprobación sobre el paquete nuevo · Expected: pasa. Y `./gradlew :app:testDebugUnitTest` sigue en verde.
- [ ] **Step 5: Commit** `feat(assets): movimientos por nivel, PP, ciclos de huevo y bolsillos`

### Task 2: `GameData` con los datos nuevos

**Files:**
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/GameData.kt`
- Modify: `app/src/main/java/dev/lockemon/game/AssetGameData.kt`
- Modify: fakes de pruebas (`core-gen3/src/test/.../FakeGameData.kt`, `app/src/test/.../DiarioScreenTest.kt#TestGameData` y cualquier otra implementación)
- Test: `app/src/test/java/dev/lockemon/game/AssetGameDataTest.kt` (nuevo o existente)

**Interfaces:**
- Produces: `SpeciesInfo.eggCycles: Int`, `MoveInfo.pp: Int`, `ItemInfo.pocket: String`, y en `GameData`: `fun learnset(internalId: Int): List<Pair<Int, Int>>` (nivel, movimiento; orden del juego), `fun allSpecies(): List<SpeciesInfo> = emptyList()`, `fun allItems(): List<ItemInfo> = emptyList()`.

- [ ] **Step 1:** Pruebas con el paquete real (Robolectric): `learnset(280)` empieza por `(1, 10)` y `(1, 45)`; `move(10)?.pp == 35`; `item(68)?.pocket == "items"`; `species(280)?.eggCycles == 20`; `allSpecies()` tiene 386 especies sin huecos; `allItems()` incluye la Poción.
- [ ] **Step 2:** Ejecuta · Expected: no compila.
- [ ] **Step 3:** Implementa las consultas.
- [ ] **Step 4:** `./gradlew :core-gen3:test :app:testDebugUnitTest` · Expected: verde.
- [ ] **Step 5: Commit** `feat(core): datos de movimientos, huevos y bolsillos en GameData`

### Task 3: `SaveEditor` en `core-gen3`

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/SaveEditor.kt`
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/PokemonCodec.kt` (campos de un Pokémon nuevo)
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/SaveEditorTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable sealed class SaveEdit` con `@SerialName` = valor de `op`: `GiveItem(item: Int, qty: Int)` (`give_item`), `RemoveItem(item: Int, qty: Int)` (`remove_item`), `GivePokemon(species: Int, level: Int)` (`give_pokemon`), `GiveEgg(species: Int)` (`give_egg`). Discriminador JSON `op`.
  - `sealed class EditResult { object Applied; data class Failed(val reason: String) }`; motivos: `bag_full`, `not_enough`, `boxes_full`, `unknown_item`, `unknown_species`.
  - `object SaveEditor { fun apply(sram: ByteArray, edits: List<SaveEdit>, data: GameData, random: kotlin.random.Random = kotlin.random.Random.Default): EditOutcome? }` con `data class EditOutcome(val sram: ByteArray, val results: List<EditResult>)`. Devuelve `null` si la SRAM no se puede leer. Si ninguna operación se aplica, `sram` es la original sin tocar.

Reglas:
- Objetos: bolsillo por `ItemInfo.pocket`; suma a una ranura existente del mismo objeto hasta 999 (bolsillo de objetos: 99 por ranura como el juego) o usa la primera vacía; cantidad cifrada con los 16 bits bajos de la clave (como lee `SaveReader`). Quitar: resta y vacía la ranura al llegar a 0; si no hay bastante, `not_enough` y no cambia nada.
- Pokémon: PID e IV aleatorios (`random`), experiencia = `growth.expAt(level)`, movimientos = los cuatro últimos del `learnset` con nivel ≤ el suyo (sin repetir), PP de cada uno desde `MoveInfo.pp`, habilidad 0 o 1 al azar si la especie tiene dos, amistad 70, nombre = nombre de la especie en mayúsculas (como el juego en español), OT = el del jugador.
- Huevo: como un Pokémon de nivel 5 con `isEgg = true`, amistad = `eggCycles`, apodo `HUEVO`, nivel de encuentro 0.

- [ ] **Step 1: Pruebas que fallan** (partida de `SaveBuilder` con clave de cifrado distinta de 0): `giveItemAddsToPocket` (3 Pociones → `bag["items"]` tiene `(13, 3)`); `giveItemStacksExisting`; `removeItemNotEnoughLeavesSaveUntouched` (devuelve `Failed("not_enough")` y la misma SRAM); `givePokemonGoesToFirstFreeBoxSlot` (al leer: especie 280, nivel 10, `otId` del jugador, movimientos del learnset, no es huevo, en la caja 1 plaza 1; las cajas ocupadas se saltan); `givePokemonBoxesFullFails` (cajas 1–13 llenas → `boxes_full`); `giveEggIsEgg` (`isEgg`, amistad = ciclos); `unknownSpeciesFails`; `newSaveHasHigherIndexAndOldSlotIntact` (`SaveFile.parse(out).saveIndex == old + 1`).
- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*SaveEditorTest*'` · Expected: FAIL.
- [ ] **Step 3:** Implementa `SaveEditor` y, en `PokemonCodec.encode`, para un Pokémon nuevo (`raw` vacío): idioma 7 en 0x12 y origen (`metLevel`, juego 3, ball 4) en `M + 2`.
- [ ] **Step 4:** `./gradlew :core-gen3:test` · Expected: verde.
- [ ] **Step 5: Commit** `feat(core): editor de partida (objetos, Pokémon y huevos)`

### Task 4: Pendientes en el servidor

**Files:**
- Create: `server/pb_migrations/8_pending_edits.js`, `server/pb_hooks/edits.pb.js`, `server/pb_hooks/lib/edits.js`
- Test: `server/tests/test_api.py`

**Interfaces:**
- Produces:
  - Colección `pending_edits`: `room` (rel), `member` (rel, cascada), `op` (json), `status` (select `pending|applied|failed`), `source` (text: `admin|roulette|shop|egg|random`), `reason` (text), `applied` (date). `listRule`/`viewRule`: el dueño del miembro o un admin de la sala. Sin escritura del cliente.
  - `lib/edits.js#validateOp(op)` (mismas operaciones y rangos que `SaveEdit`: `qty` 1–999, `level` 1–100, `species` 1–411, `item` 1–376) y `createEdit(app, room, member, op, source)`.
  - `POST /api/lockemon/rooms/{id}/edits` `{ member, op }`: admin de la sala; el miembro debe ser de la sala (400). Devuelve `{ id }`.
  - `POST /api/lockemon/edits/{id}/ack` `{ status: "applied" | "failed", reason? }`: solo el usuario del miembro (403); solo desde `pending` (409).

- [ ] **Step 1: Pruebas que fallan:** `test_admin_sends_edit_and_player_acks`; `test_non_admin_cannot_send_edit` (403); `test_edit_for_other_room_member_rejected` (400); `test_bad_op_rejected` (400 con el campo); `test_only_owner_acks_and_only_once` (otro usuario 403; segundo ack 409); `test_edits_visible_to_owner_and_admin_only`.
- [ ] **Step 2:** Ejecuta · Expected: FAIL.
- [ ] **Step 3:** Implementa la migración y las rutas.
- [ ] **Step 4:** Suite completa del servidor · Expected: verde.
- [ ] **Step 5: Commit** `feat(server): ediciones pendientes de la partida`

### Task 5: Aplicar las pendientes al arrancar el juego

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/PendingEdits.kt` (repositorio)
- Modify: `app/src/main/java/dev/lockemon/game/EmulatorScreen.kt` (parámetro `prepareSave`)
- Modify: `app/src/main/java/dev/lockemon/ui/AppNav.kt`
- Modify: `app/src/main/java/dev/lockemon/data/RoomRepository.kt` (`MemberView.pendingEdits: Int`, tema realtime de `pending_edits`)
- Test: `app/src/test/java/dev/lockemon/data/PendingEditsTest.kt`, `app/src/test/java/dev/lockemon/game/ApplyPendingTest.kt`

**Interfaces:**
- Produces:
  - `class PendingEditsRepository(pb: PocketBaseClient)` con `suspend fun pending(memberId: String): List<PendingEdit>` y `suspend fun ack(id: String, applied: Boolean, reason: String? = null)`; `data class PendingEdit(val id: String, val edit: SaveEdit)`.
  - `suspend fun applyPending(sav: AtomicFile, edits: List<PendingEdit>, data: GameData, write: (ByteArray) -> Unit): List<Pair<String, EditResult>>` (en `game/`): lee la SRAM, aplica con `SaveEditor`, escribe con `write` solo si alguna se aplicó, vuelve a leer y devuelve el resultado por pendiente.
  - `EmulatorScreen(..., prepareSave: suspend (File) -> Unit = {})`: se llama antes de leer `initial`. Un fallo de red se ignora (el juego arranca igual).
  - Aviso en partida: con `pendingEdits > 0` en mi `MemberView`, una ventana GBA arriba: «Tienes recompensas pendientes. Guarda y vuelve a entrar para recibirlas.»

- [ ] **Step 1: Pruebas que fallan:** `ApplyPendingTest.appliesAndWritesOnce`, `failedEditDoesNotWrite`, `unreadableSaveWritesNothing`; `PendingEditsTest.parsesOps` y `ackPostsStatus` (motor simulado); prueba de `EmulatorScreen` o de `AppNav` que comprueba que `prepareSave` lanza una excepción de red y el juego sigue arrancando.
- [ ] **Step 2:** Ejecuta · Expected: FAIL.
- [ ] **Step 3:** Implementa; tras aplicar, `ack(applied = true)` o `ack(false, reason)` por cada pendiente.
- [ ] **Step 4:** Suite completa de la app · Expected: verde.
- [ ] **Step 5: Commit** `feat(app): aplicar premios pendientes al arrancar el juego`

### Task 6: El admin da objetos, Pokémon y huevos

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/diario/GiftSheet.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt` (botones en la ficha del jugador si soy admin)
- Modify: `app/src/main/java/dev/lockemon/data/RoomRepository.kt` (`suspend fun sendEdit(roomId: String, memberId: String, edit: SaveEdit)`)
- Test: `app/src/test/java/dev/lockemon/ui/diario/GiftSheetTest.kt`

**Interfaces:**
- Consumes: `GameData.allItems()/allSpecies()` (Task 2), `SaveEdit` (Task 3), ruta de la Task 4.
- Produces: `@Composable fun GiftSheet(data: GameData, onSend: (SaveEdit) -> Unit, onClose: () -> Unit)`: pestañas OBJETO · POKÉMON · HUEVO, campo de búsqueda (Lexend), lista filtrada por nombre en español, cantidad (1–99) o nivel (1–100) con ◀ ▶, botón «Enviar a <nombre>».

- [ ] **Step 1: Pruebas que fallan:** `searchFiltersItems` («cara» muestra Caramelo raro); `sendItemBuildsGiveItem` (Caramelo raro ×2 → `GiveItem(68, 2)`); `sendPokemonBuildsGivePokemon` (Torchic nivel 12 → `GivePokemon(280, 12)`); `sendEggBuildsGiveEgg`; en `DiarioScreenTest`, `giftButtonsOnlyForAdmins`.
- [ ] **Step 2:** Ejecuta · Expected: FAIL.
- [ ] **Step 3:** Implementa la hoja y los botones; al enviar, mensaje «Enviado. Le llegará al reiniciar su juego.»
- [ ] **Step 4:** Suites completas (`core-gen3`, app, servidor) · Expected: verde.
- [ ] **Step 5:** Actualiza `docs/RELEVO.md` (subproyecto 2, contratos de `pending_edits`, decisión de dar Pokémon a las cajas y aplazar «cambiar nivel») y **commit** `feat(app): el admin da objetos, Pokémon y huevos`.
