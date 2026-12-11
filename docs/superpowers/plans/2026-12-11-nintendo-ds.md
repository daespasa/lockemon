# Introducción de Nintendo DS (Gen 4, Gen 5 y Boundless Black 2) — Plan maestro para Codex

**Fecha:** 2026-12-11  
**Base de partida:** rama `main` en Lockemon `0.2.8` (`versionCode` 11, migraciones aplicadas hasta `m019_gen3_games.js`).  
**Documentos de referencia obligatorios:** [`AGENTS.md`](../../../AGENTS.md), [`docs/RELEVO.md`](../../RELEVO.md), [`DESIGN.md`](../../../DESIGN.md) y [`docs/superpowers/specs/2026-12-01-lockemon-design.md`](../specs/2026-12-01-lockemon-design.md).

---

## Decisiones fijadas de producto y arquitectura

1. **Orden de generaciones:** **Gen 4 primero** (Diamante, Perla, Platino, Oro HeartGold, Plata SoulSilver) y **Gen 5 después** (Blanco, Negro, Blanco 2, Negro 2 y **Boundless Black 2** como única ROM hack admitida).
2. **Validación de Boundless Black 2:**
   - Soportar catálogo de SHA-1 oficiales conocidos de Boundless Black 2 en cuanto se incorporen al catálogo y, además, la modalidad dedicada `boundless-b2`: valida cabecera NDS basada en Negro 2 (`IRD*` / `IRE*`) en streaming y fija el `rom_sha1` de la sala al crearla para garantizar que todo el grupo juega exactamente el mismo parche.
3. **Empaquetado Android:** **único APK universal** (`arm64-v8a` + `x86_64`), cuidando el tamaño final con WebP sin pérdida y recursos compartidos.
4. **Núcleo NDS integrado y arranque (Opción A):** `melonDS DS` (libretro, licencia GPL-3.0) con FreeBIOS integrada (`melonds_sysfile_mode=builtin`, `melonds_boot_mode=direct`) por defecto para volcados descifrados (*No-Intro Decrypted* y Boundless Black 2), sin exigir ni empaquetar BIOS propietarias en el APK; además, carga opcional en almacenamiento privado del móvil (`OPCIONES → BIOS NDS`: `bios7.bin`, `bios9.bin`, `firmware.bin`) si el jugador decide usar un volcado cifrado (`melonds_sysfile_mode=native`). Validado en el spike **NDS-0**.
5. **Randomizer NDS:** fuera de esta primera ola (las salas NDS en V1 usan ROM oficial o Boundless Black 2 fijando `rom_sha1`; un randomizer NDS queda para una fase posterior).
6. **Prerrequisito de publicación final:** antes de distribuir una beta pública con NDS, mantener registrada y cerrada en dispositivo físico la verificación pendiente de GBA (cartuchos reales de Rubí/Zafiro y Rojo Fuego/Verde Hoja + push real en producción).

---

## Cómo debe trabajar Codex en este plan

1. **Al empezar cada entrega:**
   - Ejecuta `git status -sb`, `git worktree list` y `git log -3 --oneline`.
   - Parte desde `main` actualizado y crea **una rama nueva por entrega**, nunca trabajes directamente en `main`.
   - Lee antes los archivos implicados y los contratos vigentes de `docs/RELEVO.md`.
2. **TDD y compatibilidad estricta con GBA:**
   - Escribe primero pruebas que fallen en `:core-gen3:test`, `:core-nds:test`, `:app:testDebugUnitTest` o `server/tests` antes de implementar.
   - Toda sala GBA existente (`emerald-es`, Rubí, Zafiro, Esmeralda, Rojo Fuego, Verde Hoja) y clientes `0.2.8` deben seguir funcionando sin migración forzada de partidas.
   - Respeta el diseño Ventanas Esmeralda (`ui/gba/`, contraste WCAG AA con `onSectionColor()`, objetivos táctiles ≥ 44 dp, `EmeraldFont`).
   - Respeta los antiobjetivos: **jamás** subir, compartir ni versionar ROMs, archivos BIOS propietarios o `.sav` privados; **jamás** corromper partidas (usar `AtomicFile`, `keepReadableBackup` y transacciones en servidor).
3. **Numeración reservada de migraciones:**
   - `m020_nds_games.js` → Entrega `NDS-1` (si hiciera falta una segunda migración para Gen 5, reservar `m021_gen5_games.js` y anotarlo en `docs/RELEVO.md`).
