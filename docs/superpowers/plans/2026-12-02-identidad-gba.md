# Identidad GBA y cierre de la fase 1: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que abrir Lockemon se sienta como encender Pokémon Esmeralda (título, bienvenida del profesor, OPCIONES, ventanas y texto de GBA, transiciones, emulador con marco de consola), y cerrar los pendientes de la fase 1.

**Architecture:** Una librería de componentes de juego en `app/.../ui/gba/` (fuente, ventanas, diálogo letra a letra, menú con cursor, teclado, transiciones) sobre la que se rehacen el título, la bienvenida, Mis salas, OPCIONES, créditos, Diario, Partida y el emulador. Las preferencias van en DataStore. Los recursos de la comunidad se descargan con `tools/assets/` y se acreditan.

**Tech Stack:** Kotlin, Jetpack Compose, DataStore Preferences, LibretroDroid 0.13.2, Robolectric. Mismas versiones que la fase 1.

**Spec:** `docs/superpowers/specs/2026-12-02-identidad-gba-design.md` (y `docs/superpowers/specs/2026-12-01-lockemon-design.md` para el producto).

## Global Constraints

- Paquete `dev.lockemon`, minSdk 26, Compose. Nada de WebView.
- Textos de juego con la fuente GBA (o Pixelify Sans si no hay ninguna con licencia redistribuible); textos técnicos con Lexend.
- Todo recurso de terceros va acreditado en `app/src/main/assets/gamedata/CREDITS.md` y en la pantalla de créditos, con su licencia. Aviso legal fan-made, sin ánimo de lucro y sin ROMs, literal de la spec.
- Objetivos táctiles de 44 dp como mínimo. Se respeta «Quitar animaciones» del sistema (`Settings.Global.ANIMATOR_DURATION_SCALE == 0` desactiva transiciones y el texto letra a letra).
- Sin regresiones de rendimiento: arranque en frío por debajo de 1 s y P90 de frameOverrunMs por debajo de 0 en el Diario.
- Todo lo navegable funciona con la cruceta y A/B del mando o el teclado, y también tocando.
- Commits en español.

## Review Focus

1. El texto letra a letra no debe bloquear: tocar durante la animación muestra la página entera, y tocar otra vez avanza. Test en la Task 2.
2. La bienvenida no puede perder datos al girar el móvil ni al volver de segundo plano (estado guardable). Test en la Task 4.
3. Los errores de red o de credenciales se muestran en el diálogo y permiten reintentar sin repetir toda la introducción. Test en la Task 4.
4. Las preferencias de OPCIONES se aplican al instante y sobreviven a reiniciar. Test en la Task 5.
5. El marco del emulador no tapa la pantalla de juego en móviles estrechos (360 dp) ni en horizontal. Test en la Task 7.

---

### Task 1: Cierre de la fase 1 (copia de guardado y cierre inesperado)

**Files:** `app/src/main/java/dev/lockemon/game/SaveWatcher.kt`, `EmulatorScreen.kt`, tests en `app/src/test/java/dev/lockemon/game/`.

- [ ] Antes de sobrescribir un `.sav` cuyo contenido actual se puede leer con una SRAM que no se puede leer, renombra el actual a `<nombre>.sav.bak`. Conserva solo la última copia `.bak`. Test: un `.sav` legible seguido de una SRAM estable de `0xFF` deja el `.bak` idéntico al original.
- [ ] Investiga el cierre de la pantalla de juego sin error visto en el móvil el 2026-12-02. El proceso siguió vivo y la app volvió al Diario tras pulsaciones simuladas con `adb shell input swipe` de 300–450 ms sobre la cruceta. Revisa `BackHandler`, el ciclo de vida de `GameSession`, el manejo de pausa y reanudación y si una pulsación larga se interpreta como un gesto. Corrige la causa si la encuentras, con un test. Si no la encuentras, añade un registro (`Log.i("EmulatorScreen", motivo)`) en cada camino que cierra la pantalla, para diagnosticarlo en el móvil.
- [ ] `./gradlew :app:testDebugUnitTest`. Commit `fix(app): copia del guardado y diagnóstico de cierre del juego`.

### Task 2: Componentes de juego (fuente, ventanas, diálogo, menú, teclado)

**Files:** crear `app/src/main/java/dev/lockemon/ui/gba/{GbaFont.kt,GbaWindow.kt,DialogBox.kt,ChoiceMenu.kt,GbaKeyboard.kt}`, `app/src/main/res/font/` (la fuente elegida), `tools/assets/` (descarga y licencia si procede), tests en `app/src/test/java/dev/lockemon/ui/gba/`.

