# Avance rápido Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un botón ⏩ en el marco de consola que alterna la velocidad de la emulación entre 1×, 2× y 4×, con el sonido silenciado por encima de 1×.

**Architecture:** La velocidad se guarda en `GameOptions` (DataStore) y se aplica a `GLRetroView.frameSpeed` (Int, LibretroDroid 0.13.2). `ConsoleShell` gana una tecla de pantalla más, y el mando usa R2.

**Tech Stack:** Compose, LibretroDroid 0.13.2, DataStore.

**Spec:** `docs/superpowers/specs/2026-12-02-antes-del-piloto-design.md` (sección 4).

## Global Constraints

- Velocidades: `listOf(1, 2, 4)`, en ese ciclo.
- Con velocidad > 1, `GLRetroView.audioEnabled = false`; al volver a 1, se restaura.
- El `SaveWatcher` y el sondeo de SRAM cada 2 s no cambian.

## Review Focus

- Pausar con velocidad 4× y reanudar: debe seguir a 4× y con el sonido silenciado. Prueba en la tarea 1.
- Salir del juego a 4× y volver a entrar: arranca a 4× (velocidad recordada). Prueba en la tarea 1.
- Guardar en el juego a 4×: el guardado se sube igual. Comprobación en el móvil en la tarea 2.
- Pulsar el botón ⏩ no debe pulsar también una tecla del juego que esté debajo o al lado. Prueba en la tarea 2.
- Girar el móvil a 2× conserva la velocidad. Prueba en la tarea 2.

---

### Task 1: Velocidad en opciones y en la sesión de juego

**Files:**
- Modify: `app/src/main/java/dev/lockemon/data/Preferences.kt` (o donde viva `GameOptions`; búscalo con `grep -rn "class GameOptions"`), `app/src/main/java/dev/lockemon/game/EmulatorScreen.kt` (`GameSession`), `app/src/main/java/dev/lockemon/ui/ajustes/OptionsScreen.kt`
- Test: `app/src/test/java/dev/lockemon/data/PreferencesTest.kt`, `app/src/test/java/dev/lockemon/ui/ajustes/OptionsAndCreditsTest.kt`

**Interfaces:**
- Produces:
  - `GameOptions.speed: Int = 1`
  - `fun nextSpeed(current: Int): Int` (1→2→4→1; cualquier otro valor → 1)
  - `GameSession.setSpeed(speed: Int)`, que aplica `frameSpeed` y `audioEnabled`
  - fila de OPCIONES «VELOCIDAD» con valores «1×», «2×» y «4×»

- [ ] **Step 1: Write the failing tests:**
  - `nextSpeed(1)==2`, `nextSpeed(2)==4`, `nextSpeed(4)==1` y `nextSpeed(3)==1`;
  - `PreferencesTest`: guardar `speed = 4` y leerlo devuelve 4;
  - `OptionsAndCreditsTest`: la fila `option-speed` cicla «1×» → «2×».
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*PreferencesTest*' --tests '*OptionsAndCreditsTest*'` → FAIL.
- [ ] **Step 3: Implement.** `GameSession` aplica la velocidad de las opciones al crear la vista y en `resume()`.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(app): velocidad de emulación en opciones`.

### Task 2: Botón ⏩ y mando

**Files:**
- Modify: `app/src/main/java/dev/lockemon/game/ConsoleShell.kt` (`ShellLayout` gana `speed: Rect`; `shellLayout` lo coloca junto a `menu`; se dibuja con la etiqueta de la velocidad), `app/src/main/java/dev/lockemon/game/GamepadInput.kt` (R2 → `onSpeed`), `app/src/main/java/dev/lockemon/game/EmulatorScreen.kt`
- Test: `app/src/test/java/dev/lockemon/game/ConsoleShellTest.kt`, `app/src/test/java/dev/lockemon/game/GamepadInputTest.kt`

**Interfaces:**
- Consumes: `nextSpeed` y `GameSession.setSpeed` (tarea 1).
- Produces: `ConsoleShell(onKey, onMenu, onSpeed: () -> Unit, speed: Int, screen)`.

- [ ] **Step 1: Write the failing tests:**
  - `ConsoleShellTest`:
    - `speedRectDoesNotOverlapKeys`: en los dos diseños (vertical y apaisado) y con los tamaños de botón de `ButtonSize`, `speed` no corta a ningún rectángulo de `controls`, y `keysAt(s, speed.center)` está vacío;
    - el click en el nodo `key-speed` llama a `onSpeed`.
  - `GamepadInputTest`: `KEYCODE_BUTTON_R2` con una fuente de mando llama a `onSpeed` y no se reenvía al núcleo.
- [ ] **Step 2: Run** `--tests '*ConsoleShellTest*' --tests '*GamepadInputTest*'` → FAIL.
- [ ] **Step 3: Implement.**
  - **Vertical:** ⏩ a la derecha del botón de pausa, del mismo tamaño.
  - **Apaisado:** junto a SELECT/START.
  - **Etiqueta:** «⏩» a 1× y «2×» o «4×» a más velocidad, con la letra del juego.
  - **Al tocar:** `onSpeed` guarda `nextSpeed` en las opciones y la sesión lo aplica.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5:** En el CPH2797:
  - activa 4× en plena partida y comprueba que el juego va visiblemente más rápido y sin sonido;
  - guarda a 4× y comprueba que la snapshot llega al servidor;
  - gira el móvil y comprueba que sigue a 4×.
- [ ] **Step 6: Commit** `feat(app): botón de avance rápido en la consola` y actualiza `docs/RELEVO.md`.
