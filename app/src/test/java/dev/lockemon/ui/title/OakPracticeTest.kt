package dev.lockemon.ui.title

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.SectionTabs
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OakPracticeTest {
    @get:Rule val compose = createComposeRule()

    private fun tap(vararg tags: String) {
        for (tag in tags) compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    @Test fun demoPreservesTheTeamAndOnlyNavigatesAfterExplicitConsent() {
        val exits = mutableListOf<OakPath?>()
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            OakGuide { exits.add(it) }
        }
        tap("oak-TOUR")
        compose.onNodeWithTag("demo-random").assertIsFocused()
        tap("demo-CLASSIC")
        compose.onNodeWithText("Para este reto", substring = true).assertExists()
        tap("demo-random", "demo-seed-202", "demo-MUDKIP", "demo-walk")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Mudkip").assertExists()
        tap("demo-walk", "demo-walk")
        compose.onNodeWithText("Wurmple").assertExists()
        tap("demo-catch", "demo-retry")
        compose.onNodeWithText("Ya capturaste a Wurmple", substring = true).assertExists()
        tap("demo-run", "demo-pause", "demo-options", "demo-loss", "demo-back")
        compose.onNodeWithTag("demo-loss").assertIsFocused()
        tap("demo-loss", "demo-save", "demo-resume")
        compose.onNodeWithText("Mudkip").assertExists()
        tap("demo-friends", "demo-join", "demo-routes")
        compose.onNodeWithTag("tab-PARTIDA").assertIsFocused()
        tap("tab-DIARIO")
        compose.onNodeWithText("Busca la pestaña PARTIDA", substring = true).assertExists()
        tap("tab-PARTIDA", "tab-PREMIOS", "demo-claim", "tab-TORNEOS")
        val name = compose.onNodeWithContentDescription("Nombre del torneo")
        name.performScrollTo().performClick().performTextClearance()
        name.performTextInput("M")
        name.assertIsFocused().performTextInput("i copa")
        name.assertTextContains("Mi copa")
        tap("format-level_cap", "review-cup", "cancel", "review-cup")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Mi copa").assertExists()
        compose.onNodeWithTag("create").assertIsFocused()
        tap("create", "demo-font")
        compose.onNodeWithTag("demo-font").assertIsOn()
        tap("demo-font")
        compose.onNodeWithTag("demo-font").assertIsOff()
        tap("demo-summary")
        compose.onNodeWithText("Mudkip").assertExists()
        assertEquals(emptyList(), exits)
        tap("demo-start")
        assertEquals(listOf<OakPath?>(OakPath.LOCAL), exits)
    }

    @Test fun resizingTextRestoresTheHighlightedTabAfterScrollingChanges() {
        val scale = mutableFloatStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale.floatValue)) {
                SectionTabs(Section.entries, Section.PREMIOS, {}, practice = Section.TORNEOS)
            }
        }
        val goal = compose.onNodeWithTag("tab-TORNEOS")
        for (size in listOf(2f, 1f)) {
            goal.assertIsFocused()
            compose.onNodeWithTag("tab-PREMIOS").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
            compose.runOnIdle { scale.floatValue = size }
            goal.assertIsFocused()
        }
    }

    @Test fun returningFromTouchScrollToAControllerTargetsTheLessonTab() {
        val mode = mutableStateOf(InputMode.Touch)
        val manager = object : InputModeManager {
            override val inputMode get() = mode.value
            @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
            override fun requestInputMode(inputMode: InputMode): Boolean = false
        }
        compose.setContent {
            CompositionLocalProvider(LocalInputModeManager provides manager) {
                SectionTabs(Section.entries, Section.PREMIOS, {}, practice = Section.TORNEOS)
            }
        }
        compose.onNodeWithTag("tab-TORNEOS").assertIsNotFocused()
        compose.runOnIdle { mode.value = InputMode.Keyboard }
        compose.onNodeWithTag("tab-TORNEOS").assertIsFocused()
    }

    @Test fun leavingPracticeReturnsToTrainerWithoutChangingPreferences() {
        compose.setContent {
            AdventureHome("boy", { error("Opened game") }, { error("Opened room") }, { error("Changed settings") })
        }
        tap("home-trainer", "oak-replay", "oak-TOUR", "demo-back")
        compose.onNodeWithTag("oak-TOUR").assertIsFocused()
        tap("oak-TOUR", "demo-random", "demo-seed-101", "demo-TORCHIC", "demo-exit")
        compose.onNodeWithTag("oak-replay").assertExists()
    }
}