**Interfaces (producidas):**
- `val GbaText: TextStyle`.
- `enum class FrameStyle { CLASSIC, EMERALD, PAPER }`.
- `@Composable fun GbaWindow(frame: FrameStyle = LocalFrameStyle.current, modifier: Modifier = Modifier, content: @Composable () -> Unit)`.
- `@Composable fun DialogBox(pages: List<String>, speed: TextSpeed, onFinished: () -> Unit, modifier: Modifier = Modifier)`, con `enum class TextSpeed { SLOW, MID, FAST }` (milisegundos por letra: 60, 30, 8).
- `@Composable fun ChoiceMenu(options: List<String>, onChoose: (Int) -> Unit, initial: Int = 0)`.
- `@Composable fun GbaKeyboard(value: String, maxLength: Int, onChange: (String) -> Unit, onDone: () -> Unit)`.
- `val LocalFrameStyle` y `val LocalTextSpeed` (CompositionLocal).

**Pasos:**
- [ ] Elige la fuente. Busca una fuente de estilo texto de GBA Gen 3 cuya licencia permita redistribuirla (OFL, CC BY o CC0) y anota en el informe la fuente, el enlace y la licencia. Si no hay ninguna, usa Pixelify Sans y dilo.
- [ ] Tests (Robolectric + Compose):
  - `dialogRevealsLetterByLetterAndSkipsOnTap`: con el reloj de test, a mitad de animación se ve parte del texto; un toque muestra la página entera; otro toque pasa de página; al final llama a `onFinished`.
  - `choiceMenuMovesCursorWithDpadAndSelectsWithA`.
  - `keyboardTypesAccentsAndRespectsMaxLength`.
  - `reducedMotionShowsTextInstantly`.
- [ ] Implementa. El marco de `GbaWindow` se dibuja con Canvas, en píxeles enteros, sin imágenes externas.
- [ ] Commit `feat(app): componentes de juego de estilo GBA`.

### Task 3: Logo, pantalla de título, icono y arranque

**Files:** `app/src/main/java/dev/lockemon/ui/title/{TitleScreen.kt,LockemonLogo.kt}`, `app/src/main/res/mipmap-*` y `drawable` del icono adaptable, `values/themes.xml` (Splash API), tests.

- [ ] El logo «LOCKEMON» es un `ImageVector` propio: letras gruesas con relleno amarillo `#FFCB05`, contorno azul `#2A75BB` y una sombra. Hay también una versión pixel art de 32×32 para el icono.
- [ ] La pantalla de título lleva:
  - cielo con degradado por bandas en píxeles (no suave) y nubes que se desplazan;
  - la silueta de un Pokémon icónico (sprite de PokeAPI/sprites de Rayquaza en negro);
  - «PULSA START» parpadeando a 1 Hz;
  - «© fans de Lockemon · sin ánimo de lucro» en pequeño.
  - Tocar o pulsar START o A lleva a la bienvenida si no hay sesión, y a Mis salas si la hay.
- [ ] Pantalla de arranque de Android con el icono y el fondo de la marca.
- [ ] Tests: `startNavigatesToWelcomeWithoutSession`, `startNavigatesToRoomsWithSession`.
- [ ] Commit `feat(app): logo y pantalla de título`.

### Task 4: Bienvenida del profesor (registro e inicio de sesión)

**Files:** `app/src/main/java/dev/lockemon/ui/welcome/{WelcomeScreen.kt,WelcomeFlow.kt}`; descarga de sprites de entrenador (Oak, Abedul, protagonistas chico y chica de Gen 3) en `tools/assets/` hacia `assets/gamedata/sprites/trainers/`; reemplaza `ui/auth/AuthScreen.kt`; tests.

**Interfaces:**
- Consume `AuthRepository.register(email, password, name)` y `AuthRepository.login(email, password)`, o los nombres reales que existan; léelos en el código.
- `WelcomeFlow` es una máquina de estados pura y testeable: estados `Intro`, `AskAccount`, `Gender`, `Name`, `Credentials`, `Submitting`, `Error(msg)` y `Done`, con un estado guardable para girar el móvil.