4. **Seguridad y limpieza del entorno:**
   - **Prohibido** leer, mostrar o incluir en Git secretos o credenciales (`.env`, `~/.keystores/`, `app/google-services.json`, `fcm-service-account.json`, ROMs o `.sav` reales).
   - **Prohibido** desplegar en Contabo, publicar en GitHub o hacer `git push` sin autorización explícita del usuario.
   - Al terminar las pruebas, elimina contenedores/volúmenes Docker temporales y ejecuta `./gradlew --stop` para no dejar daemons ni procesos huérfanos.
5. **Cierre de cada entrega:**
   - Actualiza `docs/RELEVO.md` (distinguiendo implementación, pruebas automáticas y pruebas reales en dispositivo) y marca las casillas de este plan.
   - Para y presenta el resumen para revisión cruzada antes de fusionar o avanzar a la siguiente entrega.

---

## Contratos actuales que se amplían (sin romper GBA)

| Contrato | Estado en `0.2.8` | Ampliación requerida para NDS |
| --- | --- | --- |
| `snapshots.sav.maxSize` (`1_init.js`) | `262144` (256 KiB) | Subir a `1048576` (1 MiB) para admitir `.sav` de 512 KiB (y posibles colas/RTC de núcleo). |
| `rooms.graveyard_box` (`1_init.js`) | `min: 1, max: 14` | Subir `max` a `24` (14 GBA, 18 Gen 4, 24 Gen 5) validando el tope según juego en los hooks. |
| `members.badges` (`1_init.js`, `snapshot_validation.js`, `snapshots.pb.js`) | `0..8` fijo | Subir límite estructural a `0..16` (HGSS tiene 8 medallas de Johto + 8 de Kanto) y validar el tope según juego (`8` o `16`). |
| `snapshots.pb.js` y `snapshot_validation.js` | Cajas fijas en `14` y `undecodable` max `429` | Parametrizar cajas por juego (`14`/`18`/`24`), capacidad máxima de caja/equipo y `hallOfFame` (8 medallas o 16 en HGSS, más Liga en BW/B2W2). |
| `edits.js` y `SaveEditor` | `species 1..411`, `item 1..376` | Validar rangos por generación (`Gen 3`: `1..411`/`1..376`; `Gen 4`: `1..493`/`1..536`; `Gen 5`: `1..649`/`1..638`). |
| `PocketBaseClient.backup` (`PocketBaseClient.kt`) | Tope `262_144` bytes | Ampliar límite de lectura/descarga según plataforma (hasta `1_048_576` para `.sav` NDS). |
| `RomImporter.import` (`RomImporter.kt`) | Tope `32 MiB`, todo `.gba` | Modo `.nds` en streaming sin `readBytes()` hasta `512 MiB` (manteniendo `32 MiB` para `.gba`). |
| `server/showdown/tournament-engine.cjs` | `formatid = "gen3customgame"` fijo | Seleccionar `gen3customgame`, `gen4customgame` o `gen5customgame` según el juego de la sala. |

---

## Tabla de progreso

| # | Entrega | Rama sugerida | Migración | Estado |
| --- | --- | --- | --- | --- |
| NDS-0 | Spike técnico de `melonDS DS` en Android (`LibretroDroid 0.13.2`) | `spike/melonds-android` | — | [x] Completada · Go condicionado (Opción A) |
| NDS-1 | Abstracción multi-plataforma (`Platform`) y límites de servidor | `feat/nds-plataforma-y-servidor` | `m020_nds_games.js` | [x] Aprobada y fusionada en local |
| NDS-2 | Núcleo `:core-nds` Gen 4 (lector/editor `.sav` 512 KiB) + verificación servidor | `feat/nds-core-gen4` | — | [x] Completada · revisión cruzada aprobada |
| NDS-3 | `fetch-core.sh` + emulador NDS integrado + layout 2 pantallas y táctil | `feat/nds-melonds-y-controles` | — | [x] Revisada por Antigravity y fusionada en local |
| NDS-4 | Catálogo No-Intro Gen 4, assets `#387..#493`, UI sala Gen 4 y Torneos Gen 4 | `feat/nds-gen4-assets-y-ui` | — | [x] Revisada por Antigravity y verificada con pruebas sintéticas |
| NDS-5 | Gen 5 completo (BW/B2W2), **Boundless Black 2**, assets `#494..#649` y Torneos Gen 5 | `feat/nds-gen5-y-boundless-b2` | — | [x] Revisada por Antigravity · validación real de Boundless pendiente |
| NDS-6 | Endurecimiento, rendimiento APK universal, web y checklist físico final | `feat/nds-pulido-y-release` | — | [x] Revisada y verificada en local · móvil, firma y publicación pendientes |
| Posterior a NDS-6 | Asistente de combate y rutas en el emulador integrado | `feat/asistente-combate-y-rutas` | — | [x] Implementada y verificada en local · prueba física pendiente |

