package dev.lockemon.ui.sala

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.LivesRule
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import dev.lockemon.data.Rules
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
        compose.onNodeWithText("Alto Mando").assertExists()
        compose.onNodeWithText("Vidas · 3 · por jugador").assertExists()
        assertEquals(null, chosen)
        tap("create")
        assertEquals(RulesChoice(RulesPreset.ALTOMANDO), chosen)
    }

    @Test
    fun advancedOptionsBuildOverrides() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("preset-clasico")
        tap("advanced")
        compose.onNodeWithText("NINGUNA").assertExists()
        tap("lives") // NINGUNA -> POR JUGADOR, empieza en 3
        compose.onNodeWithText("POR JUGADOR").assertExists()
        tap("livescount"); tap("livescount")
        compose.onNodeWithText("5").assertExists()
        tap("review")
        compose.onNodeWithText("Vidas · 5 · por jugador").assertExists()
        tap("create")
        assertEquals(RulesChoice(RulesPreset.CLASICO, lives = LivesRule("player", 5)), chosen)
    }

    @Test
    fun livesCountHiddenWithoutLives() {
        compose.setContent { ReglamentoScreen({}, {}) }
        tap("preset-clasico")
        tap("advanced")
        compose.onNodeWithTag("option-livescount").assertDoesNotExist()
        tap("lives")
        compose.onNodeWithTag("option-livescount").assertExists()
    }

    @Test
    fun unchangedAdvancedSendsPresetOnly() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("preset-clasico")
        tap("advanced")
        tap("review")
        tap("create")
        assertEquals(RulesChoice(RulesPreset.CLASICO), chosen)
    }

    @Test
    fun storedRulesCanBeReviewedAndEditedAfterCreation() {
        var chosen: RulesChoice? = null
        val saved = Rules(lives = LivesRule("group", 6), afterBadge = "egg")
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, initial = saved) }
        compose.onNodeWithText("Vidas · 6 · del grupo").assertExists()
        tap("advanced")
        tap("after-badge")
        tap("review")
        compose.onNodeWithText("Tras cada medalla · nada").assertExists()
        tap("create")
        assertEquals("none", chosen?.afterBadge)
        assertEquals(saved.lives, chosen?.lives)
    }

    @Test
    fun adminEditsCaptureRulesAndRemovesShopStock() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, initial = Rules()) }
        tap("advanced")
        tap("capture-rules")
        tap("duplicates")
        compose.onNode(hasSetTextAction()).performTextInput("Sin repetir MTs.")
        tap("done-captures")
        tap("economy-rules")
        tap("stock-potion")
        tap("done-economy")
        tap("review")
        tap("create")
        assertEquals(false, chosen?.captureRules?.duplicates)
        assertEquals("Sin repetir MTs.", chosen?.captureRules?.notes)
        assertEquals(listOf("rare-candy", "revive", "mystery-egg"), chosen?.shop?.items?.map { it.item })
    }

    @Test
    fun randomPresetCanBeEditedWithIndividualSeeds() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tap("preset-clasico")
        tap("advanced")
        tap("randomizer")
        tap("random-preset-routes")
        tap("random-seed-mode")
        tap("random-group-1")
        tap("zx-Excluir legendarios salvajes")
        tap("done-random-section")
        tap("done-randomizer")
        tap("review")
        tap("create")
        val options = requireNotNull(chosen?.randomizer)
        val settings = dev.lockemon.game.ZxSettings.decode(requireNotNull(options.settings))
        assertEquals(2, options.version)
        assertEquals(true, options.personal)
        assertEquals(false, settings.isBlockWildLegendaries)
        assertEquals(com.dabomstew.pkrandom.Settings.StartersMod.RANDOM_WITH_TWO_EVOLUTIONS, settings.startersMod)
    }

    @Test
    fun backReturns() {
        var back = 0
        compose.setContent { ReglamentoScreen({}, { back++ }) }
        compose.onNodeWithTag("reglamento").performKeyInput { pressKey(androidx.compose.ui.input.key.Key.Escape) }
        assertEquals(1, back)
    }

    @Test
    fun reviewExposesRandomizerDirectlyAndRuleAmountResetsOnPresetChange() {
        compose.setContent { ReglamentoScreen({}, {}) }
        compose.onNodeWithText("PASO 3/3 · REGLAS").assertExists()
        tap("preset-clasico")
        compose.onNodeWithTag("option-randomizer").assertExists()
        tap("randomizer")
        compose.onNodeWithText("RANDOMIZADO DE SALA").assertExists()
        tap("done-randomizer")
        compose.onNodeWithText("REGLAMENTO DEL LOCKE").assertExists()
        tap("advanced")
        tap("economy-rules")
        compose.onNodeWithContentDescription("Monedas por medalla").performTextReplacement("777")
        compose.onNodeWithText("777").assertExists()
        tap("done-economy")
        tap("review")
        tap("presets")
        tap("preset-altomando")
        tap("advanced")
        tap("economy-rules")
        compose.onNodeWithContentDescription("Monedas por medalla").assertTextContains("300")
    }
}
