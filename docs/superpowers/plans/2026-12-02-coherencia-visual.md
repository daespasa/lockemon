# Coherencia visual (Ventanas Esmeralda) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Toda la app con un único sistema GBA (ventanas por función, letra del juego, pestañas de colores) y los arreglos de la bienvenida.

**Architecture:** Los componentes nuevos viven en `ui/gba/` y comparten el dibujo de marcos de `GbaWindow`. Las pantallas del estilo «Diario de entrenador» (Diario, ficha del jugador, Dar recompensa, Partida) se migran una a una, y al final se borran los componentes viejos de `ui/theme/Components.kt`.

**Tech Stack:** Kotlin, Jetpack Compose, Robolectric + compose-ui-test (`./gradlew :app:testDebugUnitTest`).

**Spec:** `docs/superpowers/specs/2026-12-02-coherencia-visual-design.md`

## Global Constraints

- Letra única: `R.font.emerald_pixel_vector`, color `GbaInk` #383838 con sombra `GbaShadow` #B8B8C0. Lexend no se usa en ninguna pantalla.
- Fondo de las pantallas de sala: `GbaMenuSky` #58A8B8.
- Marcos en píxeles enteros (1 píxel GBA = 3 dp redondeados), dibujados con `drawBehind`, sin difuminado.
- Objetivos táctiles ≥ 44 dp; opciones de menú con `Role.Button`; iconos con `contentDescription`.
- Solo las ventanas de menú siguen el MARCO de OPCIONES (`LocalFrameStyle`); caja de texto, letrero, ficha y etiqueta son fijos.
- Colores de sección: Diario #48A040 (`town-map`), Partida #D85838 (`poke-ball`), Premios #D8A820 (`coin-case`), Admin #7880A0 (`card-key`).
- Nombre del entrenador: 12 caracteres como máximo.
- Commits solo a nombre de daespasa, sin líneas de coautoría.

## Review Focus

- Nombres largos (12 caracteres en el entrenador y 40 en la sala) en las cabeceras y en el cartel: deben recortarse con elipsis, no empujar la etiqueta del código fuera de la pantalla. Prueba en la tarea 4.
- Pantalla estrecha (360 dp) con letra grande del sistema (escala 1,3): el menú y la caja de texto en fila no deben solaparse; pasan a columna. Prueba en la tarea 4.
- Navegación solo con mando: las opciones de menú nuevas deben recibir foco y activarse con A. Prueba en la tarea 1.
- Escritura sin tildes y en minúsculas en el buscador («pocion», «POCIÓN» y «Pocion» encuentran Poción). Prueba en la tarea 5.
- El teclado en la página OTROS sigue respetando `maxLength`, y BORRA funciona en las tres páginas. Prueba en la tarea 8.

---

### Task 1: Tipos de ventana

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/gba/GbaWindow.kt` (extraer el dibujo a `FramedBox`)
- Create: `app/src/main/java/dev/lockemon/ui/gba/Windows.kt`
- Test: `app/src/test/java/dev/lockemon/ui/gba/GbaComponentsTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun TextBox(modifier: Modifier = Modifier, more: Boolean = false, content: @Composable () -> Unit)` — caja de texto del juego; `more` pinta el ▼ rojo.
  - `@Composable fun SignWindow(modifier: Modifier = Modifier, content: @Composable () -> Unit)` — letrero de madera (el marco de `FrameStyle.PAPER`, fijo).
  - `@Composable fun TabCard(title: String, color: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)` — ficha con cabecera de color y testTag `card-$title`.
  - `@Composable fun InfoTag(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: (() -> Unit)? = null)` — cápsula amarilla #F8D030.
  - `@Composable fun MenuWindow(options: List<MenuOption>, modifier: Modifier = Modifier, requestFocusOnStart: Boolean = false)` y `data class MenuOption(val label: String, val tag: String, val onClick: () -> Unit)` — menú con cursor ▶ sobre `GbaWindow(LocalFrameStyle.current)`; reutiliza el foco y `gbaKeys` de `ChoiceMenu`.

- [ ] **Step 1: Write the failing tests** en `GbaComponentsTest`:
  - `menuWindowRunsOptionOnTap`: `MenuWindow(listOf(MenuOption("JUGAR","play"){n++}, MenuOption("MIS SALAS","rooms"){}))`; `onNodeWithTag("menu-play").performClick()` → `n == 1`; el nodo tiene `Role.Button`.
  - `menuWindowRunsOptionWithGamepad`: con `requestFocusOnStart = true`, `performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.ButtonA) }` ejecuta la segunda opción.
  - `tabCardShowsTitle`: `TabCard("HOY EN EL GRUPO", Color.Green) { Text("x") }` → existe `card-HOY EN EL GRUPO` y el texto «HOY EN EL GRUPO».
  - `infoTagClick`: `InfoTag("ZX987Q", onClick = { n++ })` → click → `n == 1`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*GbaComponentsTest*'` → FAIL (símbolos sin definir).
