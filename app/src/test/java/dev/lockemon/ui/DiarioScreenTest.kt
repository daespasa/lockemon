package dev.lockemon.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.*
import dev.lockemon.gen3.*
import dev.lockemon.ui.diario.DiarioScreen
import dev.lockemon.ui.theme.LockemonTheme
import java.time.Instant
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal object TestGameData : GameData {
    override fun species(internalId: Int) = if (internalId == 1) SpeciesInfo(1, 1, "Bulbasaur", "Bulbasaur", listOf("grass"),
        GrowthRate.MEDIUM_SLOW, emptyList()) else null
    override fun item(gen3Id: Int): ItemInfo? = null
    override fun move(id: Int): MoveInfo? = null
    override fun ability(id: Int): AbilityInfo? = null
    override fun locationName(mapGroup: Int, mapNum: Int) = "Ruta 101"
}

internal fun roomFixture(save: SaveSummary? = null): RoomState {
    val members = listOf("Dani", "Lucía", "Marcos", "Irene").mapIndexed { i, name ->
        MemberView("m$i", name, listOf("#D2503C", "#2F78D0", "#3E8A34", "#8A5A00")[i],
            i == 0, i, if (i == 0) save else null, emptyList())
    }
    val event = EventDto("ev1", "r1", "m1", "badge", buildJsonObject { put("badge", 1) }, Instant.now().toString())
    val joined = EventDto("ev0", "r1", "m0", "joined", buildJsonObject {}, Instant.now().toString())
    return RoomState(RoomDto("r1", "Esmeralda Hardcore"), members, listOf(joined, event))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DiarioScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun showsPinsAndFeed() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        state.members.forEach {
            compose.onNodeWithContentDescription("${it.name}, ${it.badges} medallas").assertExists()
        }
        compose.onNodeWithText("Tú").assertExists()
        val message = "Lucía consiguió la medalla 1."
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("event-ev1")
        compose.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun noSaveShowsNotStarted() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithContentDescription("Dani, 0 medallas").performClick()
        compose.onNodeWithText("Equipo").assertIsDisplayed()
        compose.onNode(hasText("Partida sin empezar") and hasAnyAncestor(hasTestTag("playerSheet"))).assertIsDisplayed()
    }

    @Test
    fun headerAndLocationBarShowStateFromSave() {
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            emptyList(), emptyList(), emptyList(), 0, emptyMap(), 1)
        val state = roomFixture(save)
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithText("Día 1").assertExists()
        compose.onNodeWithText("Estás en Ruta 101").assertExists()
        compose.onNodeWithText("Próximo líder Nv 15").assertExists()
    }

    @Test
    fun locationBarWithoutSaveSaysNotStarted() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithText("Día 1").assertExists()
        compose.onNodeWithText("Partida sin empezar").assertExists()
        compose.onNodeWithText("Próximo líder Nv 15").assertExists()
    }
}
