package dev.lockemon.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.lockemon.data.*
import dev.lockemon.gen3.*
import dev.lockemon.ui.diario.DiarioScreen
import dev.lockemon.ui.theme.LockemonTheme
import java.time.Instant
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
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

    private fun openTrainers() {
        compose.onNodeWithTag("diario-content").performScrollToKey("trainers")
        compose.onNodeWithTag("fold-trainers").performClick()
        compose.onNodeWithTag("diario-content").performScrollToKey("trainers")
    }

    @Test
    fun showsTrainersAndFeed() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        openTrainers()
        state.members.forEach { compose.onNodeWithTag("trainer-${it.memberId}").assertExists() }
        val message = "Lucía consiguió la medalla 1."
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("today")
        compose.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun mapStartsOpenAndCanBeCollapsed() {
        compose.setContent { LockemonTheme { DiarioScreen(roomFixture(), TestGameData) {} } }
        compose.onNodeWithTag("diario-content").performScrollToKey("map")
        compose.onNodeWithTag("hoenn-map").assertExists()

        val toggle = compose.onNodeWithTag("toggle-map")
        toggle.performClick()
        compose.onNodeWithTag("hoenn-map").assertDoesNotExist()
        toggle.performClick()
        compose.onNodeWithTag("hoenn-map").assertExists()
    }

    @Test
    fun routeRegisterShowsAndFiltersTheSelectedTrainersCaptures() {
        val data = object : GameData by TestGameData {
            override fun routes() = (101..103).map { HoennRoute(it, it - 85, "Ruta $it") }
        }
        val stats = Stats(0, 0, 0, 0, 0, 0)
        val captured = Pokemon(1, 3, "Poochyena", "Dani", 286, 0, 0, 70,
            List(4) { 0 }, List(4) { 0 }, stats, stats, false, 0, 17, 3, null, null, null, metLevel = 3)
        val hatched = captured.copy(pid = 2, metLocation = 18, metLevel = 0)
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 2, 0, 0,
            emptyList(), listOf(listOf(captured, hatched)), emptyList(), 0, emptyMap())
        val base = roomFixture(save)
        val state = base.copy(members = base.members.map {
            if (it.isMe) it.copy(catchHistory = CatchHistory(3, listOf(16))) else it
        })
        compose.setContent { LockemonTheme { DiarioScreen(state, data) {} } }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("map")
        compose.onNodeWithTag("menu-routes").performClick()
        compose.onNode(hasText("Capturada") and hasAnyAncestor(hasTestTag("route-101"))).assertExists()
        compose.onNode(hasText("Capturada") and hasAnyAncestor(hasTestTag("route-102"))).assertExists()
        compose.onNode(hasText("Sin registro") and hasAnyAncestor(hasTestTag("route-103"))).assertExists()
        compose.onNodeWithTag("route-filter-2").performClick()
        compose.onNodeWithTag("route-101").assertDoesNotExist()
        compose.onNodeWithTag("menu-close-routes").performClick()
        openTrainers()
        compose.onNodeWithTag("trainer-m1").assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("playerSheet").performScrollToKey("routes")
        compose.onNodeWithTag("menu-member-routes").performClick()
        compose.onNodeWithText("RUTAS DE Lucía").assertExists()
        compose.onNode(hasText("Sin registro") and hasAnyAncestor(hasTestTag("route-101"))).assertExists()
    }

    @Test
    fun noSaveShowsNotStarted() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        openTrainers()
        compose.onNodeWithTag("trainer-m0").performClick()
        compose.onNodeWithText("EQUIPO").assertIsDisplayed()
        compose.onNode(hasText("Partida sin empezar") and hasAnyAncestor(hasTestTag("playerSheet"))).assertIsDisplayed()
    }

    @Test
    fun headerAndLocationBarShowStateFromSave() {
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            emptyList(), emptyList(), emptyList(), 0, emptyMap(), 1)
        val state = roomFixture(save)
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithText("Día 1").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithText("Estás en Ruta 101").assertExists()
        compose.onNodeWithText("Próximo líder Nv 15").assertExists()
    }

    @Test
    fun locationBarWithoutSaveSaysNotStarted() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithText("Día 1").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithText("Aún no has guardado.").assertExists()
        compose.onNodeWithText("Próximo líder Nv 15").assertExists()
    }

    private fun event(id: String, member: String, kind: String, payload: kotlinx.serialization.json.JsonObject = buildJsonObject {}) =
        EventDto(id, "r1", member, kind, payload, Instant.now().toString())

    @Test
    fun showsLivesAndEliminated() {
        val base = roomFixture()
        val state = base.copy(members = base.members.mapIndexed { i, m ->
            when (i) { 1 -> m.copy(lives = 2); 2 -> m.copy(lives = 0, eliminated = true); else -> m }
        })
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        openTrainers()
        compose.onNodeWithText("♥♥", substring = true).assertExists()
        compose.onNodeWithText("Eliminado").assertExists()
    }

    @Test
    fun finishedRoomShowsWinnerAndRanking() {
        val base = roomFixture()
        val state = base.copy(room = base.room.copy(status = "finished", result = RoomResult("hall_of_fame", "m1",
            listOf(RankEntry("m1", 1, 8, 2), RankEntry("m0", 2, 5, 4)))))
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithText("Gana Lucía", substring = true).assertExists()
        compose.onNodeWithText("1. Lucía", substring = true).assertExists()
        compose.onNodeWithText("2. Dani", substring = true).assertExists()
    }

    @Test
    fun lockeEventsHaveCopy() {
        val base = roomFixture()
        val events = listOf(
            event("e1", "m2", "life_lost", buildJsonObject { put("lives", 2) }),
            event("e2", "m2", "eliminated"),
            event("e3", "m1", "hall_of_fame"),
            event("e4", "m1", "locke_end", buildJsonObject { put("reason", "hall_of_fame"); put("winner", "m1") }),
            event("e5", "m0", "locke_end", buildJsonObject { put("reason", "admin"); put("winner", "") }),
        )
        val state = base.copy(events = events + base.events)
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        compose.onNodeWithTag("diario-content").performScrollToKey("today")
        compose.onNodeWithTag("full-today").performClick()
        mapOf("e1" to "Marcos pierde una vida. Le quedan 2.", "e2" to "Marcos está fuera del locke.",
            "e3" to "Lucía entra en el Salón de la Fama.", "e4" to "Se acabó el locke. Gana Lucía.",
            "e5" to "Se acabó el locke.").forEach { (id, text) ->
            compose.onNodeWithTag("activity-feed").performScrollToKey(id)
            compose.onNode(hasText(text) and hasAnyAncestor(hasTestTag("activity-feed"))).assertExists()
        }
    }

    @Test
    fun giftButtonOnlyForAdmins() {
        val state = roomFixture()
        var admin by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData, onGift = if (admin) ({ _, _ -> }) else null) {} } }
        openTrainers()
        compose.onNodeWithTag("trainer-m1").assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("menu-gift").assertDoesNotExist()
        admin = true
        compose.onNodeWithTag("playerSheet").performScrollToKey("gift")
        compose.onNodeWithTag("menu-gift").assertExists()
    }

    @Test
    fun menuHasPlayRoomsOptions() {
        var played = 0; var rooms = 0
        compose.setContent { LockemonTheme { DiarioScreen(roomFixture(), TestGameData, onRooms = { rooms++ }) { played++ } } }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithTag("menu-play").performClick()
        compose.onNodeWithTag("menu-rooms").performClick()
        compose.onNodeWithTag("menu-options").assertExists()
        assert(played == 1 && rooms == 1)
    }

    @Test
    fun cardsPresent() {
        compose.setContent { LockemonTheme { DiarioScreen(roomFixture(), TestGameData) {} } }
        openTrainers()
        compose.onNodeWithTag("card-ENTRENADORES").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("today")
        compose.onNodeWithTag("card-HOY EN EL GRUPO").assertExists()
    }

    @Test
    fun longNamesEllipsize() {
        val base = roomFixture()
        val state = base.copy(room = base.room.copy(name = "W".repeat(40), inviteCode = "ZX987Q"))
        compose.setContent { LockemonTheme {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(360.dp)) { DiarioScreen(state, TestGameData) {} }
        } }
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val tag = compose.onNodeWithTag("tag-code").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assert(tag.right <= 360 * compose.density.density + 0.5f && tag.left >= root.left) { "etiqueta fuera: $tag" }
    }

    @Test
    fun narrowLargeFontStacks() {
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit.Density(compose.density.density, 1.3f)) { LockemonTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(360.dp)) { DiarioScreen(roomFixture(), TestGameData) {} }
            } }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        val menu = compose.onNodeWithTag("menu-play").fetchSemanticsNode().boundsInRoot
        val status = compose.onNodeWithTag("status").fetchSemanticsNode().boundsInRoot
        assert(!menu.overlaps(status)) { "menú $menu y estado $status se solapan" }
    }

    @Test
    fun statusRespectsLevelCapRulesAndShowsCombinedPendingRewards() {
        val base = roomFixture()
        var cap by androidx.compose.runtime.mutableStateOf(LevelCapRule("free", 0))
        compose.setContent {
            val state = base.copy(
                room = base.room.copy(rules = Rules(levelCap = cap)),
                members = base.members.map { if (it.isMe) it.copy(pendingEdits = 3) else it },
                roulette = listOf(RouletteSpin("s1", 1, emptyList()), RouletteSpin("s2", 2, emptyList())),
            )
            LockemonTheme { DiarioScreen(state, TestGameData, onRewards = {}) {} }
        }
        compose.onNodeWithText("Sin límite de nivel").assertExists()
        compose.onNodeWithText("TIRADAS (2) Y RECOMPENSAS (3)").assertExists()
        cap = LevelCapRule("fixed", 35)
        compose.onNodeWithText("Nivel máximo Nv 35").assertExists()
        cap = LevelCapRule("leader", 0)
        compose.onNodeWithText("Próximo líder Nv 15").assertExists()
    }

    @Test
    fun trainersShowBadgesAndPlayerSheetShowsEmptyDeaths() {
        val state = roomFixture()
        compose.setContent { LockemonTheme { DiarioScreen(state, TestGameData) {} } }
        openTrainers()
        compose.onNodeWithText("0/8").assertExists()
        compose.onNodeWithText("1/8").assertExists()
        compose.onNodeWithTag("trainer-m0").performClick()
        compose.onNodeWithTag("playerSheet").performScrollToKey("losses")
        compose.onNodeWithText("MUERTOS · 0").assertExists()
        compose.onNodeWithText("Sin muertos registrados.").assertExists()
    }
}