**Pasos:**
- [ ] El guion es el de la spec. El avatar elegido se guarda en el perfil del usuario: campo `avatar` en `users` ("boy" o "girl"), con una migración nueva en `server/pb_migrations/` y su test en `server/tests/test_api.py`.
- [ ] La dirección del servidor va en una opción avanzada plegada dentro de la pantalla de credenciales. En las compilaciones debug viene precargada con `http://127.0.0.1:8090`.
- [ ] Tests:
  - `welcomeRegistersWithNameFromKeyboard`;
  - `wrongPasswordShowsProfessorErrorAndRetriesFromCredentials`;
  - `rotationKeepsTypedName`;
  - el test de la migración del servidor.
- [ ] Créditos de los sprites de entrenador (Showdown/Smogon) en `CREDITS.md`.
- [ ] Commit `feat(app): bienvenida del profesor como registro`.

### Task 5: Mis salas, OPCIONES, créditos y aviso legal

**Files:** `ui/sala/SalaPickerScreen.kt` (rehacer), `ui/ajustes/{OptionsScreen.kt,CreditsScreen.kt}` (OPCIONES sustituye a AjustesScreen), `data/Preferences.kt` (DataStore), tests.

- [ ] Mis salas al estilo CONTINUAR o NUEVA PARTIDA: una `GbaWindow` por sala con nombre, juego, medallas del jugador, tiempo y número de jugadores; acciones «Unirse con un código» (`GbaKeyboard`) y «Crear sala».
- [ ] OPCIONES con estas filas: velocidad del texto, marco, sonido (sí/no), tamaño de los botones del emulador (S, M o L), vibración, servidor (avanzado), créditos y aviso legal, y cerrar sesión. Se cambian con izquierda y derecha o tocando, se guardan en DataStore y se aplican al instante con los CompositionLocal de la Task 2.
- [ ] Créditos con desplazamiento lento, con todas las fuentes y el aviso legal literal de la spec.
- [ ] Tests: `optionsPersistAcrossRestart`, `frameStyleAppliesImmediately`, `creditsContainLegalNotice`.
- [ ] Commit `feat(app): mis salas, opciones y créditos con estilo de juego`.

### Task 6: Transiciones y rediseño del Diario y la Partida

**Files:** `ui/gba/Transitions.kt`, `ui/AppNav.kt`, `ui/diario/*`, `ui/partida/*`, tests.

- [ ] Transiciones:
  - `FadeTransition` (negro o blanco, 250 ms);
  - `BattleSwirl` (remolino de unos 600 ms dibujado con Canvas);
  - `ShrinkToMap` (fin de la bienvenida).
  - Todas se desactivan con «Quitar animaciones».
- [ ] Diario y Partida: los paneles pasan a `GbaWindow` y los textos de juego a `GbaText`. Los sprites dan un salto de dos fotogramas al tocarlos. El resto de datos y la estructura se mantienen.
- [ ] Tests: los existentes del Diario y la Partida siguen pasando (ajusta los selectores si cambian los textos, sin perder lo que comprueban); añade `transitionsDisabledWithReducedMotion`.
- [ ] Commit `feat(app): transiciones de juego y Diario con ventanas GBA`.

### Task 7: Emulador con marco de consola y menú de pausa

**Files:** `game/EmulatorScreen.kt` (solo la capa de controles y el marco; no toques la lógica de guardado), `game/ConsoleShell.kt`, tests.

- [ ] `ConsoleShell`:
  - carcasa con el color de la marca, pantalla con bisel y proporción 3:2 entera cuando quepa;
  - cruceta en cruz con zona de toque diagonal;
  - A y B en diagonal, START y SELECT, L y R;
  - estado pulsado visible y vibración opcional desde OPCIONES;
  - tamaños S, M y L.
  - En horizontal, controles a los lados.
- [ ] Menú de pausa al pulsar el botón de menú o atrás: «Continuar», «Guardar estado», «Ajustes» y «Salir del juego». «Salir» guarda primero, como ahora.
- [ ] Tests: `shellKeepsScreenVisibleAt360dpPortraitAndLandscape`, `pauseMenuExitWaitsForSave`, `diagonalTouchSendsTwoDirections`.
- [ ] Commit `feat(app): marco de consola y menú de pausa en el emulador`.

### Task 8: Verificación en el móvil

- [ ] La hace el controlador, no un subagente: instala, recorre título, bienvenida (registro nuevo), Mis salas, OPCIONES, créditos, Diario, Partida y juego; captura pantallas en `docs/perf/` (no en git si contienen datos privados); repite el macrobenchmark y anota las cifras en `docs/perf/fase-1.md` (sección identidad).
