package dev.lockemon.ui.sala

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.LivesRule
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalTestApi::class)
class ReglamentoScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun tap(tag: String) = compose.onNodeWithTag("option-$tag").performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun choosingPresetReturnsIt() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("preset-altomando")
        assertEquals(RulesChoice(RulesPreset.ALTOMANDO), chosen)
    }

    @Test
    fun advancedOptionsBuildOverrides() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("advanced")
        compose.onNodeWithText("NINGUNA").assertExists()
        tap("lives") // NINGUNA -> POR JUGADOR, empieza en 3
        compose.onNodeWithText("POR JUGADOR").assertExists()
        tap("livescount"); tap("livescount")
        compose.onNodeWithText("5").assertExists()
        tap("create")
        assertEquals(RulesChoice(RulesPreset.CLASICO, lives = LivesRule("player", 5)), chosen)
    }

    @Test
    fun livesCountHiddenWithoutLives() {
        compose.setContent { ReglamentoScreen({}, {}) }
        tap("advanced")
        compose.onNodeWithTag("option-livescount").assertDoesNotExist()
        tap("lives")
        compose.onNodeWithTag("option-livescount").assertExists()
    }

    @Test
    fun unchangedAdvancedSendsPresetOnly() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("advanced")
        tap("create")
        assertEquals(RulesChoice(RulesPreset.CLASICO), chosen)
    }

    @Test
    fun backReturns() {
        var back = 0
        compose.setContent { ReglamentoScreen({}, { back++ }) }
        compose.onNodeWithTag("reglamento").performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Escape) }
        assertEquals(1, back)
    }
}