- [ ] **Step 3: Implement.** Extrae de `GbaWindow` un `internal fun FramedBox(frame: Frame, modifier, content)` y deja `GbaWindow` llamándolo. Añade los marcos fijos en `Windows.kt`:
  - `TextFrame`: anillos #285850×1, #58C8B0×2, #C8F0E8×1, relleno blanco, corte 2. Compara los colores con una captura de la caja de diálogo del emulador y ajústalos.
  - `SignFrame`: el de `PAPER`.
  - `TabCard`: borde de tinta de 2 dp, radio de 2 píxeles GBA y sombra dura de 1 píxel; cabecera de 28 dp con texto blanco y sombra #00000055.
  - Las opciones de `MenuWindow` llevan testTag `menu-<tag>`.
- [ ] **Step 4: Run** the same command → PASS.
- [ ] **Step 5: Commit** `feat(app): ventanas de caja de texto, letrero, ficha, etiqueta y menú`.

### Task 2: Letra del juego en todo el tema

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/theme/Type.kt`, `app/src/main/java/dev/lockemon/ui/gba/GbaFont.kt`
- Test: `app/src/test/java/dev/lockemon/ui/theme/ComponentsTest.kt`

**Interfaces:**
- Produces: `LockemonTypography` (en `Type.kt`): todos los estilos de Material con `FontFamily(Font(R.font.emerald_pixel_vector))`. Tamaños: cuerpo 18 sp, secundario 16 sp, títulos 22–26 sp. `gbaText()` sigue existiendo y usa los mismos valores.

- [ ] **Step 1: Write the failing test** `typographyUsesGameFont`: todos los `TextStyle` de `LockemonTypography` tienen `fontFamily == GbaFontFamily`.
- [ ] **Step 2: Run** `--tests '*ComponentsTest*'` → FAIL.
- [ ] **Step 3: Implement.** Cambia `Type.kt` y quita del tema las referencias a `lexend_*`. Los `.ttf` de Lexend se borran en la tarea 7.
- [ ] **Step 4: Run** → PASS. Ejecuta también la suite entera (`./gradlew :app:testDebugUnitTest`); ajusta solo las pruebas que comprueban tamaños de texto.
- [ ] **Step 5: Commit** `feat(app): letra del juego en todo el tema`.

### Task 3: Pestañas de colores

**Files:**
- Create: `app/src/main/java/dev/lockemon/ui/gba/SectionTabs.kt`
- Modify: `app/src/main/java/dev/lockemon/ui/AppNav.kt` (sustituye `Bookmarks`)
- Test: `app/src/test/java/dev/lockemon/ui/gba/GbaComponentsTest.kt`, `app/src/test/java/dev/lockemon/ui/AppNavTest.kt`

**Interfaces:**
- Produces:
  - `enum class Section(val label: String, val color: Color, val icon: String) { DIARIO("DIARIO", Color(0xFF48A040), "town-map"), PARTIDA("PARTIDA", Color(0xFFD85838), "poke-ball") }`. `icon` es el nombre del sprite de objeto, cargado con el helper de `ui/theme/Sprites.kt`. Premios y Admin se añadirán con sus pantallas.
  - `@Composable fun SectionTabs(sections: List<Section>, selected: Section, onSelect: (Section) -> Unit, modifier: Modifier = Modifier)` — testTag `tab-<label>`, `selected` en semántica.

- [ ] **Step 1: Write the failing tests:**
  - `sectionTabsSelect`: pulsar `tab-PARTIDA` llama a `onSelect(Section.PARTIDA)`; `tab-DIARIO` tiene `selected = true`.
  - En `AppNavTest`, cambia las búsquedas de marcapáginas por `tab-DIARIO` y `tab-PARTIDA`.
- [ ] **Step 2: Run** `--tests '*GbaComponentsTest*' --tests '*AppNavTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Pestañas:** carpeta con borde de tinta de 2 dp y radio superior de 10 dp. La activa mide 12 dp más de alto y tiene el color pleno; las inactivas, el color con saturación 0,55 y brillo 0,92.
  - **Contenido:** icono del objeto a escala entera y la etiqueta debajo.
  - **Franja:** de 6 dp con el color activo y borde superior de tinta, bajo las pestañas.
  - **AppNav:** usa `SectionTabs` donde estaba `Bookmarks`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): pestañas de colores con iconos del juego`.

### Task 4: Diario con ventanas por función

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt`, `app/src/main/java/dev/lockemon/ui/AppNav.kt` (cabecera: «Abrir mis salas», código e icono de ajustes)
- Test: `app/src/test/java/dev/lockemon/ui/DiarioScreenTest.kt`