---

## Entrega NDS-0 — Spike técnico de `melonDS DS` en Android

**Resultado del 11 de diciembre de 2026 · Go condicionado (Opción A).** En móvil ARM64 se verificaron FreeBIOS con contenido sintético descifrado, doble pantalla, toque inferior, ~60 fps y restauración byte a byte de 512 KiB de SRAM (+11,88 MiB en APK universal). Al confirmarse que `melonDS DS` exige BIOS nativas cuando el volcado trae área segura cifrada, se acordó la **Opción A**: catálogo por defecto sobre volcados descifrados (*No-Intro Decrypted* + Boundless Black 2) con FreeBIOS y soporte opcional en el dispositivo (`OPCIONES → BIOS NDS`) para que quien quiera usar un volcado cifrado pueda aportar sus propias BIOS locales. `NDS-1` queda desbloqueada. [ADR y resultados medidos](../../adr/2026-12-11-nucleo-nds-melonds.md).

**Objetivo:** confirmar con evidencia real en el móvil físico (antes de escribir parsers ni migraciones) que el núcleo libretro `melonDS DS` funciona de forma fluida sobre `LibretroDroid 0.13.2` con FreeBIOS, doble pantalla, pantalla táctil y guardado `.sav` de 512 KiB.

- **Qué probar en una rama de spike (`spike/melonds-android`):**
  1. Disponibilidad y arquitectura del binario precompilado `melondsds_libretro_android.so` (o equivalente oficial mantenido) para `arm64-v8a` y `x86_64`, comprobando licencia GPL-3.0 y ausencia de dependencia obligatoria de BIOS/firmware propietario (uso de FreeBIOS integrada).
  2. Arranque con `GLRetroView` (`LibretroDroid 0.13.2`), lectura de fotogramas y audio estable a 60 fps en dispositivo físico (sin caída grave en gama media ni bloqueos al girar).
  3. Interacción táctil en la pantalla inferior usando la API de puntero de `LibretroDroid` (`sendMotionEvent` / `MOTION_SOURCE_POINTER` mapeado al área real de la pantalla táctil inferior, probado con el cursor/menú inferior de un juego DS).
  4. Guardado interno dentro del juego y lectura vía `view.serializeSRAM()` devolviendo los `524 288` bytes (`512 KiB`) íntegros de forma estable tras cerrar y reabrir el juego.
  5. Medición del incremento exacto de tamaño del APK universal con ambos `.so` de `melonDS DS` dentro.
- **Salida obligatoria del spike:**
  - Registrar resultados medidos y decisión **Go / No-Go** en un ADR (`docs/adr/2026-12-11-nucleo-nds-melonds.md`) y en `docs/RELEVO.md`.
  - Si `LibretroDroid 0.13.2` tuviera algún bloqueo con puntero táctil o SRAM de `melonDS DS` (p. ej. requerir configuración específica de core variables `melonds_*`), documentarlo en el ADR antes de empezar `NDS-1`.

---

## Entrega NDS-1 — Abstracción multi-plataforma y límites de servidor

**Objetivo:** preparar servidor y contratos de cliente para soportar salas NDS junto a GBA sin romper ninguna sala GBA existente.

