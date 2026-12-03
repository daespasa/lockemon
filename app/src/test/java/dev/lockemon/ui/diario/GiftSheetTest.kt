package dev.lockemon.ui.diario

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.gen3.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

private object GiftData : GameData {
    private val items = listOf(ItemInfo(13, "Poción", "Potion", "", "items"), ItemInfo(68, "Caramelo raro", "Rare Candy", "", "items"))
    private val species = listOf(
        SpeciesInfo(280, 255, "Torchic", "Torchic", listOf("fire"), GrowthRate.MEDIUM_SLOW, listOf(66)),
        SpeciesInfo(283, 258, "Mudkip", "Mudkip", listOf("water"), GrowthRate.MEDIUM_SLOW, listOf(67)),
    )
    override fun species(internalId: Int) = species.firstOrNull { it.internalId == internalId }
    override fun item(gen3Id: Int) = items.firstOrNull { it.gen3Id == gen3Id }
    override fun move(id: Int): MoveInfo? = null
    override fun ability(id: Int): AbilityInfo? = null
    override fun locationName(mapGroup: Int, mapNum: Int): String? = null
    override fun allSpecies() = species
    override fun allItems() = items
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class GiftSheetTest {
    @get:Rule val compose = createComposeRule()
    private var sent: SaveEdit? = null

    private fun open() = compose.setContent { GiftSheet(GiftData, "Lucía", { sent = it }, {}) }
    private fun tap(tag: String) = compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)

    @Test
    fun searchFiltersItems() {
        open()
        compose.onNodeWithTag("giftSearch").performTextInput("cara")
        compose.onNodeWithText("Caramelo raro").assertExists()
        compose.onNodeWithText("Poción").assertDoesNotExist()
    }

    @Test
    fun sendItemBuildsGiveItem() {
        open()
        tap("gift-68")
        tap("option-qty")
        tap("menu-send")
        assertEquals(SaveEdit.GiveItem(68, 2), sent)
        compose.onNodeWithText("Enviado. Le llegará al reiniciar su juego.").assertExists()
    }

    @Test
    fun sendPokemonBuildsGivePokemon() {
        open()
        tap("tab-pokemon")
        compose.onNodeWithTag("giftSearch").performTextInput("torchic")
        tap("gift-280")
        repeat(7) { tap("option-level") }
        tap("menu-send")
        assertEquals(SaveEdit.GivePokemon(280, 12), sent)
    }

    @Test
    fun sendEggBuildsGiveEgg() {
        open()
        tap("tab-egg")
        tap("gift-283")
        tap("menu-send")
        assertEquals(SaveEdit.GiveEgg(283), sent)
    }

    @Test
    fun searchWithoutAccents() {
        open()
        compose.onNodeWithTag("giftSearch").performTextInput("pocion")
        compose.onNodeWithText("Poción").assertExists()
    }

    @Test
    fun sendIsMenuOption() {
        open()
        compose.onNodeWithTag("menu-send").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("menu-close-gift").assertIsDisplayed()
    }

    @Test
    fun longCatalogScrollsIndependentlyOfActions() {
        val catalog = object : GameData by GiftData {
            override fun allItems() = (10..59).map { ItemInfo(it, "Objeto $it", "", "") }
        }
        compose.setContent { GiftSheet(catalog, "Lucía", { sent = it }, {}) }
        compose.onNodeWithTag("gift-results").performScrollToIndex(49)
        compose.onNodeWithTag("gift-59").assertIsDisplayed().performClick()
        compose.onNodeWithTag("menu-close-gift").assertIsDisplayed()
        compose.onNodeWithTag("menu-send").assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(SaveEdit.GiveItem(59, 1), sent)
    }
}