**Interfaces:**
- Consumes: `TextBox`, `SignWindow`, `TabCard`, `InfoTag`, `MenuWindow`, `MenuOption` (tarea 1).
- Produces: `DiarioScreen(state, data, onPlay: () -> Unit, onRooms: () -> Unit, onOptions: () -> Unit, onShareCode: () -> Unit, onClose: (() -> Unit)?, onGift: ...)`. AppNav deja de pintar la cabecera de sala; el Diario la pinta.
  - `onShareCode` en este proyecto copia el código y muestra «Código copiado.», como hoy. El proyecto 2 lo sustituye por la ventana de invitar.

- [ ] **Step 1: Write the failing tests** en `DiarioScreenTest`:
  - `menuHasPlayRoomsOptions`: existen `menu-play`, `menu-rooms` y `menu-options`; `menu-close` solo si el usuario es admin y la sala sigue en juego.
  - `statusWithoutSave`: un miembro propio sin resumen muestra el texto «Aún no has guardado.».
  - `cardsPresent`: existen `card-HOY EN EL GRUPO` y `card-ENTRENADORES`.
  - `longNamesEllipsize`: una sala de 40 «W» con el ancho a 360 dp sigue mostrando `tag-code` por completo (`assertIsDisplayed` y límites dentro de la raíz).
  - `narrowLargeFontStacks`: con `fontScale = 1.3f` y 360 dp, los límites de `menu-play` y de la caja de estado no se solapan.
- [ ] **Step 2: Run** `--tests '*DiarioScreenTest*'` → FAIL.
- [ ] **Step 3: Implement** la pantalla de arriba abajo:
  - **Cabecera:** `SignWindow` con el nombre de la sala (1 línea, elipsis) y «Día N · <reglamento>», más `InfoTag(code, tag code, icono compartir)`.
  - **Mapa:** `ProgressMap` dentro de un `SignWindow`.
  - **Fila de menú y estado:** `MenuWindow` con JUGAR, MIS SALAS, OPCIONES y, si eres admin, CERRAR EL LOCKE; al lado, un `TextBox` con el estado del jugador.
  - **Disposición:** con ancho menor de 380 dp o `fontScale > 1.15`, la fila pasa a columna.
  - **Textos de estado:** «Aún no has guardado.», «Próximo líder: nv N», «Has sido eliminado.» y el resultado del locke.
  - **Listas:** `TabCard` verde con HOY EN EL GRUPO, DÍAS ANTERIORES y ENTRENADORES, usando `Section.DIARIO.color`.
  - Quita de AppNav el `InkButton("Abrir mis salas")` y el icono de ajustes.
- [ ] **Step 4: Run** → PASS, y la suite de app completa.
- [ ] **Step 5: Commit** `feat(app): Diario con ventanas por función`.