- **Servidor (`server/pb_migrations/m020_nds_games.js` y `server/pb_hooks/`):**
  - Migración `m020_nds_games.js` (reversible limpiamente si no hay salas NDS creadas):
    - Ampliar `snapshots.sav.maxSize` a `1048576` (1 MiB).
    - Ampliar `rooms.graveyard_box.max` a `24`.
    - Ampliar `members.badges.max` a `16`.
    - Añadir al campo select `rooms.game` los códigos NDS Gen 4 (`ADA*`, `APA*`, `CPU*`, `IPK*`, `IPG*`), Gen 5 (`IRB*`, `IRA*`, `IRE*`, `IRD*`) y `boundless-b2`.
  - Generalizar `server/pb_hooks/lib/gen3_progress.js` (o extraer `save_progress.js` conservando el módulo existente para GBA):
    - `profileFor(game)` devuelve plataforma (`gba` | `nds`), familia (`rs` | `emerald` | `frlg` | `dp` | `pt` | `hgss` | `bw` | `b2w2`), máximo de medallas (`8` o `16`), máximo de cajas (`14`, `18` o `24`), y rangos máximos de especies/objetos/undecodable.
    - Dejar preparados los ganchos de verificación NDS para `NDS-2` (Gen 4) y `NDS-5` (Gen 5).
  - Actualizar `snapshot_validation.js`, `snapshots.pb.js` (cajas, `graveyard_box`, medallas `0..maxBadges` y condición de `hallOfFame`) y `edits.js` (rango de `species` y `item` por plataforma/generación).
  - En `join.pb.js`: igual que se añadió `gen3: true` para salas post-Esmeralda, exigir marca de compatibilidad de cliente (`nds: true`) al unirse por código o mundo a una sala NDS para que clientes `0.2.8` muestren un mensaje claro de actualizar Lockemon.
- **Android (`PocketBaseClient.kt`, `RoomRepository.kt`):**
  - En `PocketBaseClient.backup()`, permitir tamaños válidos de hasta `1_048_576` bytes según el juego de la sala.
  - Enviar `nds = true` en `join`/`joinPublic` desde clientes compatibles.
- **Pruebas:**
  - `server/tests/test_api.py`: ida y vuelta de `m020_nds_games.js`, subida de `.sav` GBA intacta, rechazo de cliente sin `nds: true` al unirse a sala NDS, validación de rangos de medallas/cajas/especies por generación.

---

## Entrega NDS-2 — Núcleo `:core-nds` Gen 4 (DP, Platino, HGSS)

**Objetivo:** módulo Kotlin/JVM puro capaz de leer y editar con total fiabilidad partidas `.sav` de 512 KiB de **Pokémon Diamante, Perla, Platino, Oro HeartGold y Plata SoulSilver**, más verificación espejo en el servidor.

- **Módulo Gradle (`:core-nds` añadido en `settings.gradle.kts`):**
  - Compartir o reflejar las estructuras comunes limpiamente (sin duplicar lógica innecesariamente):
    - `NdsSaveFile`: lee SRAM de `512 KiB` (`0x80000` bytes), valida bloque activo entre ranura A (`0x00000`) y ranura B (`0x40000`) comprobando `saveCount` / `blockCount` y **checksum CRC16-CCITT (`0x1021`, semilla `0xFFFF`)** sobre General y Storage. Sinnoh usa un pie de 20 bytes y permite mitades distintas con el mismo contador global. HGSS usa un pie de 16 bytes y requiere la misma mitad y el mismo contador para ambos bloques.
    - `withBlocks(...)`: escribe en la ranura alterna incrementando contador y recalculando todos los CRC16 para mantener la ranura previa como respaldo íntegro.
    - `NdsPokemonCodec`: descifrado/cifrado Gen 4 (PRNG `0x41C64E6D * seed + 0x6073` con bloques ABCD permutados según `((pid >>> 13) & 31) % 24`, checksum de suma de palabras de 16 bits, 136 bytes en PC / 236 bytes en equipo), tabla de caracteres Gen 4 completa (`ñ`, tildes, `¿`, `¡`), niveles por experiencia.
    - `NdsSaveReader`: extrae entrenador (`TID`, `SID`, tiempo jugado), dinero, ubicación actual, **8 medallas en DP/Pt y 16 en HGSS**, estado de Salón de la Fama, equipo (hasta 6), **18 cajas de PC** (30 plazas por caja), nombres de caja, mochila por bolsillos Gen 4, Guardería y origen de captura (`metLocation`).
    - `NdsSaveEditor`: implementa `give_item`, `remove_item`, `give_pokemon` (en primera plaza libre de cajas `1..17`, reservando la `18` para cementerio) y `give_egg`, respetando la seguridad de límites y recalculo de CRC16.
    - `ShowdownExport` para Gen 4 (habilidades, objetos, naturalezas y movimientos Gen 4; formas básicas relevantes).
