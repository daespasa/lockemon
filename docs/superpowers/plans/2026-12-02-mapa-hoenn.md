# Mapa real de Hoenn Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sustituir el mapa esquemático del Diario por el mapa de región del PokéNav de Esmeralda, con cada jugador en su ubicación real.

**Architecture:**
- `build_assets.py` compone la imagen del mapa desde pret y añade a `emerald.db` la sección de cada mapa y el rectángulo de cada sección.
- `GameData` expone `regionBox(mapGroup, mapNum)`.
- Un nuevo `HoennMap` dibuja la imagen con escala entera, medallas y pines.

**Tech Stack:** Python 3 + Pillow (assets), Compose Canvas.

**Spec:** `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md` (sección 3).

## Global Constraints

- **Fuente:** solo pret/pokeemerald, ya acreditado en `CREDITS.md`; se añade la línea del mapa de región.
- **Imagen:** `sprites/hoenn.webp` sin pérdida, a la resolución original (en píxeles GBA, sin reescalar).
- **Escala en pantalla:** siempre entera, con vecino más cercano; zoom de 1× a 3× sobre la escala que encaje.
- **Interfaz:** el mapa va dentro de un `SignWindow` (plan de coherencia visual).

## Review Focus

- Jugador dentro de un edificio, cueva o mapa sin `region_map_section` útil (`MAPSEC_NONE`, `MAPSEC_SECRET_BASE` o una sección dinámica): el pin debe quedar en un sitio razonable (su última posición conocida o la ciudad de su último Centro Pokémon), nunca en (0,0). Prueba en la tarea 2.
- Dos o más jugadores en la misma sección: los pines no se tapan por completo. Prueba en la tarea 3.
- Sección que ocupa varios tiles (rutas largas): el pin va al centro del rectángulo. Prueba en la tarea 2.
- Partida sin `mapGroup`/`mapNum` (miembro sin resumen): sin pin y sin fallo. Prueba en la tarea 3.
- Pantalla pequeña: el mapa entero debe verse a escala 1× sin recortar el ancho. Prueba en la tarea 3.

---

### Task 1: Imagen y secciones en el paquete de datos

**Files:**
- Modify: `tools/assets/build_assets.py` (en `build()`, junto al bloque de `locations`, y en `check()`)
- Modify: `app/src/main/assets/gamedata/` (generado: `emerald.db`, `sprites/hoenn.webp` y `CREDITS.md`)

**Interfaces:**
- Produces, en `emerald.db`:
  - la columna `locations.section TEXT` (identificador `MAPSEC_*`);
  - la tabla `region_sections(id TEXT PRIMARY KEY, x INTEGER, y INTEGER, w INTEGER, h INTEGER)`, en tiles de 8 px del mapa de región, desde `src/data/region_map/region_map_sections.json` (campos `x`, `y`, `width` y `height` de cada entrada);
  - `sprites/hoenn.webp`.

- [ ] **Step 1: Añade a `check()` las comprobaciones** (deben fallar antes de implementar):
  - `region_sections` tiene `MAPSEC_LITTLEROOT_TOWN` y `MAPSEC_EVER_GRANDE_CITY` con ancho y alto ≥ 1;
  - el mapa de Villa Raíz (`MAP_LITTLEROOT_TOWN`) tiene la sección `MAPSEC_LITTLEROOT_TOWN`;
  - `hoenn.webp` existe y su ancho es múltiplo de 8.
- [ ] **Step 2: Run** `python3 tools/assets/build_assets.py --check app/src/main/assets/gamedata` (el modo de comprobación que ya existe; mira `main()`) → falla con esos mensajes.
- [ ] **Step 3: Implement.**
  - **Sección de cada mapa:** se guarda en el mismo bucle que ya lee `region_map_section` de cada `map.json`.
  - **Rectángulos:** se leen de `region_map_sections.json`.
  - **Imagen:**
    - localiza en el árbol de pret los gráficos del mapa de región del PokéNav (`graphics/pokenav/region_map/`: tiles indexados, tilemap `.bin` y paleta `.pal`; lista el directorio con la API de GitHub si los nombres no coinciden);
    - compón la imagen con Pillow aplicando el tilemap: entradas de 16 bits con índice de tile y volteos;
    - recorta al área visible del mapa de región, la que pinta el PokéNav;
    - guarda el resultado en WebP sin pérdida;
    - añade la línea de crédito.
