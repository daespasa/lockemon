# Fase 1: base y sala en vivo — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un grupo de amigos puede crear o unirse a una sala, jugar Pokémon Esmeralda (ES) en el emulador integrado y ver en el Diario, en directo y con sprites originales, el progreso de todos: medallas, equipo, cajas, mochila, bajas y actividad.

**Architecture:** Monorepo con tres partes. `core-gen3` es un módulo Kotlin/JVM puro que lee partidas Gen 3 y exporta equipos a Showdown, sin dependencias de Android. `app` es la app Android (Compose) con LibretroDroid + mGBA, que sube una «snapshot» a PocketBase cada vez que la partida cambia. `server` y `deploy` contienen PocketBase con migraciones y hooks (los hooks generan los eventos de la sala) y un Docker Compose desplegable tal cual en un VPS. `tools/assets` genera el paquete de datos y sprites que va dentro del APK.

**Tech Stack:** Kotlin 2.1.0, AGP 8.7.3, Gradle 8.11.1, Jetpack Compose (BOM 2024.12.01), Ktor client 3.0.3 + kotlinx.serialization 1.7.3, Room 2.6.1, LibretroDroid (JitPack) + núcleo `mgba_libretro_android`, Robolectric 4.14.1, JUnit 4.13.2. PocketBase (hooks JS, API 0.23+), Caddy 2, Docker Compose. Python 3.12 + Pillow para `tools/assets`.

**Spec:** `docs/superpowers/specs/2026-12-01-lockemon-design.md`. Diseño visual: `DESIGN.md` y `prototipos/B-Diario.dc.html`.

## Global Constraints

- Solo Android. `applicationId` y paquete raíz: `dev.lockemon`. `minSdk 26`, `compileSdk 35`, `targetSdk 35`, ABI `arm64-v8a` (más `x86_64` para el emulador de Android).
- Juego de la fase 1: Pokémon Esmeralda en español, código de juego `BPES`. La sala guarda el SHA-1 de la ROM y la app rechaza cualquier otra con un mensaje claro. El código de partida y el de datos se organizan por versión (`GameVersion.EMERALD_ES`) para poder añadir `BPEE` después.
- Ninguna ROM entra en el repo ni en el servidor. `.gitignore` ya excluye `*.gba *.nds *.3ds *.sav`; los ficheros de prueba de partida usan la extensión `.sav.bin`, y una partida real solo se usa en tests si existe la variable de entorno `LOCKEMON_TEST_SAVE`.
- Fluidez (spec 5.5): nada de WebView. Lectura de partida, red y base de datos fuera del hilo principal. La UI de Compose no se recompone mientras el emulador está en primer plano. R8 en modo completo y Baseline Profile.
- Diseño (`DESIGN.md`): papel `#F2F4EE`, tinta `#2F2A22`, ink-soft `#5E594E`, verde de acción `#3E7A34`, alerta `#D2503C`, bordes de 2 px, una sola sombra dura de 3 px desplazada, radio 12 px, Pixelify Sans 700 para títulos y números (cifras tabulares), Lexend 400/600 para texto, objetivos táctiles de 44 px como mínimo. Iconos de interfaz de Pixelarticons. Pokémon y objetos con sus sprites originales de Gen 3, escalados por enteros y sin suavizado. Botones con verbo y objeto. Frases en mayúscula inicial. Sin violeta, degradados, inclinaciones ni animaciones en bucle.
- Copias de partida en el servidor: se conservan las 10 últimas por miembro.
- Servidor: solo servicios gratuitos y autoalojados. `deploy/docker-compose.yml` funciona igual en local y en un VPS; la única diferencia es `.env` (`LOCKEMON_DOMAIN`).
- Cuentas: correo y contraseña de PocketBase. Un usuario puede estar en varias salas. Quien crea la sala es admin.
- Commits con la identidad local del repo (`daespasa`).

## Review Focus

1. **Partida vacía o sin empezar:** las dos ranuras sin firma válida, o una partida recién creada sin Pokémon. La app muestra «Partida sin empezar» y no falla ni sube nada. Test en la Task 3 (`emptySaveReportsNoValidSlot`) y en la Task 12 (`watcherIgnoresUnparseableSram`).
2. **Partida leída a medio escribir:** el emulador puede estar escribiendo la SRAM cuando la leemos. Solo se acepta una SRAM que dé el mismo hash en dos lecturas seguidas y cuyas secciones tengan las sumas de comprobación correctas. Si no, se ignora y se reintenta. Tests en la Task 3 (`corruptSectionFallsBackToOtherSlot`) y en la Task 12 (`watcherWaitsForStableSram`).
3. **ROM equivocada:** la versión inglesa, un hack o una Esmeralda modificada. Se rechaza al importar con «Esta ROM no es la de la sala (Esmeralda en español)». Test en la Task 12 (`importRejectsWrongSha1`).
4. **Sin conexión al guardar:** la snapshot se guarda en cola local y se sube al volver la red. Si hay varias pendientes, solo se sube la más reciente. Test en la Task 13 (`offlineQueueKeepsOnlyNewest`).
5. **Huevos y Pokémon intercambiados:** un huevo en el equipo no cuenta como captura ni como baja y se muestra como huevo. Un Pokémon con otro ID de entrenador no cuenta como captura. Tests en la Task 4 (`eggFlagDecoded`) y en la Task 9 (`eggIsNotCaptureOrDeath`, `tradedIsNotCapture`).

---

## Estructura de ficheros