### Task 5: Ficha del jugador y Dar recompensa

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/diario/DiarioScreen.kt` (hoja del jugador), `app/src/main/java/dev/lockemon/ui/diario/GiftSheet.kt`
- Create: `app/src/main/java/dev/lockemon/ui/text/Search.kt`
- Test: `app/src/test/java/dev/lockemon/ui/diario/GiftSheetTest.kt`, `app/src/test/java/dev/lockemon/ui/text/SearchTest.kt`

**Interfaces:**
- Produces: `fun matchesSearch(name: String, query: String): Boolean` — ignora mayúsculas, minúsculas y tildes (`Normalizer.Form.NFD` y quitar `\p{Mn}`), pero conserva la ñ. Una consulta vacía coincide con todo.

- [ ] **Step 1: Write the failing tests:**
  - `SearchTest`: `matchesSearch("Poción","pocion")`, `("Poción","POCIÓN")` y `("Poción","Pocion")` son true; `("Piña","pina")` es false; `("Piña","piñ")` es true.
  - `GiftSheetTest.searchWithoutAccents`: escribir «pocion» en el buscador muestra «Poción».
  - `GiftSheetTest.sendIsMenuOption`: existe `menu-send` y su click llama a `onSend`.
- [ ] **Step 2: Run** `--tests '*SearchTest*' --tests '*GiftSheetTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Ficha del jugador:** la hoja es un `GbaWindow` de menú con nombre, medallas (`MedalBadge`), `TabCard` EQUIPO, `TabCard` BAJAS y un `MenuWindow` con DAR RECOMPENSA si es admin.
  - **Dar recompensa:**
    - OBJETO, POKÉMON y HUEVO como pestañas pequeñas (el patrón de `SectionTabs` en pequeño, color dorado #D8A820, testTags `gift-kind-*`);
    - el buscador es un `BasicTextField` con la letra del juego dentro de un `TextBox`;
    - resultados en un `TabCard` y cantidad o nivel con ◀ ▶;
    - ENVIAR y CERRAR en un `MenuWindow` (`menu-send`, `menu-close-gift`);
    - la confirmación «Enviado. Le llegará al reiniciar su juego.» va en un `TextBox`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): ficha del jugador y Dar recompensa al estilo GBA; buscador sin tildes`.

### Task 6: Partida

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/partida/PartidaScreen.kt`
- Test: `app/src/test/java/dev/lockemon/ui/PartidaScreenTest.kt`

**Interfaces:**
- Consumes: `TabCard`, `TextBox`, `MenuWindow` (tarea 1), `Section.PARTIDA.color` (tarea 3).
- Produces: pestañas pequeñas con testTags `page-EQUIPO`, `page-CAJAS`, `page-MOCHILA` y `page-BAJAS` (el proyecto 5 las usa). `PokemonLine(mon, data, onClick: (() -> Unit)? = null)`.

- [ ] **Step 1: Write the failing tests:**
  - `emptyStateIsTextBox`: sin resumen se ve «Aún no has guardado.».
  - `exportIsMenuOption`: con equipo existe `menu-export` y abre la exportación.
  - `pagesSwitch`: pulsar `page-BAJAS` muestra la lista de bajas.
- [ ] **Step 2: Run** `--tests '*PartidaScreenTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - Sustituye `IndexTabs` por pestañas pequeñas del color de la sección.
  - Equipo, cajas, mochila y bajas van cada uno en su `TabCard`.
  - EXPORTAR A SHOWDOWN pasa a `MenuWindow`.
  - El diálogo de exportar es un `TextBox` con el texto y la opción COPIAR.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): Partida al estilo GBA`.

