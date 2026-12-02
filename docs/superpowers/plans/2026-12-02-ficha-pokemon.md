# Ficha de tus Pokémon Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Al tocar un Pokémon (tuyo o del equipo de otro jugador de la sala) se abre su ficha, como la del juego, con tres páginas: INFO, ESTADÍSTICAS y MOVIMIENTOS.

**Architecture:**
- **Datos:** el paquete de datos gana estadísticas base, potencia y precisión de los movimientos y descripciones en español.
- **Cálculo:** `core-gen3` calcula las estadísticas de los Pokémon de caja con las fórmulas de Gen 3.
- **Pantalla:** una ventana `MonSummary` sobre los componentes GBA.

**Tech Stack:** Python + Pillow (assets), Kotlin/JVM (`core-gen3`), Compose.

**Spec:** `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md` (sección 5). Requiere el plan de coherencia visual (`TabCard`, `TextBox`, pestañas pequeñas y `PokemonLine(onClick)`).

## Global Constraints

- Fórmulas de Gen 3:
  - PS = `floor((2*B + IV + floor(EV/4)) * L / 100) + L + 10`;
  - resto = `floor((floor((2*B + IV + floor(EV/4)) * L / 100) + 5) * N)`, con N = 1.1, 1.0 o 0.9 según la naturaleza, truncando.
- Naturaleza = `pid % 25`, en el orden de Gen 3 (Fuerte, Huraña, Audaz, Firme, Pícara, Osada, Dócil, …), con su estadística subida y bajada.
- Descripciones: PokeAPI `move_flavor_text` y `ability_flavor_text`, versión `emerald` y luego `ruby-sapphire`, en `es` y si no en `en`.
- Datos base y potencias desde pret: `src/data/pokemon/species_info.h` y `src/data/battle_moves.h`.

## Review Focus

- **Pokémon de caja:** la partida no trae sus estadísticas. Hay que calcularlas, y deben coincidir con las del juego (prueba contra un Pokémon del equipo de la partida real, comparando cálculo y valores guardados). Prueba en la tarea 2.
- **Shedinja:** sus PS son siempre 1. Prueba en la tarea 2.
- **Huevo:** sin estadísticas ni movimientos. Se ve «Huevo» y sus ciclos. Prueba en la tarea 3.
- **Movimiento vacío** (id 0) o desconocido: se muestra «—», sin fallo. Prueba en la tarea 3.
- **Pokémon de otro jugador:** la ficha es de solo lectura, sin opciones de edición. Prueba en la tarea 3.

---

### Task 1: Datos de la ficha en el paquete

**Files:**
- Modify: `tools/assets/build_assets.py` (función nueva `add_summary_data(db)`, llamada desde `main` como `add_editor_data`; comprobaciones en `check()`)
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/GameData.kt`, `app/src/main/java/dev/lockemon/game/AssetGameData.kt`
- Test: `app/src/test/java/dev/lockemon/game/AssetGameDataTest.kt`

**Interfaces:**
- Produces:
  - columnas en `species`: `hp, atk, def, spe, spa, spd INTEGER`;
  - columnas en `moves`: `power INTEGER, accuracy INTEGER, desc_es TEXT`;
  - columna en `abilities`: `desc_es TEXT`;
  - en Kotlin: `SpeciesInfo.base: Stats?`, `MoveInfo(…, power: Int = 0, accuracy: Int = 0, type: String = "", desc: String = "")` y `AbilityInfo(…, desc: String = "")`, todos con valores por defecto para no romper a quien ya los construye.
- `check()` añade:
  - Torchic con base `45/60/40/45/70/50` (PS, At, Def, Vel, AtEsp, DefEsp);
  - Arañazo con potencia 40, precisión 100 y descripción no vacía;
  - Mar Llamas con descripción no vacía.

- [ ] **Step 1:** Añade las comprobaciones y ejecuta `python3 tools/assets/build_assets.py --check app/src/main/assets/gamedata` → falla.
- [ ] **Step 2:** Implementa `add_summary_data`. Las bases salen de los `.baseHP = …` de `species_info.h` por especie interna; potencia y precisión, de `battle_moves.h` por movimiento; las descripciones, de los CSV de PokeAPI por identificador. Regenera y pasa `--check`.
- [ ] **Step 3: Write the failing test** `AssetGameDataTest.summaryData`: `species(Torchic).base == Stats(45,60,40,45,70,50)` y `move(Arañazo).power == 40`.
- [ ] **Step 4:** Carga las columnas en `AssetGameData` y `./gradlew :app:testDebugUnitTest --tests '*AssetGameDataTest*'` → PASS.
- [ ] **Step 5: Commit** `feat(assets): estadísticas base, potencia y descripciones para la ficha`.

### Task 2: Cálculo de estadísticas y naturaleza

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/StatCalc.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/StatCalcTest.kt`

