package dev.lockemon.ui.sala

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.dabomstew.pkrandom.MiscTweak
import com.dabomstew.pkrandom.Settings
import dev.lockemon.data.LivesRule
import dev.lockemon.data.RoomRandomizer
import dev.lockemon.data.Rules
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import dev.lockemon.game.ZxSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReglamentoScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun tapTag(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    @Test
    fun choosingPresetReturnsItWithoutOverrides() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        tapTag("option-preset-altomando")
        compose.onNodeWithTag("option-preset-altomando").assertIsSelected()
        compose.onNodeWithText("5 vidas (por jugador) · Original").assertExists()
        assertEquals(null, chosen)
        compose.onNodeWithTag("option-create").performClick()
        assertEquals(RulesChoice(RulesPreset.ALTOMANDO), chosen)
    }

    @Test
    fun livesStepperHiddenWithoutLivesAndBuildsOverride() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        compose.onNodeWithTag("lives-count").assertDoesNotExist()
        tapTag("lives-mode-player")
        compose.onNodeWithTag("lives-count").assertExists()
        tapTag("lives-count-inc")
        compose.onNodeWithTag("option-create").performClick()
        assertEquals(RulesChoice(RulesPreset.CLASICO, lives = LivesRule("player", 6)), chosen)
    }

    @Test
    fun unchangedScreenSendsClasicoPresetOnly() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        compose.onNodeWithText("PASO 3/3 · CONFIGURAR SALA").assertExists()
        compose.onNodeWithTag("option-create").performClick()
        assertEquals(RulesChoice(RulesPreset.CLASICO), chosen)
    }

    @Test
    fun storedRulesCanBeEditedWhileRandomizerIsReadOnly() {
        var chosen: RulesChoice? = null
        val saved = Rules(
            lives = LivesRule("group", 6),
            afterBadge = "egg",
            randomizer = RoomRandomizer(seed = 42, version = 2, seedMode = "personal", settings = RandomPreset.ROUTES.settings().toString()),
        )
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, initial = saved) }
        compose.onNodeWithText("6 vidas (del grupo) · Randomizado · individual").assertExists()
        tapTag("after-badge-none")
        compose.onNodeWithTag("rules-tab-1").performClick()
        compose.onNodeWithText("RANDOMIZADO DE LA SALA").assertExists()
        compose.onNodeWithText("Semilla individual por jugador (base 42)").assertExists()
        compose.onNodeWithTag("option-random-preset-routes").assertDoesNotExist()
        compose.onNodeWithTag("option-create").performClick()
        assertEquals("none", chosen?.afterBadge)
        assertEquals(saved.lives, chosen?.lives)
    }

    @Test
    fun captureAndEconomyChangesBuildOverridesAndPresetsResetDefaults() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, initial = Rules()) }
        tapTag("capture-duplicates")
        compose.onNodeWithTag("capture-notes").performScrollTo().performTextInput("Sin repetir MTs.")

        compose.onNodeWithTag("rules-tab-2").performClick()
        tapTag("economy-stock-potion")
        compose.onNodeWithTag("option-create").performClick()
        assertEquals(false, chosen?.captureRules?.duplicates)
        assertEquals("Sin repetir MTs.", chosen?.captureRules?.notes)
        assertEquals(listOf("rare-candy", "mystery-egg"), chosen?.shop?.items?.map { it.item })

        // Cambiar al preset Tranquila restablece monedas y catálogo
        compose.onNodeWithTag("rules-tab-0").performClick()
        tapTag("option-preset-tranquila")
        compose.onNodeWithTag("rules-tab-2").performClick()
        compose.onNodeWithText("400 ₽").assertExists()
        compose.onNodeWithTag("economy-price-revive").assertExists()
    }

    @Test
    fun dsRoomKeepsPersonalSeedAndChosenPreset() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, nds = true) }
        compose.onNodeWithTag("rules-tab-1").performClick()
        tapTag("option-random-preset-routes")
        tapTag("seed-mode-true")
        compose.onNodeWithTag("option-create").performClick()
        val options = assertNotNull(chosen?.randomizer)
        assertTrue(options.personal)
        assertEquals(RandomPreset.ROUTES.settings().toString(), options.settings)
    }

    @Test
    fun randomPresetAndContextualHidingWork() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        compose.onNodeWithTag("rules-tab-1").performClick()

        // Con Original, Calidad de vida y sub-opciones dependientes de salvajes no se muestran
        compose.onNodeWithTag("zx-qol-dex").assertDoesNotExist()
        tapTag("random-group-1")
        compose.onNodeWithTag("zx-wild-no-leg").assertDoesNotExist()
        tapTag("zx-wild-mod-1")
        compose.onNodeWithTag("zx-wild-no-leg").assertExists()

        // Seleccionar Equilibrado + semilla individual y editar una opción
        tapTag("option-random-preset-routes")
        compose.onNodeWithTag("zx-qol-dex").assertExists()
        tapTag("seed-mode-true")
        tapTag("zx-wild-no-leg")
        compose.onNodeWithTag("random-custom-badge").assertExists()

        compose.onNodeWithTag("option-create").performClick()
        val options = assertNotNull(chosen?.randomizer)
        val settings = ZxSettings.decode(assertNotNull(options.settings))
        assertEquals(2, options.version)
        assertEquals(true, options.personal)
        assertFalse(settings.isBlockWildLegendaries)
        assertEquals(Settings.StartersMod.RANDOM_WITH_TWO_EVOLUTIONS, settings.startersMod)
        assertTrue((settings.currentMiscTweaks and MiscTweak.NATIONAL_DEX_AT_START.value) != 0)
    }

    @Test
    fun backButtonInvokesOnBack() {
        var back = 0
        compose.setContent { ReglamentoScreen({}, { back++ }) }
        compose.onNodeWithTag("option-back").performClick()
        assertEquals(1, back)
    }

    @Test
    fun highEconomyValuesPreserveLargeAmountsOnDecrement() {
        var chosen: RulesChoice? = null
        val saved = Rules(
            coins = dev.lockemon.data.CoinRules(badge = 50_000, capture = 2_500),
            shop = dev.lockemon.data.ShopRules(open = true, items = listOf(dev.lockemon.data.ShopEntry("potion", 35_000))),
        )
        compose.setContent { ReglamentoScreen({ chosen = it }, {}, initial = saved) }
        compose.onNodeWithTag("rules-tab-2").performClick()
        tapTag("economy-coins-badge-dec")
        tapTag("economy-coins-capture-dec")
        tapTag("economy-price-potion-dec")
        compose.onNodeWithTag("option-create").performClick()
        assertEquals(49_950, chosen?.coins?.badge)
        assertEquals(2_495, chosen?.coins?.capture)
        assertEquals(34_950, chosen?.shop?.items?.single()?.price)
    }

    @Test
    fun independentWildFlagsStayEditableAfterResettingWildModAndRaceModeRemoved() {
        var chosen: RulesChoice? = null
        compose.setContent { ReglamentoScreen({ chosen = it }, {}) }
        compose.onNodeWithTag("rules-tab-1").performClick()
        tapTag("option-random-preset-chaos")
        tapTag("random-group-1")
        tapTag("zx-wild-mod-0")
        compose.onNodeWithTag("zx-wild-items").assertExists()
        tapTag("zx-wild-items")
        tapTag("random-group-6")
        compose.onNodeWithTag("zx-misc-race").assertDoesNotExist()
        compose.onNodeWithTag("option-create").performClick()
        val settings = ZxSettings.decode(assertNotNull(chosen?.randomizer?.settings))
        assertEquals(Settings.WildPokemonMod.UNCHANGED, settings.wildPokemonMod)
        assertFalse(settings.isRandomizeWildPokemonHeldItems)
    }
}
