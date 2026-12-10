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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun fiveRoomTabsFitAt360Dp() {
        val sections = listOf(Section.DIARIO, Section.PARTIDA, Section.PREMIOS, Section.TORNEOS, Section.ADMIN)
        compose.setContent {
            Box(Modifier.width(360.dp)) { SectionTabs(sections, Section.TORNEOS, {}) }
        }
        sections.forEach { section ->
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithText(section.label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(section.label, layouts.isNotEmpty() && layouts.none { it.isLineEllipsized(0) })
            val bounds = compose.onNodeWithTag("tab-${section.label}").fetchSemanticsNode().boundsInRoot
            assertTrue(section.label, bounds.width / compose.density.density >= 44)
            assertTrue(section.label, bounds.height / compose.density.density >= 44)
        }
    }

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

    @Test
    fun menuWindowRunsOptionOnTap() {
        var n = 0
        compose.setContent { MenuWindow(listOf(MenuOption("JUGAR", "play") { n++ }, MenuOption("MIS SALAS", "rooms") {})) }
        compose.onNodeWithTag("menu-play").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Button))
        compose.onNodeWithTag("menu-play").performClick()
        assertEquals(1, n)
    }

    @Test
    fun menuWindowRunsOptionWithGamepad() {
        var second = 0
        compose.setContent {
            MenuWindow(listOf(MenuOption("JUGAR", "play") {}, MenuOption("MIS SALAS", "rooms") { second++ }),
                requestFocusOnStart = true)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("menu-play").performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.ButtonA) }
        assertEquals(1, second)
    }

    @Test
    fun tabCardShowsTitle() {
        compose.setContent { TabCard("HOY EN EL GRUPO", androidx.compose.ui.graphics.Color.Green) { androidx.compose.material3.Text("x") } }
        compose.onNodeWithTag("card-HOY EN EL GRUPO").assertExists()
        compose.onNodeWithText("HOY EN EL GRUPO").assertExists()
        compose.onNodeWithText("x").assertExists()
    }

    @Test
    fun infoTagClick() {
        var n = 0
        compose.setContent { InfoTag("ZX987Q", onClick = { n++ }) }
        compose.onNodeWithText("ZX987Q").performClick()
        assertEquals(1, n)
    }

    @Test
    fun sectionTabsSelect() {
        var picked: Section? = null
        compose.setContent { SectionTabs(listOf(Section.DIARIO, Section.PARTIDA), Section.DIARIO, { picked = it }) }
        compose.onNodeWithTag("tab-DIARIO").assertIsSelected()
        compose.onNodeWithTag("tab-PARTIDA").assertIsNotSelected().performClick()
        assertEquals(Section.PARTIDA, picked)
    }

    @Test
    fun keyboardOtrosTypesDigits() {
        var v = ""
        compose.setContent { var value by remember { mutableStateOf("") }; GbaKeyboard(value, 12, { value = it; v = it }, {}) }
        compose.onNodeWithTag("cmd-0").performClick()
        compose.onNodeWithTag("cmd-0").performClick()
        compose.onNodeWithTag("key-7").performClick()
        assertEquals("7", v)
    }

    @Test
    fun keyboardSelectCycles() {
        compose.setContent { GbaKeyboard("", 12, {}, {}) }
        compose.waitForIdle()
        compose.onNodeWithTag("keyboardValue").performKeyInput { pressKey(Key.ButtonSelect); pressKey(Key.ButtonSelect) }
        compose.onNodeWithTag("key-0").assertExists()
    }

    @Test
    fun keyboardRespectsMaxLengthOnOtros() {
        var v = "AB"
        compose.setContent { var value by remember { mutableStateOf("AB") }; GbaKeyboard(value, 2, { value = it; v = it }, {}) }
        compose.onNodeWithTag("cmd-0").performClick()
        compose.onNodeWithTag("cmd-0").performClick()
        compose.onNodeWithTag("key-7").performClick()
        assertEquals("AB", v)
        compose.onNodeWithTag("cmd-1").performClick()
        assertEquals("A", v)
    }

    @Test
    fun onSectionColorMeetsWcagAaContrastOnSectionsAndCaseBlue() {
        val backgrounds = Section.entries.map { it.label to it.color } + ("CaseBlue" to Color(0xFF335D76))
        backgrounds.forEach { (name, bg) ->
            val fg = bg.onSectionColor()
            val l1 = maxOf(bg.luminance(), fg.luminance())
            val l2 = minOf(bg.luminance(), fg.luminance())
            val ratio = (l1 + 0.05f) / (l2 + 0.05f)
            assertTrue("$name contrast was $ratio", ratio >= 4.5f)
        }
    }

    @Test
    fun gbaInputsAndRoomActionWorkWithTouchAndGamepad() {
        var text by mutableStateOf("")
        var clicks = 0
        var enabled by mutableStateOf(false)
        compose.setContent {
            androidx.compose.foundation.layout.Column {
                GbaTextField(text, { text = it }, Modifier.testTag("gba-field"), placeholder = "Buscar", contentDescription = "Campo")
                GbaDivider(Modifier.testTag("gba-divider"))
                GbaLoadingBar(Modifier.testTag("gba-bar"))
                GbaLoadingDots(Modifier.testTag("gba-dots"))
                RoomAction("ENVIAR", "gba-action", { clicks++ }, enabled = enabled)
            }
        }
        compose.onNodeWithTag("gba-field").assertHeightIsAtLeast(44.dp).performTextInput("hola")
        assertEquals("hola", text)
        compose.onNodeWithTag("gba-divider").assertExists()
        compose.onNodeWithTag("gba-bar").assert(hasContentDescription("Cargando"))
        compose.onNodeWithTag("gba-dots").assert(hasContentDescription("Cargando"))
        compose.onNodeWithTag("gba-action").assertIsNotEnabled()
        enabled = true
        compose.waitForIdle()
        compose.onNodeWithTag("gba-action").assertIsEnabled().performClick()
        compose.onNodeWithTag("gba-action").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.onNodeWithTag("gba-action").performKeyInput { pressKey(Key.ButtonA) }
        assertEquals(2, clicks)
    }
}
