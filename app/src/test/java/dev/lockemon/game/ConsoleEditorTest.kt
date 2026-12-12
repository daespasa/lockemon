package dev.lockemon.game

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ConsoleEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test fun profilesRecoverIndependentlyAndRejectForeignDesigns() {
        val design = ConsoleDesign(theme = 2).change(Part.A, Placement(.5f, .8f))
        val data = Consoles(mapOf("gba-v" to ConsoleProfiles().save(design), "nds-h" to
            ConsoleProfiles().save(ConsoleDesign(display = Display.SIDE))))
        assertEquals(data, Consoles.read(data.encode()))
        assertEquals(design, Consoles.read(data.encode().replace("SIDE", "INVALID")).profiles["gba-v"]?.current)
        val raw = Json.encodeToString(DesignFile("gba-v", design))
        assertEquals(design, readDesign(raw.byteInputStream(), "gba-v"))
        for (invalid in listOf(raw.replace("gba-v", "nds-v"), raw.replace("0.5", "1.5"), " ".repeat(8193),
            Json.encodeToString(DesignFile("gba-v", design.change(Part.PAUSE, Placement(hidden = true)))))) {
            assertFailsWith<IllegalArgumentException> { readDesign(invalid.byteInputStream(), "gba-v") }
        }
    }

    @Test fun controlsAndScreenStayInBoundsAndHiddenButtonsNeverFire() {
        for (ds in listOf(false, true)) for (space in listOf(Size(360f, 640f), Size(740f, 360f))) {
            val base = classicParts(ds, space.width, space.height, 1f, ButtonSize.M)
            val design = ConsoleDesign().change(Part.SCREEN, Placement(.9f, .9f, 10f))
                .change(Part.A, Placement(.1f, .1f, 2f, hidden = true))
                .change(Part.PAUSE, Placement(1f, 1f, .25f))
            val positions = design.arrange(base, space, 1f, ds)
            for (r in positions.values) {
                assertTrue(r.left >= 0 && r.top >= 0 && r.right <= space.width + .01f && r.bottom <= space.height + .01f)
                assertTrue(r.width >= 43.99 && r.height >= 43.99)
            }
            assertNotEquals(Part.A, positions.hit(positions.getValue(Part.A).center, design, false))
            assertEquals(Part.PAUSE, positions.hit(positions.getValue(Part.PAUSE).center, design, true))
        }
    }

    @Test fun changingDsDisplayKeepsTheGameAboveTheControlsUntilExplicitZoom() {
        for (size in listOf(Size(320f, 616f), Size(640f, 320f))) {
            val base = classicParts(true, size.width, size.height, 1f, ButtonSize.M)
            val reserved = base.getValue(Part.SCREEN)
            for (mode in Display.entries) {
                val design = ConsoleDesign(display = mode)
                val screen = design.arrange(base, size, 1f, true).getValue(Part.SCREEN)
                assertEquals(mode.ratio, screen.width / screen.height, .001f)
                assertEquals(reserved.center.x, screen.center.x, .01f)
                assertEquals(reserved.center.y, screen.center.y, .01f)
                assertTrue(screen.width <= reserved.width + .01f && screen.height <= reserved.height + .01f)
                val legacy = design.change(Part.SCREEN, Placement(.5f, .5f))
                assertEquals(screen, legacy.arrange(base, size, 1f, true).getValue(Part.SCREEN))
                val smaller = legacy.change(Part.SCREEN, legacy.placement(Part.SCREEN, true).copy(scale = .9f))
                assertEquals(screen.center.y, smaller.arrange(base, size, 1f, true).getValue(Part.SCREEN).center.y, .01f)
                val zoom = design.change(Part.SCREEN, Placement(.5f, .5f, 10f))
                assertTrue(zoom.arrange(base, size, 1f, true).getValue(Part.SCREEN).width > screen.width)
            }
        }
    }

    @Test fun styleAlonePreservesSmallPad() {
        val base = classicParts(false, 360f, 640f, 1f, ButtonSize.S)
        assertEquals(base, ConsoleDesign(theme = 1).arrange(base, Size(360f, 640f), 1f, false))
    }

    @Test fun editingBothOrientationsPreservesEachHistory() {
        var wide by mutableStateOf(false)
        var options = GameOptions()
        compose.setContent {
            Box(if (wide) Modifier.size(270.dp, 210.dp) else Modifier.size(210.dp, 270.dp)) {
                PlayerConsole(false, true, {}, { options = it(options) }, { _, _ -> }, {}, {}, {}, {}) {}
            }
        }
        compose.onNodeWithText("100%").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.runOnIdle { wide = true }
        compose.onNodeWithText("100%").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.runOnIdle { wide = false }
        compose.onNodeWithText("90%").assertExists()
        compose.onNodeWithText("Deshacer").performClick()
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle {
            assertEquals(100, options.consoles.profiles.getValue("gba-v").current[Part.PAD].opacity)
            assertEquals(90, options.consoles.profiles.getValue("gba-h").current[Part.PAD].opacity)
        }
    }

    @Test fun stylusUsesNativeCoordinatesAndOnlyTheLowerDisplay() {
        val screen = Rect(10f, 30f, 210f, 130f)
        val upperLeft = Offset(60f, 55f)
        val lowerRight = Offset(160f, 105f)
        for (mode in Display.entries) {
            assertNull(mode.stylus(Offset.Zero, screen))
            assertEquals(if (mode in listOf(Display.REVERSE, Display.SWAP, Display.BOTTOM)) Offset(.25f, .25f) else null,
                mode.stylus(upperLeft, screen))
            assertEquals(if (mode in listOf(Display.STACK, Display.SIDE, Display.BOTTOM)) Offset(.75f, .75f) else null,
                mode.stylus(lowerRight, screen))
        }
    }

    @Test fun stickTracksBeyondItsEdgeAndReleasesOnLift() {
        val events = mutableListOf<Pair<Int, Boolean>>()
        val design = ConsoleProfiles().save(ConsoleDesign(stick = true))
        val options = GameOptions(consoles = Consoles(mapOf("gba-v" to design, "gba-h" to design)))
        compose.setContent {
            CompositionLocalProvider(LocalGameOptions provides options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    PlayerConsole(false, false, {}, {}, { key, down -> events += key to down }, {}, {}, {}, {}) {}
                }
            }
        }
        compose.onNodeWithContentDescription("Velocidad ${options.speed}×").assertExists()
        compose.onNodeWithContentDescription("Derecha").performTouchInput {
            down(center)
            moveTo(center + Offset(width * 2f, 0f))
        }
        val right = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        compose.runOnIdle { assertEquals(listOf(right to true), events) }
        compose.onNodeWithContentDescription("Derecha").performTouchInput { up() }
        compose.runOnIdle { assertEquals(listOf(right to true, right to false), events); events.clear() }
        val pad = compose.onNodeWithContentDescription("Derecha").fetchSemanticsNode().boundsInRoot.center
        val a = compose.onNodeWithContentDescription("A").fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput {
            down(0, pad)
            down(1, a)
        }
        compose.runOnIdle {
            assertEquals(setOf(right to true, Part.A.button!! to true), events.toSet())
        }
        compose.onRoot().performTouchInput { cancel() }
        compose.runOnIdle {
            assertEquals(setOf(right to false, Part.A.button!! to false), events.takeLast(2).toSet())
        }
    }

    @Test fun editorBlocksEmptySpaceWithoutSendingKeysOrPen() {
        var touches = 0
        var editing by mutableStateOf(true)
        compose.setContent {
            Box(Modifier.size(360.dp, 640.dp)) {
                Box(Modifier.fillMaxSize().clickable { touches++ })
                if (editing) PlayerConsole(true, true, {}, {}, { _, _ -> touches++ },
                    { touches++ }, { touches++ }, {}, { touches++ }) {
                    Box(Modifier.fillMaxSize().clickable { touches++ })
                }
            }
        }
        fun tapMargin() = compose.onRoot().performTouchInput { click(Offset(3f, 3f)) }
        tapMargin()
        compose.onNodeWithText("Rejilla no").performScrollTo().performClick()
        tapMargin()
        compose.runOnIdle {
            assertEquals(0, touches)
            editing = false
        }
        tapMargin()
        compose.runOnIdle { assertEquals(1, touches) }
    }

    @Test fun draggingAButtonIsASingleUndoableChange() {
        var options = GameOptions()
        compose.setContent {
            Box(Modifier.size(360.dp, 640.dp)) {
                PlayerConsole(false, true, {}, { options = it(options) }, { _, _ -> }, {}, {}, {}, {}) {}
            }
        }
        compose.onNodeWithText("Barra ↑").performClick()
        val a = compose.onNodeWithText("A")
        val start = a.fetchSemanticsNode().boundsInRoot.center
        a.performTouchInput { swipe(center, center - Offset(60f, 60f)) }
        val end = a.fetchSemanticsNode().boundsInRoot.center
        assertTrue(end.x < start.x && end.y < start.y, "Inicio $start, final $end, barra " + compose.onNodeWithText("Guardar").fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText("Deshacer").performClick()
        assertEquals(start, a.fetchSemanticsNode().boundsInRoot.center)
        compose.onNodeWithText("Rehacer").performClick()
        compose.onNodeWithText("Guardar").performClick()
        assertNotNull(options.consoles.profiles.values.single().current[Part.A].x)
    }

    @Test fun draftCanBeReversedAndSavedWithoutReplacingTheSurface() {
        var options by mutableStateOf(GameOptions())
        var editing by mutableStateOf(true)
        var starts = 0
        compose.setContent {
            CompositionLocalProvider(LocalGameOptions provides options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    PlayerConsole(false, editing, { editing = false }, { options = it(options) },
                        { _, _ -> }, {}, {}, {}, {}) {
                        DisposableEffect(Unit) { starts++; onDispose {} }
                    }
                }
            }
        }
        compose.onNodeWithText("100%").performClick()
        compose.onNodeWithText("Deshacer").performClick()
        compose.onNodeWithText("100%").assertExists()
        compose.onNodeWithText("Rehacer").performClick()
        compose.onNodeWithText("90%").assertExists()
        assertTrue(options.consoles.profiles.isEmpty())
        compose.onNodeWithText("Guardar").performClick()
        compose.runOnIdle {
            assertEquals(90, options.consoles.profiles.values.single().current[Part.PAD].opacity)
            assertEquals(1, starts)
        }
    }
}