- **Servidor (`server/pb_hooks/lib/gen4_progress.js` + `save_progress.js`):**
  - Verificación en servidor de CRC16, bloque activo, `trainerId`, `secretId`, `playSeconds`, `saveIndex`, `badges` (`0..8` DP/Pt, `0..16` HGSS) y `hallOfFame` directamente desde los 512 KiB subidos.
- **Pruebas:**
  - `:core-nds:test`: suite exhaustiva con `.sav` sintéticos para DP, Platino y HGSS (rotación de ranuras, CRC16 válido/corrupto, 16 medallas en HGSS, inyección de Pokémon/huevo/objeto ida y vuelta) + prueba opt-in `LOCKEMON_TEST_NDS_GEN4_SAVE` si se aporta un `.sav` real local (fuera de Git).
  - `server/tests/test_api.py`: subida y restauración de `.sav` sintéticos Gen 4 de 512 KiB verificados por PocketBase.

---

## Entrega NDS-3 — Emulador `melonDS DS` integrado y controles táctiles

**Objetivo:** descargar de forma verificada los binarios de `melonDS DS` en `tools/fetch-core.sh`, ejecutar juegos NDS en `EmulatorScreen` y ofrecer controles cómodos de doble pantalla y lápiz táctil en móvil.

- **`tools/fetch-core.sh`:**
  - Descargar las fuentes de melonDS DS en la revisión fijada y verificar SHA-256, ABI ELF y alineación de 16 KiB de los binarios generados para arm64-v8a y x86_64 antes de instalarlos junto a mGBA. El artefacto Android de la etiqueta oficial solo trae ARM64 y tiene alineación de 4 KiB.
  - Actualizar `README.md` y pantalla de **CRÉDITOS** (`app/src/main/java/dev/lockemon/ui/ajustes/CreditsScreen.kt`) con la atribución/licencia de `melonDS` / `melonDS DS` (GPL-3.0).
- **Motor, BIOS locales opcionales y sesión (`app/src/main/java/dev/lockemon/game/EmulatorScreen.kt`, `SaveWatcher.kt`, `OptionsScreen.kt`):**
  - Seleccionar dinámicamente `libmgba_libretro_android.so` o `libmelondsds_libretro_android.so` según plataforma.
  - Fijar las variables probadas en **NDS-0**: `melonds_console_mode=ds`, `melonds_boot_mode=direct`, `melonds_render_mode=software`, `melonds_screen_layout1=top-bottom`, `melonds_screen_gap=0`, `melonds_touch_mode=touch`, `melonds_mic_input=silence`, `melonds_network_mode=disabled`.
  - **Opción A de BIOS:** usar `melonds_sysfile_mode=builtin` (FreeBIOS) por defecto y añadir en `OPCIONES → BIOS NDS` un selector privado para importar opcionalmente `bios7.bin`, `bios9.bin` y `firmware.bin` en el directorio de sistema privado de la app (validando que estén presentes los tres antes de activar `melonds_sysfile_mode=native`, con opción de borrarlas para volver a FreeBIOS).
  - Adaptar `SaveWatcher` y `restoreCloudSave` para aceptar SRAM de 512 KiB (`SaveFile` GBA o `NdsSaveFile` NDS) sin bloquear el hilo de renderizado GL ni duplicar lecturas mientras `serializeSRAM` copia 512 KiB.
  - Validar en dispositivo físico con ROM DS comercial real: escritura efectiva de SRAM, carga 3D, continuidad de audio y rotación de pantalla.
- **Interfaz de consola NDS (`ConsoleShell.kt`, `GamepadInput.kt`):**
  - Nuevo layout NDS manteniendo los tokens de consola de la app:
    - Retrato: pantalla superior arriba, pantalla táctil inferior centrada, cruceta + `A/B/X/Y` + `L/R` + `START/SELECT` + `⏩`/`PAUSA` accesibles sin solaparse con la pantalla táctil.
    - Horizontal: dos pantallas aprovechando el ancho (superior principal + táctil lateral o modo tamaño/intercambio de pantallas configurable) y controles superpuestos limpios.
    - Entrada táctil directa sobre la pantalla inferior normalizada a `[0, 1]` respecto a la textura completa en `sendMotionEvent(MOTION_SOURCE_POINTER, ...)`. LibretroDroid 0.13.2 aplica internamente la conversión al rango con signo de libretro, respetando `safeDrawingPadding()` para que los gestos del sistema de Android no interfieran.
    - Mapear botones físicos `X` (`KEYCODE_BUTTON_X`) e `Y` (`KEYCODE_BUTTON_Y`) en `GamepadInput.kt`.