```
settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml, gradlew…
core-gen3/                      Kotlin/JVM, sin Android
  src/main/kotlin/dev/lockemon/gen3/
    Charset.kt                  texto Gen 3 internacional ↔ String
    SaveFile.kt                 ranuras, secciones, checksums, bloques, reescritura
    PokemonCodec.kt             estructura de 100/80 bytes: cifrado, orden, checksum
    Model.kt                    data classes del resumen (SaveSummary, PartyMon…)
    SaveReader.kt               SaveFile → SaveSummary (offsets de Esmeralda)
    Growth.kt                   nivel a partir de experiencia (6 curvas)
    GameData.kt                 interfaz de búsqueda de nombres y datos
    ShowdownExport.kt           equipo → texto de Showdown
  src/test/kotlin/…             tests + SaveBuilder.kt (fabrica partidas sintéticas)
app/                            Android
  src/main/java/dev/lockemon/
    data/ (PocketBaseClient, AuthRepository, RoomRepository, SnapshotUploader, LocalDb)
    game/ (RomImporter, EmulatorScreen, SaveWatcher, AssetGameData)
    ui/theme/ (Tokens, Type, Components)  ui/diario/  ui/partida/  ui/auth/  ui/sala/  ui/ajustes/
  src/main/assets/gamedata/     emerald.db + sprites (generados, no a mano)
  src/main/jniLibs/             núcleo mGBA (descargado por script, gitignored)
baselineprofile/, benchmark/    Baseline Profile y Macrobenchmark
server/pb_migrations/*.js, server/pb_hooks/*.pb.js, server/tests/test_api.py
deploy/docker-compose.yml, deploy/Caddyfile, deploy/.env.example, deploy/README.md
tools/setup-android.sh, tools/fetch-core.sh, tools/assets/build_assets.py
```

---

### Task 1: Toolchain y esqueleto del proyecto

**Files:**
- Create: `tools/setup-android.sh`, `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `core-gen3/build.gradle.kts`, `core-gen3/src/test/kotlin/dev/lockemon/gen3/SmokeTest.kt`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/dev/lockemon/MainActivity.kt`
- Modify: `.gitignore` (añadir `local.properties`, `.gradle/`, `build/`, `app/src/main/jniLibs/`)

**Interfaces:**
- Produces: módulos `:core-gen3` (plugin `kotlin("jvm")`, toolchain 17) y `:app` (depende de `:core-gen3`). Catálogo `libs` con las versiones de Tech Stack.

- [ ] **Step 1:** `tools/setup-android.sh` instala en `~/Android/Sdk` las command-line tools y `platform-tools`, `platforms;android-35` y `build-tools;35.0.0`, acepta las licencias y escribe `local.properties` con `sdk.dir`. Debe poder ejecutarse dos veces sin error. Ejecutar: `bash tools/setup-android.sh`. Resultado esperado: termina con `sdk listo en ~/Android/Sdk`.
- [ ] **Step 2:** Generar el wrapper de Gradle 8.11.1: descargar la distribución una vez en `/tmp` y ejecutar `gradle wrapper --gradle-version 8.11.1`. Commitear `gradlew`, `gradlew.bat` y `gradle/wrapper/`.
- [ ] **Step 3:** Escribir el test humo `SmokeTest.kt` con `assertEquals(4, 2 + 2)` y `MainActivity` con un `Text("Lockemon")` en Compose.
- [ ] **Step 4:** Ejecutar `./gradlew :core-gen3:test :app:assembleDebug`. Resultado esperado: `BUILD SUCCESSFUL`.
- [ ] **Step 5:** Commit `chore: esqueleto Android + core-gen3 y toolchain`.

### Task 2: Texto Gen 3 (tabla internacional)

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/Charset.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/CharsetTest.kt`

**Interfaces:**
- Produces: `object Gen3Charset { fun decode(bytes: ByteArray, offset: Int, maxLen: Int): String; fun encode(text: String, maxLen: Int): ByteArray }`. `0xFF` termina la cadena y `encode` rellena con `0xFF` hasta `maxLen`.

- [ ] **Step 1: Escribir los tests que fallan**

```kotlin
@Test fun decodesSpanishNickname() {
    val b = byteArrayOf(0x14, 0xD5.toByte(), 0xE2.toByte(), 0xD8.toByte(), 0x27, 0xFF.toByte())
    assertEquals("Ñandú", Gen3Charset.decode(b, 0, 10))
}
@Test fun roundTripsAccentsAndPunctuation() {
    val s = "¿Ñandú? ¡Sí!"
    assertEquals(s, Gen3Charset.decode(Gen3Charset.encode(s, 12), 0, 12))
}
@Test fun stopsAtTerminator() {
    assertEquals("AB", Gen3Charset.decode(byteArrayOf(0xBB.toByte(), 0xBC.toByte(), 0xFF.toByte(), 0xBB.toByte()), 0, 4))
}
@Test fun encodePadsWithFF() {
    assertArrayEquals(byteArrayOf(0xBB.toByte(), 0xFF.toByte(), 0xFF.toByte()), Gen3Charset.encode("A", 3))
}
```

Tabla de referencia: Bulbapedia, «Character encoding (Generation III)», variante internacional. Valores fijos de la tabla internacional: `0x00` espacio, `0xA1..0xAA` «0»–«9», `0xBB..0xD4` «A»–«Z», `0xD5..0xEE` «a»–«z», `0xAB` «!», `0xAC` «?», `0xAD` «.», `0xAE` «-», `0xB8` «,», `0xBA` «/», `0xB5` «♂», `0xB6` «♀», `0x51` «¿», `0x52` «¡», `0x14` «Ñ», `0x29` «ñ», `0x02` «Á», `0x06` «É», `0x0E` «Ó», `0x12` «Ú», `0x17` «á», `0x1B` «é», `0x23` «ó», `0x27` «ú». La í minúscula y el resto de acentuadas salen de la misma tabla.

- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*CharsetTest*'`. Resultado esperado: FAIL (`Gen3Charset` no existe).
- [ ] **Step 3:** Implementar `Gen3Charset` con dos mapas construidos desde la tabla completa. Un carácter sin código se codifica como `0xAC` («?»).
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(core): texto Gen 3 internacional`.

### Task 3: Contenedor de la partida (ranuras, secciones, checksums)

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/SaveFile.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/SaveFileTest.kt`, `core-gen3/src/test/kotlin/dev/lockemon/gen3/SaveBuilder.kt`

**Interfaces:**
- Produces:
  - `class SaveFile private constructor(...) { val saveIndex: Long; val block2: ByteArray; val block1: ByteArray; val storage: ByteArray; fun withBlocks(block1: ByteArray = this.block1, block2: ByteArray = this.block2, storage: ByteArray = this.storage): ByteArray; companion object { fun parse(sram: ByteArray): SaveFile? } }`
  - `withBlocks` devuelve una SRAM completa de 128 KiB. Escribe en la ranura **no** activa con `saveIndex + 1` y recalcula las sumas de comprobación, igual que hace el juego. La ranura antigua queda intacta como respaldo.
  - `SaveBuilder` (solo tests): `fun build(block1: ByteArray, block2: ByteArray, storage: ByteArray, saveIndex: Long = 1, slot: Int = 0): ByteArray`.

