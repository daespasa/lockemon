package dev.lockemon.game

import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.lockemon.data.ButtonSize
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ConsoleShellTest {
    @get:Rule val compose = createComposeRule()

    private fun Rect.overlaps(o: Rect) = left < o.right && o.left < right && top < o.bottom && o.top < bottom

    @Test
    fun shellKeepsScreenVisibleAt360dpPortraitAndLandscape() {
        val sizes = listOf(360f to 640f, 360f to 780f, 640f to 360f, 800f to 360f)
        for (density in listOf(2f, 2.625f, 3f)) for ((wDp, hDp) in sizes) for (buttons in ButtonSize.entries) {
            val w = wDp * density
            val h = hDp * density
            val s = shellLayout(w, h, density, buttons)
            val case = "${wDp}x$hDp dp, densidad $density, botones $buttons"
            val bounds = Rect(0f, 0f, w, h)
            assertTrue("pantalla fuera: $case ${s.screen}", s.screen.left >= 0 && s.screen.top >= 0 &&
                s.screen.right <= w && s.screen.bottom <= h)
            assertEquals("proporción 3:2: $case", 1.5f, s.screen.width / s.screen.height, 0.01f)
            // Ocupa al menos dos tercios del ancho en vertical y el 40 % del alto en horizontal.
            if (wDp < hDp) assertTrue("pantalla pequeña: $case", s.screen.width >= w * 0.66f)
            else assertTrue("pantalla pequeña: $case", s.screen.height >= h * 0.4f)
            val scale = s.screen.width / 240f
            if (scale >= 1f) assertEquals("escala entera: $case", scale.roundToInt().toFloat(), scale, 0.001f)
            val bezel = s.screen.inflate(10 * density)
            assertFalse("la cruceta ampliada entra en el bisel: $case", s.dpadReach.overlaps(bezel))
            assertTrue("zona de la cruceta: $case", s.dpadReach.contains(s.dpad.center) && s.dpadReach.width >= s.dpad.width)
            s.controls.forEachIndexed { i, c ->
                assertFalse("control $i tapa la pantalla: $case", c.overlaps(s.screen))
                assertTrue("control $i fuera: $case $c", c.left >= 0 && c.top >= 0 && c.right <= bounds.right && c.bottom <= bounds.bottom)
                assertTrue("control $i menor de 44 dp: $case", c.width >= 44 * density - 0.5f && c.height >= 44 * density - 0.5f)
                s.controls.drop(i + 1).forEach { o -> assertFalse("controles solapados: $case $c $o", c.overlaps(o)) }
            }
        }
    }

    @Test
    fun diagonalTouchSendsTwoDirections() {
        val events = mutableListOf<Pair<Int, Boolean>>()
        compose.setContent {
            Box(Modifier.size(360.dp, 640.dp)) { ConsoleShell({ k, down -> events += k to down }, {}) {} }
        }
        compose.onNodeWithTag("dpad").performTouchInput {
            down(Offset(width * 0.9f, height * 0.1f))
        }
        compose.runOnIdle {
            assertEquals(setOf(KeyEvent.KEYCODE_DPAD_UP to true, KeyEvent.KEYCODE_DPAD_RIGHT to true), events.toSet())
            events.clear()
        }
        // Deslizar hasta la flecha derecha suelta arriba y mantiene derecha.
        compose.onNodeWithTag("dpad").performTouchInput { moveTo(Offset(width * 0.95f, height * 0.5f)) }
        compose.runOnIdle {
            assertEquals(listOf(KeyEvent.KEYCODE_DPAD_UP to false), events)
            events.clear()
        }
        compose.onNodeWithTag("dpad").performTouchInput { up() }
        compose.runOnIdle { assertEquals(listOf(KeyEvent.KEYCODE_DPAD_RIGHT to false), events) }
    }

    @Test
    fun pauseMenuExitWaitsForSave() {
        val writes = CompletableDeferred<Unit>()
        var closed by mutableStateOf(false)
        var exited = false
        compose.setContent {
            val scope = rememberCoroutineScope()
            PauseMenu(saving = closed, covered = false, onContinue = {}, onSettings = {},
                onExit = { scope.leaveGame({ closed = true }, { writes.await() }, { exited = true }) })
        }
        compose.onNodeWithText("SALIR DEL JUEGO").performClick()
        compose.waitForIdle()
        assertTrue(closed)
        assertFalse(exited)
        compose.onNodeWithText("Guardando la partida…").assertExists()
        writes.complete(Unit)
        compose.waitForIdle()
        assertTrue(exited)
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun pauseMenuRegainsFocusAfterSettings() {
        var covered by mutableStateOf(false)
        var settings = 0
        compose.setContent {
            Box {
                // Hace de GLRetroView: una vista enfocable en modo táctil que puede quedarse el foco.
                AndroidView({ android.view.View(it).apply { isFocusable = true; isFocusableInTouchMode = true } }, Modifier.size(10.dp))
                PauseMenu(saving = false, covered = covered, onContinue = {}, onSettings = { settings++ }, onExit = {})
                // Como OPCIONES: se lleva el foco mientras tapa el menú.
                if (covered) {
                    val focus = remember { FocusRequester() }
                    Box(Modifier.size(10.dp).focusRequester(focus).focusable())
                    LaunchedEffect(Unit) { focus.requestFocus() }
                }
            }
        }
        compose.waitForIdle()
        covered = true
        compose.waitForIdle()
        covered = false
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onRoot().performKeyInput { pressKey(Key.ButtonA) }
        compose.runOnIdle { assertEquals(1, settings) }
    }

    @Test
    fun gamepadModeTogglesMenuWhilePaused() {
        var toggles = 0
        GamepadInput.target = null
        GamepadInput.onMenu = { toggles++ }
        try {
            val up = KeyEvent(0, 0, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_MODE, 0, 0, 0, 0, 0, InputDevice.SOURCE_GAMEPAD)
            val down = KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_MODE, 0, 0, 0, 0, 0, InputDevice.SOURCE_GAMEPAD)
            assertTrue(GamepadInput.onKey(down))
            assertTrue(GamepadInput.onKey(up))
            assertTrue(GamepadInput.onKey(up))
            assertEquals(2, toggles)
        } finally {
            GamepadInput.onMenu = null
        }
    }

    @Test
    fun speedButtonIsSeparateFromKeys() {
        for (density in listOf(2f, 3f)) for ((w, h) in listOf(360f to 780f, 800f to 360f)) for (buttons in ButtonSize.entries) {
            val s = shellLayout(w * density, h * density, density, buttons)
            assertTrue("⏩ entre los controles", s.speed in s.controls)
            assertEquals(emptySet<Int>(), keysAt(s, s.speed.center))
        }
    }

    @Test
    fun speedButtonCallsOnSpeed() {
        var taps = 0
        compose.setContent { ConsoleShell({ _, _ -> }, {}, { taps++ }) {} }
        compose.onNodeWithTag("key-speed").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(1, taps)
    }

    @Test
    fun gamepadR2ChangesSpeedWithoutReachingTheGame() {
        var speeds = 0
        GamepadInput.target = null
        GamepadInput.onSpeed = { speeds++ }
        try {
            val up = KeyEvent(0, 0, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_R2, 0, 0, 0, 0, 0, InputDevice.SOURCE_GAMEPAD)
            val down = KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_R2, 0, 0, 0, 0, 0, InputDevice.SOURCE_GAMEPAD)
            assertTrue(GamepadInput.onKey(down))
            assertTrue(GamepadInput.onKey(up))
            assertEquals(1, speeds)
        } finally {
            GamepadInput.onSpeed = null
        }
    }

    @Test
    fun pendingRewardsNoticeDismissesOnTapAndSavedBadgeShows() {
        var dismissed by mutableStateOf(false)
        var showSaved by mutableStateOf(true)
        compose.setContent {
            Box(Modifier.size(360.dp, 640.dp)) {
                EmulatorNotices(
                    error = null,
                    pendingRewards = 2,
                    dismissedRewards = dismissed,
                    onDismissRewards = { dismissed = true },
                    showSaved = showSaved,
                )
            }
        }
        compose.onNodeWithTag("saved-notice").assertExists()
        compose.onNodeWithText("Guardado").assertExists()
        compose.onNodeWithTag("pendingRewards").assertExists().performClick()
        compose.onNodeWithTag("pendingRewards").assertDoesNotExist()
    }
}