- **Pruebas:**
  - Tests Compose de geometría de doble pantalla (360 dp y horizontal), mapeo de coordenadas táctiles y teclas `X`/`Y`, más verificación real en móvil físico.

---

## Entrega NDS-4 — Catálogo No-Intro Gen 4, assets `#387..#493`, UI sala Gen 4 y Torneos Gen 4

**Objetivo:** permitir crear, importar, jugar, ver en Diario/Partida/Premios y combatir en Torneos para salas completas de **Diamante, Perla, Platino, HeartGold y SoulSilver**.

- **Importador y catálogo (`RomImporter.kt`, `app/src/main/assets/gamedata/nds-retail.txt`):**
  - Añadir lectura en streaming de ROM `.nds` (SHA-1 por bloques de buffer sin `readBytes()`, límite `512 MiB`, lectura de Game Code de 4 bytes en cabecera NDS offset `0x0C`).
  - Incorporar el catálogo No-Intro oficial verificado **Decrypted** (libretro-database `Nintendo - Nintendo DS (Decrypted)`) para `ADA*` (Diamante), `APA*` (Perla), `CPU*` (Platino), `IPK*` (HeartGold) e `IPG*` (SoulSilver) en todas sus revisiones/idiomas oficiales (priorizando español e inglés).
  - Detectar si el área segura de la `.nds` está cifrada (o si el volcado corresponde a edición *Encrypted* sin BIOS locales cargadas) para guiar al usuario claramente: recomendar volcado descifrado o cargar sus propias BIOS en `OPCIONES → BIOS NDS`.
- **Datos y sprites (`tools/assets/build_assets.py`, `app/src/main/assets/gamedata/`, `server/pb_hooks/lib/push_names.js`):**
  - Ampliar el generador `build_assets.py` para generar base de datos SQLite / tablas por generación incluyendo especies `#387..#493`, sprites frontales/shiny en WebP sin pérdida, habilidades Gen 4, movimientos Gen 4, objetos `#377..#536` (con sprites) y localizaciones/rutas de Sinnoh y Johto/Kanto.
  - Ampliar `push_names.js` con nombres de especies `387..493` e items `377..536` para que los avisos push muestren el nombre correcto del Pokémon o regalo.
  - Medir peso añadido al APK y optimizar sprites (paletas WebP sin pérdida, solo vistas necesarias en UI) manteniendo el presupuesto de APK único.
- **UI de sala Gen 4 (`SalaPickerScreen.kt`, `ReglamentoScreen.kt`, `DiarioScreen.kt`, `PartidaScreen.kt`, `RewardsScreen.kt`):**
  - En creación de sala: distinguir claramente **GBA** vs **Nintendo DS (Gen 4)** al importar ROM o elegir juego, avisando que las salas NDS usan ROM sin randomizador integrado.
  - Topes de nivel por defecto por juego en `DiarioScreen`:
    - Diamante/Perla: `[14, 22, 30, 30, 36, 39, 42, 49]` (ajustables al estándar elegido del juego; verificar contra datos oficiales antes de fijar).
    - Platino: `[14, 22, 26, 32, 37, 41, 44, 50]`.
    - HeartGold/SoulSilver: `[13, 17, 19, 25, 31, 35, 34, 41]` + líderes de Kanto `[53, 55, 56, 54, 50, 54, 59, 60] (recorrido orientativo)` (mostrar insignia `n/16` y próximo líder hasta 16 en HGSS).
  - `PartidaScreen`: mostrar 18 cajas y bolsillos Gen 4; ajustar caja de cementerio por defecto a caja `18` al crear salas Gen 4.
- **Torneos Gen 4:**
  - En `server/showdown/tournament-engine.cjs`: usar `gen4customgame` cuando la sala sea Gen 4, manteniendo todas las reglas (`libre`, `level_cap`, `no_legendaries`).
  - Pruebas en `server/tests/test_api.py` con combate Showdown `gen4customgame` completo.

---