### Task 7: Repaso de pantallas GBA y retirada de lo viejo

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/sala/SalaPickerScreen.kt`, `app/src/main/java/dev/lockemon/ui/sala/ReglamentoScreen.kt`, `app/src/main/java/dev/lockemon/ui/ajustes/OptionsScreen.kt`, `app/src/main/java/dev/lockemon/ui/ajustes/CreditsScreen.kt`, `app/src/main/java/dev/lockemon/ui/theme/Components.kt`, `app/src/main/java/dev/lockemon/ui/theme/Tokens.kt`
- Delete: `app/src/main/res/font/lexend_regular.ttf`, `app/src/main/res/font/lexend_semibold.ttf`, `pixelify_sans_bold.ttf` si nada la usa
- Test: `app/src/test/java/dev/lockemon/ui/theme/ComponentsTest.kt` y las pruebas de esas pantallas

- [ ] **Step 1:** Cambia cualquier `InkButton`, `InkSwitch` o `StickyNote` que quede en esas pantallas por `MenuWindow`, una fila de OPCIONES o un `TextBox`. Los errores y avisos sueltos (los del `fail()` de AppNav) se muestran en un `TextBox`.
- [ ] **Step 2:** Borra `InkButton`, `InkIconButton`, `Bookmarks`, `IndexTabs`, `Line`, `StickyNote` e `InkSwitch` y sus pruebas en `ComponentsTest`. Mantén `PlayerPin` y `MedalBadge`. Borra de `Tokens.kt` lo que ya no se use y las fuentes sin referencias.
- [ ] **Step 3: Run** `./gradlew :app:testDebugUnitTest` → PASS; `grep -rn "InkButton\|Lexend\|lexend" app/src/main` no devuelve nada.
- [ ] **Step 4: Commit** `refactor(app): un solo sistema visual; fuera los componentes del Diario de entrenador`.

### Task 8: Bienvenida: profesor centrado, teclado OTROS y nombre de 12

**Files:**
- Modify: `app/src/main/java/dev/lockemon/ui/welcome/WelcomeScreen.kt` (`Spotlight`), `app/src/main/java/dev/lockemon/ui/welcome/WelcomeFlow.kt`, `app/src/main/java/dev/lockemon/ui/gba/GbaKeyboard.kt`
- Test: `app/src/test/java/dev/lockemon/ui/welcome/WelcomeScreenTest.kt`, `app/src/test/java/dev/lockemon/ui/gba/GbaComponentsTest.kt`

**Interfaces:**
- Produces: `const val TRAINER_NAME_LENGTH = 12`. `GbaKeyboard` con tres páginas: MAYÚS → minús → OTROS. La tecla de comandos muestra el nombre de la siguiente página y SELECT (`Key.ButtonSelect`) avanza igual. OTROS = `"0123456789!?¿¡.,-:'/&()+"`; quita de la lista cualquier carácter que la letra pinte como cuadro vacío.

- [ ] **Step 1: Write the failing tests:**
  - `keyboardOtrosTypesDigits`: pulsar la tecla de comandos dos veces y luego «7» añade «7».
  - `keyboardSelectCycles`: con `pressKey(Key.ButtonSelect)` dos veces se ve la tecla «0».
  - `keyboardRespectsMaxLengthOnOtros`: con `maxLength = 2` y el valor «AB», pulsar «7» no cambia el valor; BORRA deja «A».
  - `trainerNameTwelve`: en `WelcomeFlow.typing("ABCDEFGHIJKLMN")` el nombre queda en «ABCDEFGHIJKL».
  - `spotlightCentered`: el centro vertical del nodo `spotlight` (añade el testTag) está a menos de 24 dp del centro del hueco sobre el diálogo.
- [ ] **Step 2: Run** `--tests '*WelcomeScreenTest*' --tests '*GbaComponentsTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - En `Spotlight`, `BiasAlignment(0f, 0.6f)` pasa a `Alignment.Center`.
  - El teclado añade la página OTROS y el ciclo de páginas.
  - Comprueba los glifos de OTROS dibujando cada uno en una prueba de Robolectric, o con `Paint.hasGlyph` sobre la fuente.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): profesor centrado, teclado con números y nombre de 12 caracteres`.

### Task 9: DESIGN.md, comprobación en el móvil y relevo

**Files:**
- Modify: `DESIGN.md`, `docs/RELEVO.md`, `docs/perf/fase-1.md`

- [ ] **Step 1:** Reescribe `DESIGN.md` con el sistema de la spec: principios, color, letra, los cinco tipos de ventana con su función, pestañas, movimiento y accesibilidad. Quita «Diario de entrenador».
- [ ] **Step 2:** Instala el release en el CPH2797 y recorre la bienvenida (con un nombre de 12 caracteres y números), Mis salas, el Diario, la ficha de un jugador, Dar recompensa, Partida y OPCIONES. Guarda capturas en el scratchpad y revisa que no quede ningún texto en Lexend ni ningún botón viejo.
- [ ] **Step 3:** Repite el macrobenchmark de `docs/perf/fase-1.md`. El arranque debe quedarse en menos de 1000 ms, con un P90 de frameOverrun por debajo de 0. Anota el resultado.
- [ ] **Step 4:** Actualiza `docs/RELEVO.md` con el resultado, las pruebas y lo que falte.
- [ ] **Step 5: Commit** `docs: sistema de diseño Ventanas Esmeralda y relevo`.