Valores fijos (Esmeralda):
- Tamaño de la SRAM: `0x20000`. Ranura A en `0x0000`, ranura B en `0xE000`. Cada ranura tiene 14 secciones de `0x1000` en un orden rotado cualquiera.
- Pie de sección: id `u16` en `0xFF4`, checksum `u16` en `0xFF6`, firma `u32` `0x08012025` en `0xFF8` y saveIndex `u32` en `0xFFC`.
- Bytes útiles por id de sección: 0 → 3884; 1, 2 y 3 → 3968; 4 → 3848; 5 a 12 → 3968; 13 → 2000.
- Checksum: suma `u32` little-endian de los bytes útiles y después `((sum ushr 16) + (sum and 0xFFFF)) and 0xFFFF`.
- `block2` es la sección 0. `block1` son las secciones 1 a 4 concatenadas. `storage` son las secciones 5 a 13 concatenadas.
- Ranura activa: la que tiene las 14 secciones válidas (firma y checksum correctos) y el `saveIndex` más alto. Si ninguna es válida, `parse` devuelve `null`.

- [ ] **Step 1: Escribir los tests que fallan:** `roundTripBlocks` (construir con SaveBuilder, `parse` y comparar los tres bloques), `picksHigherSaveIndex` (ranura A con índice 5 y B con 6, debe elegir B), `corruptSectionFallsBackToOtherSlot` (B con índice mayor pero un byte de la sección 2 alterado, debe elegir A), `emptySaveReportsNoValidSlot` (`ByteArray(0x20000) { 0xFF.toByte() }` → `null`) y `withBlocksWritesInactiveSlotAndBumpsIndex` (tras `withBlocks`, `parse` devuelve el índice +1 y los bytes nuevos).
- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*SaveFileTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `SaveFile.parse` y `withBlocks`, y `SaveBuilder` en tests, con los valores de arriba.
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(core): contenedor de partida Gen 3`.

### Task 4: Estructura de Pokémon

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/PokemonCodec.kt`, `core-gen3/src/main/kotlin/dev/lockemon/gen3/Model.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/PokemonCodecTest.kt`

**Interfaces:**
- Produces (en `Model.kt`):

```kotlin
data class Stats(val hp: Int, val atk: Int, val def: Int, val spe: Int, val spa: Int, val spd: Int)
data class Pokemon(
    val pid: Long, val otId: Long, val nickname: String, val otName: String,
    val species: Int /* índice interno Gen 3 */, val heldItem: Int, val experience: Long,
    val friendship: Int, val moves: List<Int>, val pp: List<Int>, val evs: Stats, val ivs: Stats,
    val isEgg: Boolean, val abilitySlot: Int, val metLocation: Int,
    val level: Int?, val currentHp: Int?, val maxHp: Int?, val stats: Stats?   // null en Pokémon de caja
) { val nature: Int get() = (pid % 25).toInt() }
```

- `object PokemonCodec { fun decode(bytes: ByteArray, offset: Int, party: Boolean): Pokemon?; fun encode(p: Pokemon, party: Boolean): ByteArray }`. `decode` devuelve `null` si la especie es 0 o el checksum no cuadra.

Valores fijos:
- Cabecera:
  - PID `u32` en `0x00`, OTID `u32` en `0x04`, apodo de 10 bytes en `0x08`, nombre del entrenador original (7 bytes) en `0x14`.
  - Checksum `u16` en `0x1C`: suma `u16` de los 48 bytes descifrados, truncada a 16 bits.
  - Datos de 48 bytes en `0x20`.
- Cifrado: XOR de cada `u32` de los datos con `pid xor otId`.
- Orden de las cuatro subestructuras de 12 bytes (Crecimiento, Ataques, EVs, Varios) según `pid % 24`: `GAEM GAME GEAM GEMA GMAE GMEA AGEM AGME AEGM AEMG AMGE AMEG EGAM EGMA EAGM EAMG EMGA EMAG MGAE MGEA MAGE MAEG MEGA MEAG`.
- Crecimiento: especie `u16` en +0, objeto `u16` en +2, experiencia `u32` en +4, amistad en +9.
- Ataques: cuatro movimientos `u16` en +0..+7 y cuatro PP en +8..+11.
- EVs: bytes +0..+5 en el orden PS, Ataque, Defensa, Velocidad, Ataque especial, Defensa especial.
- Varios:
  - lugar de captura en +1;
  - `u32` en +4 con los IV de 5 bits en el mismo orden desde el bit 0, huevo en el bit 30 y habilidad en el bit 31.
- Bloque extra del equipo (100 bytes):
  - nivel en `0x54`, PS actuales en `0x56`, PS máximos en `0x58`;
  - estadísticas en `0x5A`, `0x5C`, `0x5E`, `0x60` y `0x62`: Ataque, Defensa, Velocidad, Ataque especial y Defensa especial.

- [ ] **Step 1: Escribir los tests que fallan:**
  - `roundTripParty` y `roundTripBox`: `encode` y luego `decode` dan el mismo `Pokemon`. Usar un PID cuyo `% 24` sea 13, para probar un orden que no sea el identidad.
  - `eggFlagDecoded`.
  - `badChecksumReturnsNull`.
  - `natureFromPid`: el PID `0x0000_0019` tiene naturaleza 0 (Fuerte).
- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*PokemonCodecTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `PokemonCodec`.
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(core): codec de Pokémon Gen 3`.

### Task 5: Resumen de la partida (Esmeralda)

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/SaveReader.kt`, `core-gen3/src/main/kotlin/dev/lockemon/gen3/Growth.kt`, `core-gen3/src/main/kotlin/dev/lockemon/gen3/GameData.kt`
- Modify: `core-gen3/src/main/kotlin/dev/lockemon/gen3/Model.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/SaveReaderTest.kt`, `core-gen3/src/test/kotlin/dev/lockemon/gen3/RealSaveTest.kt`

**Interfaces:**
- Consumes: `SaveFile`, `PokemonCodec`, `Gen3Charset`.
- Produces:

```kotlin
enum class GameVersion(val gameCode: String) { EMERALD_ES("BPES") }
data class BagSlot(val item: Int, val quantity: Int)
data class SaveSummary(
    val version: GameVersion, val trainerName: String, val trainerId: Int, val secretId: Int,
    val playSeconds: Long, val money: Long, val badges: Int /* 0..8 */, val pokedexOwned: Int,
    val mapGroup: Int, val mapNum: Int,
    val party: List<Pokemon>, val boxes: List<List<Pokemon?>> /* 14 × 30 */, val boxNames: List<String>,
    val bag: Map<String, List<BagSlot>> /* "items","key","balls","tms","berries" */
)
object SaveReader { fun read(sram: ByteArray, version: GameVersion, growth: (species: Int) -> GrowthRate): SaveSummary? }
enum class GrowthRate { ERRATIC, FAST, MEDIUM_FAST, MEDIUM_SLOW, SLOW, FLUCTUATING; fun levelFor(exp: Long): Int }
interface GameData {
    fun species(internalId: Int): SpeciesInfo?
    fun item(gen3Id: Int): ItemInfo?
    fun move(id: Int): MoveInfo?
    fun ability(id: Int): AbilityInfo?
    fun locationName(mapGroup: Int, mapNum: Int): String?
}
data class SpeciesInfo(val internalId: Int, val nationalId: Int, val nameEs: String, val nameEn: String, val types: List<String>, val growthRate: GrowthRate, val abilityIds: List<Int>)
data class ItemInfo(val gen3Id: Int, val nameEs: String, val nameEn: String, val sprite: String)
data class MoveInfo(val id: Int, val nameEs: String, val nameEn: String)
data class AbilityInfo(val id: Int, val nameEs: String, val nameEn: String)
```

Valores fijos (desplazamientos de Esmeralda):
- `block2`:
  - nombre del entrenador en `0x00` (7 bytes), ID de entrenador `u16` en `0x0A`, ID secreto `u16` en `0x0C`;
  - tiempo de juego en `0x0E`: horas `u16`, minutos `u8`, segundos `u8`;
  - Pokémon capturados: bits del Pokédex en `0x28` (49 bytes), contar bits a 1;
  - clave de seguridad `u32` en `0xAC`.
- `block1`:
  - grupo de mapa en `0x04` y número de mapa en `0x05`;
  - tamaño del equipo `u32` en `0x234` y equipo en `0x238` (6 × 100 bytes);
  - dinero `u32` en `0x490`, con XOR de la clave de seguridad;
  - bolsillos con huecos de `u16` objeto + `u16` cantidad, y la cantidad con XOR de `clave and 0xFFFF`: objetos en `0x560` (30 huecos), objetos clave en `0x5D8` (30), Poké Balls en `0x650` (16), MT y MO en `0x690` (64), bayas en `0x790` (46);
  - flags en `0x1270`: el flag *n* está en el byte `n/8`, bit `n%8`. Las medallas 1 a 8 son los flags `0x867` a `0x86E`.
- `storage`: caja actual `u32` en `0x0000`, Pokémon de caja en `0x0004` (14 × 30 × 80 bytes), nombres de caja en `0x8344` (14 × 9 bytes).
- Nivel en caja: `growth(species).levelFor(experience)`, con las fórmulas estándar de las seis curvas y tope en 100.

- [ ] **Step 1: Escribir los tests que fallan:**
  - `readsTrainerBadgesMoneyAndBag`: con SaveBuilder, poner las medallas 1 a 4, dinero 3150 cifrado con la clave `0x12345678` y 5 Pociones (`item=13`). Comprobar `badges == 4`, `money == 3150L` y `bag["items"]!![0] == BagSlot(13, 5)`.
  - `readsPartyAndBoxes`: dos Pokémon en el equipo y uno en la caja 2, hueco 5.
  - `boxLevelFromExperience`: `GrowthRate.MEDIUM_FAST.levelFor(27000) == 30`.
  - `RealSaveTest.readsRealSaveIfProvided`: si `System.getenv("LOCKEMON_TEST_SAVE")` existe, lee esa partida y comprueba que `party` no está vacío y que `badges` está entre 0 y 8. Si no existe, el test se salta con `Assume.assumeTrue`.
- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*SaveReaderTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `SaveReader.read`, `GrowthRate.levelFor` y la interfaz `GameData`.
- [ ] **Step 4:** `./gradlew :core-gen3:test`. Resultado esperado: PASS. Si el usuario tiene una partida, ejecutar también `LOCKEMON_TEST_SAVE=~/ruta/esmeralda.sav ./gradlew :core-gen3:test --tests '*RealSaveTest*'`. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(core): resumen de partida de Esmeralda`.

### Task 6: Exportar a Showdown

**Files:**
- Create: `core-gen3/src/main/kotlin/dev/lockemon/gen3/ShowdownExport.kt`
- Test: `core-gen3/src/test/kotlin/dev/lockemon/gen3/ShowdownExportTest.kt`

**Interfaces:**
- Consumes: `Pokemon`, `GameData`.
- Produces: `object ShowdownExport { fun team(party: List<Pokemon>, data: GameData): String }`. Se excluyen los huevos. Formato por Pokémon:
  - `Apodo (Especie EN) @ Objeto EN`. Sin objeto, se omite `@ …`; si el apodo coincide con la especie, solo la especie.
  - `Ability: X`
  - `Level: N`
  - `EVs: …`, con solo los valores distintos de 0 y en el orden HP / Atk / Def / SpA / SpD / Spe.
  - `<Naturaleza EN> Nature`
  - `IVs: …`, con solo los valores distintos de 31.
  - `- Movimiento EN`, uno por línea.
  - Los Pokémon se separan con una línea en blanco.
  - Naturalezas en orden: Hardy, Lonely, Brave, Adamant, Naughty, Bold, Docile, Relaxed, Impish, Lax, Timid, Hasty, Serious, Jolly, Naive, Modest, Mild, Quiet, Bashful, Rash, Calm, Gentle, Sassy, Careful, Quirky.

- [ ] **Step 1: Escribir el test que falla** `exportsCombusken`. Con un `FakeGameData` y un Combusken nivel 31 apodado «Brasa», con Carbón, naturaleza Naive, EVs de 12 en Atk y 8 en Spe, IVs de 31 salvo SpA 20, y movimientos Double Kick, Ember, Peck y Bulk Up, la salida debe ser exactamente:

```
Brasa (Combusken) @ Charcoal
Ability: Blaze
Level: 31
EVs: 12 Atk / 8 Spe
Naive Nature
IVs: 20 SpA
- Double Kick
- Ember
- Peck
- Bulk Up
```

- [ ] **Step 2:** `./gradlew :core-gen3:test --tests '*ShowdownExportTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `ShowdownExport.team`.
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(core): exportar equipo a Showdown`.

### Task 7: Paquete de datos y sprites de Esmeralda

**Files:**
- Create: `tools/assets/build_assets.py`, `tools/assets/README.md`
- Output (commiteado): `app/src/main/assets/gamedata/emerald.db`, `app/src/main/assets/gamedata/sprites/{pokemon,pokemon-shiny,box,items}/*.webp`, `app/src/main/assets/gamedata/CREDITS.md`

**Interfaces:**
- Produces: SQLite `emerald.db` con estas tablas:
  - `species(internal_id PK, national_id, name_es, name_en, type1, type2, growth_rate, ability1, ability2)`;
  - `items(gen3_id PK, name_es, name_en, sprite)`;
  - `moves(id PK, name_es, name_en, type)`;
  - `abilities(id PK, name_es, name_en)`;
  - `locations(map_group, map_num, name_es, PK(map_group, map_num))`.
  - Los sprites se nombran por `national_id` (Pokémon) o por `sprite` (objetos).
  - `growth_rate` usa los nombres del enum `GrowthRate`.

Fuentes (con caché en `tools/assets/.cache/`, gitignored):
- **Datos:** el CSV de PokeAPI (`github.com/PokeAPI/pokeapi`, `data/v2/csv`), sin llamar a la API en vivo. Nombres en español con `local_language_id = 7` e inglés con `9`, filtrados a la generación 3.
- **Índices internos:**
  - especie interna → nacional: tabla `sSpeciesToNationalPokedexNum` de `pret/pokeemerald` (`src/pokemon.c`, constantes de `include/constants/species.h`);
  - objeto Gen 3 → PokeAPI: emparejar `include/constants/items.h` (`ITEM_POTION` → `potion`);
  - mapa → nombre: `data/maps/map_groups.json` y `region_map_section` de cada `map.json`, emparejados con las localizaciones de PokeAPI. Si no hay nombre en español, se usa el inglés.
- **Sprites:** `PokeAPI/sprites`: `sprites/pokemon/versions/generation-iii/emerald/{id}.png` y la carpeta `shiny/`, el icono de caja de la generación 3 si existe (si no, el de `generation-vii/icons`) y `sprites/items/{nombre}.png`. Conversión a WebP sin pérdida a tamaño original; el escalado se hace en la app.

- [ ] **Step 1:** Escribir `build_assets.py` (solo biblioteca estándar + Pillow) con dos modos: `--out app/src/main/assets/gamedata` y `--check`. `--check` falla con código distinto de 0 si hay menos de 386 especies, si falta alguna especie nacional del 1 al 386 en `species`, si hay menos de 340 objetos con nombre en español, si falta algún sprite referenciado o si `locations` no tiene la Ruta 118.
- [ ] **Step 2:** Ejecutar `python3 tools/assets/build_assets.py --out app/src/main/assets/gamedata && python3 tools/assets/build_assets.py --check`. Resultado esperado: `check OK` y el tamaño total de los sprites por debajo de 6 MB.
- [ ] **Step 3:** `CREDITS.md` generado con PokeAPI, PokeAPI/sprites, pret/pokeemerald y Pixelarticons, con sus licencias y enlaces.
- [ ] **Step 4:** Commit `feat(assets): datos y sprites de Esmeralda`.

### Task 8: Servidor: PocketBase, colecciones y despliegue

**Files:**
- Create: `deploy/docker-compose.yml`, `deploy/Caddyfile`, `deploy/.env.example`, `deploy/README.md`, `server/Dockerfile`, `server/pb_migrations/1_init.js`, `server/tests/test_api.py`

**Interfaces:**
- Produces (colecciones):
  - `users` (auth): `name` text, `color` text hex.
  - `rooms`: `name`, `game` select con el valor `emerald-es`, `rom_sha1`, `invite_code` (6 caracteres, único), `owner` → users, `admins` → users (varios), `graveyard_box` number (por defecto 14).
  - `members`: `room` → rooms, `user` → users (par único `room`+`user`), `emulator_mode` select (`integrated` o `external`), `dead_pids` json (por defecto `[]`), `badges` number.
  - `snapshots`: `member` → members, `summary` json (`SaveSummary` serializado), `sav` file (máximo 256 KB), `created`.
  - `events`: `room` → rooms, `member` → members, `kind` select (`badge`, `death`, `capture`, `joined`), `payload` json, `created`.
- Reglas de acceso:
  - un usuario lee `rooms`, `members`, `snapshots` y `events` solo de las salas donde es miembro;
  - crea `snapshots` solo de su propio `member`;
  - `events` no se crean desde el cliente, solo desde los hooks;
  - unirse a una sala se hace con `POST /api/lockemon/join` y el `invite_code`; ese endpoint vive en un hook de la Task 9.
- `docker-compose.yml`: servicios `pocketbase` (imagen construida desde `server/Dockerfile`, que fija una versión de PocketBase en `ARG PB_VERSION`, monta `server/pb_migrations` y `server/pb_hooks`, y guarda los datos en el volumen `pb_data`) y `caddy` (puertos 80 y 443, `Caddyfile` con `{$LOCKEMON_DOMAIN}` hacia `pocketbase:8090`). En local, `LOCKEMON_DOMAIN=localhost` y Caddy sirve con certificado interno; el móvil entra por la IP de la red local en `:8090`, que también se publica.

- [ ] **Step 1: Escribir los tests de integración que fallan** en `server/tests/test_api.py` (solo `unittest` y `urllib`). Base URL por `LOCKEMON_API`, por defecto `http://localhost:8090`. Tests:
  - `test_non_member_cannot_read_room_events`;
  - `test_member_reads_own_room`;
  - `test_cannot_create_snapshot_for_other_member`;
  - `test_client_cannot_create_events`.
  - Los tests crean sus usuarios y salas con el superusuario de `.env` (`PB_ADMIN_EMAIL`, `PB_ADMIN_PASSWORD`).
- [ ] **Step 2:** `cd deploy && cp .env.example .env && docker compose up -d --build && python3 -m unittest discover -s ../server/tests -v`. Resultado esperado: FAIL (no hay colecciones).
- [ ] **Step 3:** Escribir `1_init.js` con las colecciones y reglas de arriba.
- [ ] **Step 4:** `docker compose restart pocketbase` y repetir los tests. Resultado esperado: PASS.
- [ ] **Step 5:** `deploy/README.md`: cómo arrancar en local, cómo exponer a amigos con Cloudflare Tunnel o Tailscale, y cómo desplegar en un VPS (copiar `deploy/` y `server/`, rellenar `.env` y ejecutar `docker compose up -d`). Commit `feat(server): PocketBase con colecciones y Compose desplegable`.

### Task 9: Servidor: unirse a sala y eventos desde snapshots

**Files:**
- Create: `server/pb_hooks/join.pb.js`, `server/pb_hooks/snapshots.pb.js`
- Modify: `server/tests/test_api.py`

**Interfaces:**
- Consumes: las colecciones de la Task 8.
- Produces:
  - `POST /api/lockemon/join` con `{ "invite_code": "ABC123" }`. Con usuario autenticado, crea el `member` (o devuelve el existente) y un evento `joined`. Responde `{ "room": id, "member": id }`, o 404 si el código no existe.
  - Hook tras crear un `snapshot`: compara con la snapshot anterior del mismo miembro y crea eventos:
    - `badge` por cada medalla nueva, con `{ "badge": n }`;
    - `capture` por cada PID que no estaba en la snapshot anterior (equipo y cajas), no es huevo y tiene `otId == trainerId + secretId * 65536` (es decir, no es intercambiado), con `{ "species": internalId, "nickname" }`;
    - `death` por cada PID del equipo anterior que no esté ya en `dead_pids` y que ahora tenga `currentHp == 0` en el equipo, esté en la caja `graveyard_box` o no aparezca ni en el equipo ni en las cajas, con `{ "pid", "species", "nickname" }`. Se añade a `dead_pids` y nunca se repite.
  - La primera snapshot de un miembro no genera eventos.
  - Tras crear la snapshot, el hook borra las anteriores de ese miembro más allá de las 10 últimas.
  - Los huevos se ignoran en captura y en baja.

- [ ] **Step 1: Escribir los tests que fallan:**
  - `test_join_with_code_creates_member_and_event`;
  - `test_join_unknown_code_404`;
  - `test_new_badges_create_events`, de 3 a 5 medallas: dos eventos, `badge` 4 y 5;
  - `test_fainted_party_member_is_death_once`: la misma baja en dos snapshots seguidas solo da un evento;
  - `test_moved_to_graveyard_box_is_death`;
  - `test_released_is_death`;
  - `test_eggIsNotCaptureOrDeath`;
  - `test_tradedIsNotCapture`;
  - `test_keeps_last_10_snapshots`.
- [ ] **Step 2:** `python3 -m unittest discover -s server/tests -v`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar los dos hooks (API de hooks de PocketBase 0.23+: `routerAdd`, `onRecordAfterCreateSuccess`).
- [ ] **Step 4:** `docker compose restart pocketbase` y repetir. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(server): unirse por código y eventos de sala`.

### Task 10: App: cliente de PocketBase, cuentas y salas

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/PocketBaseClient.kt`, `AuthRepository.kt`, `RoomRepository.kt`, `LocalDb.kt`
- Test: `app/src/test/java/dev/lockemon/data/RoomRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `class PocketBaseClient(baseUrl: String, engine: HttpClientEngine)`:
    - `suspend fun authWithPassword(email: String, password: String): Session`;
    - `suspend fun register(email: String, password: String, name: String)`;
    - `suspend fun <T> list(collection: String, filter: String, serializer: KSerializer<T>): List<T>`;
    - `suspend fun create(collection: String, body: JsonObject, file: Pair<String, ByteArray>? = null): JsonObject`;
    - `suspend fun post(path: String, body: JsonObject): JsonObject`;
    - `fun subscribe(topics: List<String>): Flow<RealtimeEvent>`: SSE sobre `/api/realtime`, con reconexión exponencial hasta 30 s.
  - `class RoomRepository(pb: PocketBaseClient, db: LocalDb)`:
    - `fun room(roomId: String): Flow<RoomState>`: emite primero lo que hay en Room y después cada cambio en tiempo real;
    - `suspend fun create(name: String, romSha1: String): String`;
    - `suspend fun join(code: String): String`.
  - `data class RoomState(val room: RoomDto, val members: List<MemberView>, val events: List<EventDto>)`.
  - `data class MemberView(val memberId: String, val name: String, val color: String, val isMe: Boolean, val badges: Int, val summary: SaveSummary?, val deadPids: List<Long>)`.
  - La sesión se guarda en `EncryptedSharedPreferences`.
  - `SaveSummary` se serializa con kotlinx.serialization; añadir `@Serializable` a los modelos de `core-gen3` y el plugin de serialización a ese módulo.

- [ ] **Step 1: Escribir los tests que fallan** con Ktor `MockEngine` y Room en memoria (Robolectric):
  - `roomEmitsCachedThenRemote`;
  - `realtimeEventAppendsToEvents`;
  - `joinPostsInviteCode`: comprueba la ruta `/api/lockemon/join` y el cuerpo.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*RoomRepositoryTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar el cliente, los repositorios y `LocalDb` (entidades de Room con la última `RoomState` serializada por sala).
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(app): cliente PocketBase, cuentas y salas`.

### Task 11: App: sistema de diseño en Compose

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/theme/Tokens.kt`, `Type.kt`, `Components.kt`, `PixelIcons.kt`, `Sprites.kt`; `app/src/main/res/font/pixelify_sans_bold.ttf`, `lexend_regular.ttf`, `lexend_semibold.ttf`
- Test: `app/src/test/java/dev/lockemon/ui/theme/ComponentsTest.kt`

**Interfaces:**
- Produces:
  - `object Ink` con los colores de `DESIGN.md` (`paper`, `surface`, `ink`, `inkSoft`, `route`, `alert`, `marker`, `note`, los del mapa y los de los marcapáginas);
  - `LockemonTheme {}`;
  - componentes:
    - `@Composable fun InkButton(text: String, onClick: () -> Unit, primary: Boolean = false, enabled: Boolean = true)`: borde de 2 px, sombra dura de 3 px que baja a 1 px y desplaza el botón 2 px al pulsar;
    - `Bookmarks(items: List<Bookmark>, selected: Int, onSelect: (Int) -> Unit)`;
    - `IndexTabs(...)`, `Line {}`, `StickyNote {}`, `InkSwitch(...)`;
    - `PlayerPin(initial: Char, color: Color, isMe: Boolean)`;
    - `MedalBadge(index: Int, got: Boolean)`: los bitmaps 8×8 del prototipo;
    - `PokemonSprite(nationalId: Int, shiny: Boolean = false, sizeDp: Int)` e `ItemSprite(sprite: String, sizeDp: Int)`: cargan el WebP de `assets/gamedata`, escalan por un múltiplo entero con `FilterQuality.None` y guardan un `LruCache` de `ImageBitmap`.
  - `PixelIcons`: los paths de Pixelarticons usados en el prototipo, como `ImageVector`.
  - Las fuentes se incluyen en el APK, no se descargan.

- [ ] **Step 1: Escribir los tests que fallan** (Robolectric + `createComposeRule`):
  - `inkButtonHas44dpMinimumTouchTarget`;
  - `bookmarksMarkSelected`: semántica `selected`;
  - `pokemonSpriteUsesNearestNeighbour`: `FilterQuality.None` en el painter.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*ComponentsTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar los tokens y los componentes.
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(app): sistema de diseño Diario en Compose`.

### Task 12: App: importar ROM y emulador integrado

**Files:**
- Create: `tools/fetch-core.sh`, `app/src/main/java/dev/lockemon/game/RomImporter.kt`, `SaveWatcher.kt`, `EmulatorScreen.kt`
- Test: `app/src/test/java/dev/lockemon/game/RomImporterTest.kt`, `SaveWatcherTest.kt`

**Interfaces:**
- Consumes: `SaveFile.parse` y `SaveReader.read`.
- Produces:
  - `tools/fetch-core.sh`: descarga `mgba_libretro_android.so` de `https://buildbot.libretro.com/nightly/android/latest/{arm64-v8a,x86_64}/mgba_libretro_android.so.zip` y lo coloca en `app/src/main/jniLibs/<abi>/libmgba_libretro_android.so`.
  - `class RomImporter(context: Context) { suspend fun import(uri: Uri, expectedSha1: String): ImportResult }` con `sealed interface ImportResult { data class Ok(val file: File) ; data class WrongRom(val sha1: String) ; data object NotGba }`. La ROM se copia a `filesDir/roms/<sha1>.gba`. Comprueba el código de juego en `0xAC` (`BPES`) y el SHA-1. El mensaje de `WrongRom` en la UI es «Esta ROM no es la de la sala (Esmeralda en español)».
  - `class SaveWatcher(read: suspend () -> ByteArray?, clock: TimeSource, pollMs: Long = 2000)`, con `fun changes(): Flow<ByteArray>`:
    - emite una SRAM solo si dos lecturas seguidas tienen el mismo SHA-1, distinto del último emitido, y `SaveFile.parse` no devuelve `null`;
    - nunca lee en el hilo principal.
  - `EmulatorScreen(romFile: File, sramFile: File, onExit: () -> Unit)`:
    - `GLRetroView` de LibretroDroid (fijar en `libs.versions.toml` la última versión publicada en JitPack y anotarla), con núcleo `libmgba_libretro_android.so`;
    - la SRAM inicial sale de `sramFile`;
    - `SaveWatcher` lee `retroView.serializeSRAM()`, y cada SRAM emitida se escribe atómicamente en `sramFile` (fichero temporal + renombrado) y se pasa a `SnapshotUploader` (Task 13);
    - al pausar se fuerza una lectura;
    - controles táctiles en una capa aparte y soporte de mando;
    - los trucos del núcleo quedan desactivados (no se exponen).

- [ ] **Step 1: Escribir los tests que fallan:**
  - `importRejectsWrongSha1`;
  - `importRejectsNonGba`;
  - `importCopiesValidRom`: con una ROM falsa de 512 bytes con `BPES` en `0xAC` y su SHA-1;
  - `watcherWaitsForStableSram`: la primera lectura A y la segunda B no emiten; B y B emiten B;
  - `watcherIgnoresUnparseableSram`: una SRAM de `0xFF` estable no emite;
  - `watcherSkipsUnchanged`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*RomImporterTest*' --tests '*SaveWatcherTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `RomImporter`, `SaveWatcher`, `EmulatorScreen` y `tools/fetch-core.sh`.
- [ ] **Step 4:** Mismo comando, resultado esperado PASS. Después, en un dispositivo: `bash tools/fetch-core.sh && ./gradlew :app:installDebug`, importar una ROM de Esmeralda ES, jugar hasta guardar y comprobar que en `adb logcat -s SaveWatcher` aparece `emitida` una sola vez por guardado.
- [ ] **Step 5:** Commit `feat(app): importar ROM y emulador integrado`.

### Task 13: App: subir snapshots con cola sin conexión

**Files:**
- Create: `app/src/main/java/dev/lockemon/data/SnapshotUploader.kt`
- Test: `app/src/test/java/dev/lockemon/data/SnapshotUploaderTest.kt`

**Interfaces:**
- Consumes: `PocketBaseClient.create`, `SaveReader.read`, `SaveWatcher.changes()`.
- Produces: `class SnapshotUploader(pb: PocketBaseClient, db: LocalDb, memberId: String)` con `suspend fun offer(sram: ByteArray)` y `suspend fun flush()`.
  - `offer` lee el resumen en `Dispatchers.Default`, guarda en Room una única fila pendiente por miembro (sustituyendo la anterior) e intenta `flush`.
  - `flush` sube `summary` y `sav` a `snapshots` y borra la fila pendiente si sale bien.
  - Un `WorkManager` con restricción de red llama a `flush` cuando vuelve la conexión.

- [ ] **Step 1: Escribir los tests que fallan:**
  - `uploadsSummaryAndSav`;
  - `offlineQueueKeepsOnlyNewest`: dos `offer` sin red y luego uno con red sube solo la segunda SRAM;
  - `failedUploadKeepsPending`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*SnapshotUploaderTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar `SnapshotUploader` y el worker.
- [ ] **Step 4:** Mismo comando. Resultado esperado: PASS.
- [ ] **Step 5:** Commit `feat(app): subida de snapshots con cola sin conexión`.

### Task 14: App: pantallas Diario, Partida, cuentas, sala y créditos

**Files:**
- Create: `app/src/main/java/dev/lockemon/game/AssetGameData.kt`, `app/src/main/java/dev/lockemon/ui/auth/AuthScreen.kt`, `ui/sala/SalaPickerScreen.kt`, `ui/diario/DiarioScreen.kt`, `ui/diario/ProgressMap.kt`, `ui/partida/PartidaScreen.kt`, `ui/ajustes/CreditsScreen.kt`, `app/src/main/java/dev/lockemon/ui/AppNav.kt`
- Test: `app/src/test/java/dev/lockemon/ui/DiarioScreenTest.kt`, `PartidaScreenTest.kt`, `app/src/test/java/dev/lockemon/game/AssetGameDataTest.kt`

**Interfaces:**
- Consumes: `RoomRepository.room()`, `GameData`, `ShowdownExport.team`, los componentes de la Task 11 y `EmulatorScreen`.
- Produces:
  - `class AssetGameData(context: Context) : GameData`: abre `assets/gamedata/emerald.db` en solo lectura.
  - Navegación: `Auth` → `SalaPicker` (crear con nombre e importar ROM, o unirse con código) → sala con marcapáginas **Diario** y **Partida** (los de Premios, Torneos y Admin llegan en sus fases). Botón principal «Jugar» en la cabecera del Diario, que abre `EmulatorScreen`. Ajustes con «Créditos», que muestra `CREDITS.md`.
  - **Diario**, como el prototipo:
    - cabecera con la sala y el «Día N» (días desde que se creó la sala);
    - mapa con los 8 gimnasios: número y tipo, ✓ en los superados según tus medallas, pins por jugador agrupados por medallas y etiqueta «Tú»;
    - barra con «Estás en `locationName`» y «Próximo líder Nv `cap`», con los topes `15, 19, 24, 29, 31, 33, 42, 46`;
    - «Hoy en el grupo» con los eventos (texto y detalle, con etiqueta de tipo en las bajas);
    - al tocar un pin, hoja inferior con las medallas, el equipo (sprites, nivel, PS) y las bajas de ese jugador.
  - **Partida**: pestañas Equipo, Cajas, Mochila y Bajas con sprites de Pokémon y objetos, y botón «Exportar a Showdown». El botón abre una hoja con el texto y «Copiar equipo», que pasa a «Equipo copiado».
  - Sin partida aún: el Diario muestra tu pin al principio y, en lugar de tu equipo, «Partida sin empezar».
  - Textos de eventos:
    - `badge`: «{nombre} consiguió la medalla {n}.»
    - `death`: «{nombre} perdió a {apodo} ({especie}).»
    - `capture`: «{nombre} capturó a {especie}.»
    - `joined`: «{nombre} se unió a la sala.»
  - Listas con `LazyColumn` y `key = id`.

- [ ] **Step 1: Escribir los tests que fallan:**
  - `AssetGameDataTest.speciesAndItemNamesInSpanish`: la especie interna de Combusken tiene `nameEs == "Combusken"` y el objeto 13 tiene `nameEs == "Poción"`;
  - `DiarioScreenTest.showsPinsAndFeed`: con una `RoomState` falsa de 4 jugadores (los del prototipo), aparecen los 4 pins, «Tú» y el texto del evento de medalla;
  - `DiarioScreenTest.noSaveShowsNotStarted`;
  - `PartidaScreenTest.exportShowsShowdownTextAndCopies`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests '*DiarioScreenTest*' --tests '*PartidaScreenTest*' --tests '*AssetGameDataTest*'`. Resultado esperado: FAIL.
- [ ] **Step 3:** Implementar las pantallas, `AssetGameData` y la navegación.
- [ ] **Step 4:** Mismo comando, resultado esperado PASS. Después, prueba de punta a punta en un dispositivo con el servidor local:
  - crear una sala en un móvil y unirse desde otro (o desde el emulador de Android);
  - jugar y guardar tras conseguir una medalla;
  - en el otro móvil, el evento aparece en «Hoy en el grupo» en menos de 5 s.
- [ ] **Step 5:** Commit `feat(app): Diario, Partida, salas y créditos`.

### Task 15: Rendimiento: R8, Baseline Profile y Macrobenchmark

**Files:**
- Create: `baselineprofile/build.gradle.kts`, `baselineprofile/src/main/java/dev/lockemon/baselineprofile/BaselineProfileGenerator.kt`, `benchmark/build.gradle.kts`, `benchmark/src/main/java/dev/lockemon/benchmark/StartupBenchmark.kt`, `DiarioScrollBenchmark.kt`
- Modify: `app/build.gradle.kts` (`isMinifyEnabled = true`, `android.enableR8.fullMode=true` en `gradle.properties`, dependencia `profileinstaller`, plugin `androidx.baselineprofile`)

**Interfaces:**
- Consumes: la navegación de la Task 14. Para medir sin servidor, añadir una sala de demostración solo en el build `benchmark`, cargada con los datos del prototipo.

- [ ] **Step 1:** Escribir `StartupBenchmark.coldStartup` (`StartupMode.COLD`, 5 iteraciones) y `DiarioScrollBenchmark.scrollFeed` (`FrameTimingMetric`, desplazar la actividad del Diario 3 veces).
- [ ] **Step 2:** Con un dispositivo físico conectado, ejecutar `./gradlew :app:generateBaselineProfile` y después `./gradlew :benchmark:connectedBenchmarkAndroidTest`.
- [ ] **Step 3:** Ajustar hasta cumplir los objetivos del spec: `timeToInitialDisplayMs` mediana por debajo de 1000 y `frameOverrunMs` P90 por debajo de 0 al desplazar el Diario en un móvil de gama media. Anotar los resultados en `docs/perf/fase-1.md`.
- [ ] **Step 4:** Commit `perf(app): R8 completo, Baseline Profile y benchmarks`.

---

## Notas para la ejecución

- Las Tasks 2 a 6 (`core-gen3`) se ejecutan y prueban sin Android SDK.
- Las Tasks 8 y 9 solo necesitan Docker.
- Las Tasks 12, 14 (paso 4) y 15 necesitan un dispositivo Android con depuración USB. Es una comprobación manual del usuario.
- Si el núcleo de Universal Pokémon Randomizer no se usa en esta fase, no hace falta mencionarlo en los créditos hasta la fase 4.