## Entrega NDS-5 — Gen 5 completo (BW/B2W2), **Boundless Black 2** y Torneos Gen 5

**Objetivo:** añadir **Pokémon Negro, Blanco, Negro 2, Blanco 2** y **Boundless Black 2** como única ROM hack admitida en Lockemon.

- **Núcleo `:core-nds` Gen 5:**
  - Añadir perfiles Gen 5 (`BW` y `B2W2`, compartido por `boundless-b2`):
    - Disposición de `.sav` de 512 KiB en Gen 5: tabla global de CRC16-CCITT (bloque de sumas al final de bloque `0x23F00`/`0x25F00` según BW vs B2W2, pie con espejo y CRC16 de tabla), ranuras alternas, cifrado Pokémon Gen 5 (`136` bytes PC / `220` bytes equipo), **24 cajas**, bolsillos Gen 5, medallas de Teselia (8), Salón de la Fama y `NdsSaveEditor` inyectando en cajas `1..23` (caja `24` de cementerio por defecto en Gen 5).
  - Añadir verificación espejo en `server/pb_hooks/lib/gen5_progress.js` (CRC16 Gen 5, medallas, Salón de la Fama, ID de entrenador y `saveIndex`).
- **Catálogo, Boundless Black 2 y assets `#494..#649`:**
  - Añadir códigos No-Intro Gen 5 (`IRB*`, `IRA*`, `IRE*`, `IRD*`) en `nds-retail.txt`.
  - Soporte específico de **Boundless Black 2 (`boundless-b2`)**:
    - Verificar al importar que es una ROM NDS válida basada en Negro 2 (`IRD*` / `IRE*`) o que coincide con los SHA-1 oficiales conocidos de Boundless Black 2 si se registran.
    - Al crear una sala `boundless-b2`, guardar `room.game = "boundless-b2"` y `room.rom_sha1 = sha1`, exigiendo ese mismo `rom_sha1` a cualquier compañero que quiera jugar en esa sala.
    - Si Boundless Black 2 usa el formato estándar de `.sav` B2W2 o modifica rangos de Pokémon/medallas/caja: **validar contra una partida real aportada por el usuario** con prueba opt-in `LOCKEMON_TEST_NDS_B2_SAVE`.
  - Ampliar `tools/assets/build_assets.py` y `push_names.js` hasta especie `#649` y objetos `#638`.
- **UI y Torneos Gen 5:**
  - Topes de nivel de Teselia (BW `[14, 20, 23, 27, 31, 35, 39, 43]` y B2W2 `[13, 18, 24, 30, 33, 39, 48, 51]`).
  - `PartidaScreen` con **24 cajas**, bolsillos Gen 5 y `ShowdownExport` Gen 5 (incluyendo habilidad oculta si aplica).
  - En `server/showdown/tournament-engine.cjs`: usar `gen5customgame` para salas Gen 5 y `boundless-b2`.
  - Si en un futuro se hiciera otra migración menor específica para Gen 5, usar `m021_gen5_games.js` (aunque lo ideal es incluir ambos juegos ya en `m020_nds_games.js` desde `NDS-1`).

---

## Entrega NDS-6 — Pulido final, APK universal y checklist en dispositivo físico

**Objetivo:** validar todo el conjunto antes de preparar una beta pública con Nintendo DS.

- **Pruebas de regresión completas:**
  - `:core-gen3:test`, `:core-nds:test`, `:app:testDebugUnitTest`, `:app:lintVitalRelease`, `:app:assembleRelease`.
  - Verificar que ambos pares de `.so` (`mGBA` + `melonDS DS`, en `arm64-v8a` y `x86_64`) están dentro del único `app-release.apk` con firma de release intacta y tamaño dentro del objetivo razonable.
  - Suite completa de servidor (`test_api.py`, `test_legal.py`, Showdown `gen3customgame`/`gen4customgame`/`gen5customgame`, puente push) en Docker efímero.
- **Benchmark y web:**
  - Medir arranque en frío y desplazamiento del Diario (comprobar que los nuevos assets no empeoran el arranque `< 1 s` en gama media).
  - Actualizar landing `web/` (`index.astro`, `BetaPanel.astro`, `condiciones.astro` y Playwright) solo en el momento de publicar la beta NDS.
