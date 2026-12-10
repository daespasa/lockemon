package dev.lockemon.ui.partida

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.input.key.Key
import dev.lockemon.gen3.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private object SummaryData : GameData {
    override fun species(internalId: Int) = if (internalId == 280) SpeciesInfo(280, 255, "Torchic", "Torchic", listOf("fire"),
        GrowthRate.MEDIUM_SLOW, listOf(66), base = Stats(45, 60, 40, 45, 70, 50)) else null
    override fun item(gen3Id: Int) = if (gen3Id == 13) ItemInfo(13, "Poción", "Potion", "potion") else null
    override fun move(id: Int) = if (id == 10) MoveInfo(10, "Arañazo", "Scratch", 35, 40, 100, "normal", "Araña con afiladas garras.") else null
    override fun ability(id: Int) = if (id == 66) AbilityInfo(66, "Mar Llamas", "Blaze", "Sube ataques tipo FUEGO.") else null
    override fun locationName(mapGroup: Int, mapNum: Int): String? = null
    override fun metLocationName(id: Int) = if (id == 16) "Ruta 101" else null
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MonSummaryTest {
    @get:Rule val compose = createComposeRule()

    // De caja (sin stats guardadas), Firme (pid 3): sube At y baja AtEsp.
    private fun torchic(isEgg: Boolean = false, moves: List<Int> = listOf(10, 0, 0, 0)) = Pokemon(3, 77, "", "Dani", 280, 13, 135, 70,
        moves, listOf(35, 0, 0, 0), Stats(0, 0, 0, 0, 0, 0), Stats(31, 31, 31, 31, 31, 31),
        isEgg, 0, 16, 5, null, null, null, ppBonuses = 0, metLevel = 5)

    @Test
    fun infoPage() {
        compose.setContent { MonSummary(torchic(), SummaryData) {} }
        compose.onNodeWithText("Torchic", substring = true).assertExists()
        compose.onNodeWithText("Nv. 5").assertExists()
        compose.onNodeWithText("FUEGO").assertExists()
        compose.onNodeWithText("Firme").assertExists()
        compose.onNodeWithText("Poción").assertExists()
        listOf("Ruta 101", "70", "135", "44").forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun statsPage() {
        compose.setContent { MonSummary(torchic(), SummaryData) {} }
        compose.onNodeWithTag("summary-STATS").performClick()
        // Calculadas con las fórmulas de Gen 3: 21 PS, 13 At (Firme), 10 Def, 11 AtEsp (Firme), 11 DefEsp, 11 Vel.
        listOf("21/21", "13", "10").forEach { compose.onAllNodesWithText(it).onFirst().assertExists() }
        compose.onNodeWithTag("stat-up-1").assertTextEquals("13")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Sube por naturaleza"))
        compose.onNodeWithTag("stat-down-4").assertTextEquals("11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Baja por naturaleza"))
        compose.onNodeWithText("ATAQUE ▲").assertExists()
        compose.onNodeWithText("AT. ESP. ▼").assertExists()
        compose.onNodeWithText("Mar Llamas").assertExists()
        compose.onNodeWithText("Sube ataques tipo FUEGO.").assertExists()
    }

    @Test
    fun movesPage() {
        compose.setContent { MonSummary(torchic(moves = listOf(10, 0, 0, 0)), SummaryData) {} }
        compose.onNodeWithTag("summary-MOVES").performClick()
        compose.onNodeWithText("Arañazo").assertExists()
        compose.onNodeWithText("PP 35/35").assertExists()
        compose.onNodeWithText("Pot. 40").assertExists()
        compose.onNodeWithText("Prec. 100").assertExists()
        compose.onAllNodesWithText("—").assertCountEquals(3)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun shoulderButtonsWrapAndPpUsesTheBonuses() {
        compose.setContent { MonSummary(torchic().copy(ppBonuses = 3), SummaryData) {} }
        val summary = compose.onNodeWithTag("mon-summary")
        summary.performKeyInput { pressKey(Key.ButtonL1) }
        compose.onNodeWithText("PP 35/56").assertExists()
        summary.performKeyInput { pressKey(Key.ButtonR1) }
        compose.onNodeWithText("Ruta 101").assertExists()
    }

    @Test
    fun unknownMoveShowsDash() {
        compose.setContent { MonSummary(torchic(moves = listOf(999, 0, 0, 0)), SummaryData) {} }
        compose.onNodeWithTag("summary-MOVES").performClick()
        compose.onAllNodesWithText("—").assertCountEquals(4)
    }

    @Test
    fun eggShowsOnlyCycles() {
        compose.setContent { MonSummary(torchic(isEgg = true), SummaryData) {} }
        compose.onNodeWithText("Huevo").assertExists()
        compose.onNodeWithTag("summary-STATS").assertDoesNotExist()
        compose.onNodeWithText("Torchic", substring = true).assertDoesNotExist()
    }

    @Test
    fun noEditOptions() {
        var closed = 0
        compose.setContent { MonSummary(torchic(), SummaryData) { closed++ } }
        val tag = androidx.compose.ui.semantics.SemanticsProperties.TestTag
        val menus = compose.onAllNodes(SemanticsMatcher("menu tag") {
            it.config.getOrElseNullable(tag) { null }?.startsWith("menu-") == true
        }).fetchSemanticsNodes().map { it.config[tag] }
        assertEquals(listOf("menu-close-summary"), menus)
        compose.onNodeWithTag("menu-close-summary").performClick()
        assertEquals(1, closed)
    }
}