**Interfaces:**
- Produces:
  - `enum class Nature(val nameEs: String, val up: Int?, val down: Int?)`: los 25 valores en orden Gen 3. Índices de estadística: 1 = At, 2 = Def, 3 = Vel, 4 = AtEsp, 5 = DefEsp; null si es neutra.
  - `fun natureOf(pid: Long): Nature`
  - `fun calcStats(base: Stats, ivs: Stats, evs: Stats, level: Int, nature: Nature, shedinja: Boolean = false): Stats`
  - `fun Pokemon.effectiveStats(data: GameData): Stats?` — los `stats` guardados si existen; si no, el cálculo; null si falta la base.

- [ ] **Step 1: Write the failing tests:**
  - `natureOf(0) == Nature.FUERTE`; `natureOf(3)` es Firme, con At subida y AtEsp bajada.
  - Ejemplo del juego (Bulbapedia, Garchomp, adaptado a Gen 3): `calcStats(base Stats(108,130,95,102,80,85), ivs Stats(24,12,30,5,16,23), evs Stats(74,190,91,23,48,84), 78, Nature.FIRME)` → `Stats(289,278,193,171,135,171)`.
  - Shedinja: PS 1 a cualquier nivel.
  - Si `LOCKEMON_TEST_SAVE` existe, para cada Pokémon del equipo de la partida real, `calcStats` con sus datos es igual a sus `stats` guardados (se omite sin la variable).
- [ ] **Step 2: Run** `./gradlew :core-gen3:test --tests '*StatCalcTest*'` → FAIL.
- [ ] **Step 3: Implement** con las fórmulas de las restricciones.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(core-gen3): cálculo de estadísticas y naturalezas de Gen 3`.

### Task 3: Ventana de la ficha

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/partida/MonSummary.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/partida/PartidaScreen.kt` (`PokemonLine(onClick)` abre la ficha en equipo y cajas), `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt` (equipo en la ficha del jugador)
- Test: `app/src/test/java/dev/lockemon/ui/partida/MonSummaryTest.kt`

**Interfaces:**
- Consumes: `effectiveStats` y `natureOf` (tarea 2), `GameData` (tarea 1).
- Produces: `@Composable fun MonSummary(mon: Pokemon, data: GameData, onClose: () -> Unit)`, con páginas `summary-INFO`, `summary-STATS` y `summary-MOVES`.

- [ ] **Step 1: Write the failing tests** con un Torchic sintético (usa los helpers de `SyntheticSave.kt` o construye `Pokemon` a mano):
  - **INFO:** muestra la especie «Torchic», «Nv. 5», los tipos («FUEGO»), la naturaleza y el objeto equipado (nombre).
  - **STATS:** muestra los seis valores de `effectiveStats`, los IV y EV, y la habilidad con su descripción. La subida de la naturaleza tiene el testTag `stat-up-<i>`.
  - **MOVES:** muestra «Arañazo», «PP 35/35», «Pot. 40» y «Prec. 100». Un movimiento con id 0 se ve como «—».
  - `eggShowsOnlyCycles`: con `isEgg = true` solo aparece «Huevo» y no existe `summary-STATS`.
  - `noEditOptions`: no hay ningún nodo `menu-*` salvo `menu-close-summary`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*MonSummaryTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Ventana:** `GbaWindow` a pantalla completa sobre la sala, con cabecera (sprite frontal a escala entera, variocolor si `isShiny`, más mote y nivel) y pestañas pequeñas INFO / ESTADÍSTICAS / MOVIMIENTOS; ◀ ▶ y L/R del mando cambian de página.
  - **Estadísticas:** subida en rojo #D83828 y bajada en azul #3858D8, como el juego.
  - **Movimientos:** etiqueta del tipo con su color.
  - **Cerrar:** CERRAR en un `MenuWindow` y también con B o atrás.
- [ ] **Step 4: Run** → PASS, y la suite completa.
- [ ] **Step 5:** En el móvil, abre el Torchic de PILOTO desde Cajas y comprueba los valores contra la ficha del propio juego (Mochila → POKéMON → DATOS cuando lo tenga en el equipo).
- [ ] **Step 6: Commit** `feat(app): ficha de tus Pokémon` y actualiza `docs/RELEVO.md`.