- **Checklist manual obligatorio en móvil físico (antes de publicar):**
  1. Cerrar las pruebas reales pendientes de GBA (`0.2.8`): Rubí/Zafiro, Rojo Fuego/Verde Hoja y push real desde Contabo.
  2. Crear sala Gen 4 (Platino o HGSS), importar ROM `.nds`, jugar, usar pantalla táctil inferior, guardar (512 KiB), ver captura y medalla en tiempo real en otro móvil, recibir regalo en caja 1..17 y restaurar `.sav` tras reinstalar.
  3. Crear sala Gen 5 / Boundless Black 2, importar ROM, guardar (512 KiB), disputar duelo en `gen5customgame` y cobrar pokédólares.

---

## Entrega posterior a NDS-6 — Asistente de combate y rutas

**Objetivo.** Consultar información del juego desde el emulador integrado, tanto al combatir como al explorar. Esta entrega empieza después de cerrar NDS-6.

- **Ficha de combate opcional.** En encuentros salvajes y combates contra entrenadores, mostrar la especie, el nivel, los tipos y las estadísticas base del Pokémon rival activo. Actualizar la ficha cuando cambie el rival. Etiquetar las estadísticas como «base» y mostrar estadísticas efectivas del combate solo si pueden leerse con fiabilidad y el jugador activa esa ayuda. Permitir ocultar la ficha y conservar esa preferencia.
- **Tabla de tipos.** Añadir una opción accesible desde el emulador, disponible también fuera de combate. Permitir consultar ataque y defensa, incluidos tipos dobles, debilidades, resistencias e inmunidades. Usar la tabla de la generación que se está jugando.
- **Ficha de ruta.** Mostrar el nombre de la zona actual y su estado de captura según el diario y las reglas de sala. Ofrecer los encuentros posibles por edición y método cuando estén disponibles, con una opción para ocultarlos y evitar spoilers. Actualizar la ficha al cambiar de mapa.
- **Validación.** Comprobar qué puede leerse de forma fiable por núcleo y edición antes de activar la información en vivo. Ocultar los datos dinámicos si la edición es desconocida o si el juego sale de combate. Verificar combates salvajes, combates de entrenador con cambio de rival, transiciones de mapa y multiplicadores de tipo por generación. Mantener los controles visibles y operables con la ayuda abierta.

La ficha en vivo se habilita para la revisión inglesa de Esmeralda identificada por el SHA-1
`f3ae088181bf583e55daf962a92bb46f4f1d07b7`. Las demás ediciones pueden consultar la tabla
de tipos y la ficha manual de especie. La ficha de ruta usa el último guardado cuando el catálogo
puede resolverlo. El catálogo de encuentros indica la cobertura disponible por edición y las
tablas de Negro 2 y Blanco 2 se limitan a las rutas numeradas. La verificación en el móvil
forma parte del checklist final.

---

## Comandos de verificación estándar para Codex

### Android y núcleos JVM (`:core-gen3`, `:core-nds`, `:app`)
```bash
JAVA_HOME=/tmp/kilometria-android.1JNYGi/jdk ANDROID_HOME=/tmp/kilometria-android.1JNYGi/sdk \
  ./gradlew :core-gen3:test :core-nds:test :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
JAVA_HOME=/tmp/kilometria-android.1JNYGi/jdk ./gradlew --stop
```
*(Ajustar `JAVA_HOME` / `ANDROID_HOME` si en el momento de ejecutar se instaló JDK 17 permanente en `/usr/lib/jvm`.)*

### Assets (`tools/assets/`)
```bash
python3 tools/assets/build_assets.py --check --out app/src/main/assets/gamedata
```

### Servidor PocketBase + Showdown (Docker efímero)
- Montar `server/pb_migrations`, `server/pb_hooks` y `deploy/release` en contenedor aislado con `trustedProxy` y límites ajustados según la suite.
- Ejecutar `LOCKEMON_API=http://127.0.0.1:<puerto> python3 -m unittest server/tests/test_api.py server/tests/test_legal.py`.
- Eliminar contenedores, imágenes huérfanas y directorios temporales al terminar.

### Web (`web/`, cuando toque actualizar la landing)
```bash
PATH="$HOME/.local/opt/node-v24.22.3-linux-x64/bin:$PATH" npm --prefix web run build
PATH="$HOME/.local/opt/node-v24.22.3-linux-x64/bin:$PATH" npm --prefix web test
```
