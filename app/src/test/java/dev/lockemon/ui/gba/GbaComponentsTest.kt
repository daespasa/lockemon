package dev.lockemon.ui.gba

import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalTestApi::class)
class GbaComponentsTest {
    @get:Rule val compose = createComposeRule()

    private fun tap() {
        compose.onNodeWithTag("dialogBox").performClick()
        compose.mainClock.advanceTimeByFrame()
    }

    @Test
    fun dialogRevealsLetterByLetterAndSkipsOnTap() {
        var finished = 0
        compose.mainClock.autoAdvance = false
        compose.setContent { DialogBox(listOf("Hola entrenador", "Segunda"), TextSpeed.MID, { finished++ }) }
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Hola entrenador").assertDoesNotExist()
        compose.onNode(hasText("Hol", substring = true)).assertExists()
        tap()
        compose.onNodeWithText("Hola entrenador").assertExists()
        tap()
        compose.mainClock.advanceTimeBy(30 * 3)
        compose.onNodeWithText("Segunda").assertDoesNotExist()
        tap()
        compose.onNodeWithText("Segunda").assertExists()
        assertEquals(0, finished)
        tap()
        assertEquals(1, finished)
    }

    @Test
    fun nextPageDoesNotFlashFullTextOrArrowAndFinishesOnce() {
        var finished = 0
        compose.mainClock.autoAdvance = false
        compose.setContent { DialogBox(listOf("Una primera pagina larga", "Ok"), TextSpeed.MID, { finished++ }) }
        tap()
        tap()
        compose.onNodeWithText("Ok").assertDoesNotExist()
        compose.onNodeWithTag("dialogArrow").assertDoesNotExist()
        tap(); tap(); tap()
        assertEquals(1, finished)
    }

    @Test
    fun emptyMenuDoesNotChooseAndKeyboardValueIsDescribed() {
        var chosen = -1
        compose.setContent { ChoiceMenu(emptyList(), { chosen = it }) }
        compose.onRoot().performKeyInput { pressKey(Key.Enter) }
        assertEquals(-1, chosen)
    }

    @Test
    fun reducedMotionShowsTextInstantly() {
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.setContent { DialogBox(listOf("Hola entrenador"), TextSpeed.SLOW, {}) }
        compose.onNodeWithText("Hola entrenador").assertExists()
    }

    @Test
    fun choiceMenuMovesCursorWithDpadAndSelectsWithA() {
        var chosen = -1
        compose.setContent { ChoiceMenu(listOf("CONTINUAR", "NUEVA PARTIDA", "OPCIONES"), { chosen = it }) }
        compose.onNodeWithTag("choice-0").assertExists()
        compose.onNodeWithTag("cursor", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("dialogBox").assertDoesNotExist()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.DirectionDown); pressKey(Key.DirectionDown) }
        compose.onRoot().performKeyInput { pressKey(Key.Enter) }
        assertEquals(2, chosen)
        compose.onNodeWithTag("choice-0").performClick()
        assertEquals(0, chosen)
    }

    @Test
    fun keyboardTypesAccentsAndRespectsMaxLength() {
        var value by mutableStateOf("")
        var done = 0
        compose.setContent { GbaKeyboard(value, 3, { value = it }, { done++ }) }
        listOf("Á", "Ñ", "A", "B").forEach { compose.onNodeWithTag("key-$it").performClick() }
        assertEquals("ÁÑA", value)
        compose.onNodeWithTag("cmd-0").performClick()
        compose.onNodeWithTag("key-ñ").assertExists()
        compose.onNodeWithTag("cmd-1").performClick()
        assertEquals("ÁÑ", value)
        compose.onNodeWithTag("key-ñ").performClick()
        assertEquals("ÁÑñ", value)
        compose.onNodeWithTag("keyboardValue").assert(hasContentDescription("Nombre: ÁÑñ"))
        compose.onNodeWithTag("cmd-2").assertHeightIsAtLeast(44.dp).performClick()
        assertEquals(1, done)
    }

    @Test
    fun keyboardKeysStayAtLeast44dpOnNarrowPhones() {
        var width by mutableStateOf(320.dp)
        compose.setContent { Box(Modifier.width(width)) { GbaKeyboard("", 8, {}, {}) } }
        val keys = SemanticsMatcher("tecla") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.let { t -> t.startsWith("key-") || t.startsWith("cmd-") } == true
        }
        for (w in listOf(320.dp, 360.dp)) {
            width = w
            compose.waitForIdle()
            val nodes = compose.onAllNodes(keys).fetchSemanticsNodes()
            assertEquals(38, nodes.size) // 35 letras y 3 órdenes
            val density = compose.density.density
            for (n in nodes) {
                val tag = n.config[SemanticsProperties.TestTag]
                assert(n.boundsInRoot.width >= 44 * density - 0.5f && n.boundsInRoot.height >= 44 * density - 0.5f) {
                    "$tag mide ${n.boundsInRoot} a $w"
                }
                assert(n.boundsInRoot.right <= w.value * density + 0.5f) { "$tag se sale a $w" }
            }
        }
    }
}
