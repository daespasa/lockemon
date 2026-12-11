package dev.lockemon.game.assist

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.lockemon.data.GameOptions
import dev.lockemon.game.AssetGameData
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.Stats
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
@OptIn(ExperimentalTestApi::class)
class AssistantScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun typeChartCanConsultADualType() {
        val data = GameAssistantData(AssetGameData(compose.activity), GameVersion.EMERALD_EN, null, null)
        compose.setContent {
            GameAssistantDialog(AssistPage.TYPES, data, GameOptions(), true, null,
                RouteSave(null, emptySet()), {}, {}, {})
        }
        compose.onNodeWithTag("assist-mode-1").performClick()
        compose.onNodeWithTag("assist-primary-dragon").performScrollTo().performClick()
        compose.onNodeWithTag("assist-secondary-flying").performScrollTo().performClick()
        compose.onNodeWithTag("assist-effectiveness-16").performScrollTo().assertTextContains("Hielo", substring = true)
    }

    @Test
    fun routeEncountersAppearOnlyAfterEnablingSpoilers() {
        val data = GameAssistantData(AssetGameData(compose.activity), GameVersion.EMERALD_EN, null, null)
        compose.setContent {
            var options by remember { mutableStateOf(GameOptions()) }
            GameAssistantDialog(AssistPage.ROUTE, data, options, true, RouteDisplay("Ruta 101", false),
                RouteSave("Ruta 101", setOf(16)), {}, { update -> options = update(options) }, {})
        }
        compose.onNodeWithText("Zona del último guardado").assertExists()
        compose.onNodeWithText("Captura registrada").assertExists()
        compose.onNodeWithText("Poochyena", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("assist-spoilers").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Poochyena", substring = true), timeoutMillis = 5_000)
        compose.onNodeWithTag("assist-spoilers").performScrollTo().performClick()
        compose.onNodeWithText("Poochyena", substring = true).assertDoesNotExist()
    }

    @Test
    fun liveHoennSpeciesUsesInternalIdAndHidesBattleValuesByDefault() {
        val data = GameAssistantData(AssetGameData(compose.activity), GameVersion.EMERALD_EN, null, null)
        val treecko = BattleOpponent(277, 10, listOf(BattleType.GRASS), 19, Stats(30, 20, 20, 21, 22, 23))
        compose.setContent {
            GameAssistantStrip(data, LiveGameInfo(null, false, listOf(treecko)), null, GameOptions(battleAssist = true))
        }
        compose.onNodeWithText("Treecko", substring = true).assertExists()
        compose.onNodeWithText("Sin modificadores", substring = true).assertDoesNotExist()
    }

    @Test
    fun canConsultSpeciesWithoutLiveSupport() {
        val data = GameAssistantData(AssetGameData(compose.activity), GameVersion.EMERALD_EN, null, null)
        compose.setContent {
            GameAssistantDialog(AssistPage.SPECIES, data, GameOptions(), false, null,
                RouteSave(null, null), {}, {}, {})
        }
        compose.onNodeWithTag("assist-species-name").performTextInput("252")
        compose.onNodeWithText("Treecko", substring = true).assertExists()
    }

    @Test
    fun generatedSequelCatalogIncludesBasculin() {
        val guide = compose.activity.assets.open("gamedata/encounters.tsv").bufferedReader().useLines {
            EncounterGuide.read(it, "black-2")
        }
        assertEquals(listOf(EncounterEntry(550, 5, 15)), guide.at("Ruta 19").single { it.method == "surf" }.pokemon)
    }
}