- [ ] **Step 4: Run** el build completo y luego `--check` → sin errores. Abre `hoenn.webp` y comprueba a ojo que es el mapa de Hoenn reconocible.
- [ ] **Step 5: Commit** `feat(assets): mapa de región de Hoenn y secciones por mapa`.

### Task 2: Posición en el mapa desde la partida

**Files:**
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/GameData.kt`, `app/src/main/java/dev/lockemon/game/AssetGameData.kt`
- Create: `app/src/main/java/dev/lockemon/ui/diario/MapPosition.kt`
- Test: `app/src/test/java/dev/lockemon/ui/diario/MapPositionTest.kt`, `app/src/test/java/dev/lockemon/game/AssetGameDataTest.kt`

**Interfaces:**
- Produces:
  - `data class RegionBox(val x: Int, val y: Int, val w: Int, val h: Int)`
  - `fun GameData.regionBox(mapGroup: Int, mapNum: Int): RegionBox?` como método por defecto de la interfaz, que devuelve null.
  - `fun pinTile(summary: SaveSummary?, data: GameData, last: Pair<Float, Float>?): Pair<Float, Float>?` — centro en tiles (`x + w/2f`, `y + h/2f`). Si la sección no existe o es `MAPSEC_NONE`/`MAPSEC_SECRET_BASE`/`MAPSEC_DYNAMIC`, devuelve `last`. Sin resumen, null.

- [ ] **Step 1: Write the failing tests:**
  - `AssetGameDataTest`: `regionBox` del mapa de Villa Raíz no es null.
  - `MapPositionTest` (con un `GameData` falso):
    - un rectángulo (4,10,2,1) da (5.0, 10.5);
    - una sección desconocida con `last` (3f,3f) da (3f,3f);
    - sin resumen da null.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*MapPositionTest*' --tests '*AssetGameDataTest*'` → FAIL.
- [ ] **Step 3: Implement.** `AssetGameData` carga `locations.section` y `region_sections` en mapas en memoria al abrir, como hace con `locations`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): posición de cada jugador en el mapa de región`.

### Task 3: HoennMap en el Diario

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/diario/HoennMap.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt` (sustituye `ProgressMap`)
- Delete: `app/src/main/java/dev/lockemon/ui/diario/ProgressMap.kt` cuando nada lo use
- Test: `app/src/test/java/dev/lockemon/ui/diario/HoennMapTest.kt`

**Interfaces:**
- Consumes: `pinTile` (tarea 2), `PlayerPin` y `MedalBadge` (`ui/theme/Components.kt`).
- Produces: `@Composable fun HoennMap(members: List<MemberView>, data: GameData, onPlayer: (MemberView) -> Unit, modifier: Modifier = Modifier)`, con testTags `pin-<memberId>` y `gym-<i>`.

- [ ] **Step 1: Write the failing tests:**
  - `pinsForMembersWithSave`: de dos miembros, uno con resumen y otro sin él, solo existe `pin-<conResumen>`; pulsarlo llama a `onPlayer`.
  - `overlappingPinsSeparate`: dos miembros en la misma sección tienen los centros de pin a ≥ 12 dp.
  - `eightGyms`: existen `gym-0`…`gym-7`.
  - `fitsWidthAt360`: con 360 dp de ancho, la imagen ocupa ≤ 360 dp y su escala es entera (expón la escala en semántica o en un testTag).
- [ ] **Step 2: Run** `--tests '*HoennMapTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Imagen:** escala entera máxima que quepa en el ancho, `FilterQuality.None`, y zoom de 1× a 3× con `detectTransformGestures` redondeado a entero.
  - **Gimnasios:** en las secciones de Ciudad Férrica, Pueblo Azuliza, Pueblo Lavacalda, Ciudad Petalia, Ciudad Arborada, Ciudad Calagua, Ciudad Algaria y Arrecípolis, en el orden del juego. Usa sus `MAPSEC_*`.
  - **Sellos:** `MedalBadge` en color si el jugador seleccionado (por defecto, tú) tiene esa medalla.
  - **Pines:** si se repite la posición, se reparten en círculo con un radio de 8 dp.
  - **Última posición:** se recuerda en memoria durante la sesión (`remember` por miembro) para el caso `last`.
- [ ] **Step 4: Run** → PASS, y la suite completa.
- [ ] **Step 5:** En el móvil, con la partida de PILOTO en Villa Raíz, el pin sale en Villa Raíz. Haz una captura.
- [ ] **Step 6: Commit** `feat(app): mapa real de Hoenn en el Diario` y actualiza `docs/RELEVO.md`.
