package dev.lockemon.game

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import kotlin.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ExternalRunTest {
    @get:Rule val compose = createComposeRule()

    @Test fun respectsAreasPartyLimitAndDeaths() {
        var run = ExternalRun(123).record(" Lago ", "")
        assertFailsWith<IllegalArgumentException> { run.record("lago", "Otro") }
        repeat(7) { run = run.record("Ruta $it", "Miembro $it") }
        assertEquals(Position.MISSED, run.encounters.first().place)
        assertEquals(Position.BOX, run.encounters.last().place)
        assertFailsWith<IllegalArgumentException> { run.move(7, Position.TEAM) }
        run = run.move(1, Position.DEAD).move(7, Position.TEAM)
        assertEquals(6, run.encounters.count { it.place == Position.TEAM })
        assertFailsWith<IllegalArgumentException> { run.move(1, Position.BOX) }
    }

    @Test fun legacyDiariesAllowRepeatsAndOptionalClauseIncludesPastDeaths() {
        val old = kotlinx.serialization.json.Json.decodeFromString<ExternalRun>("""{"seed":45}""")
        val run = old.record("Costa", "Uno").move(0, Position.DEAD)
        assertEquals(2, run.record("Monte", "uno").captures)
        val strict = run.copy(uniqueNames = true)
        assertEquals("Dos", strict.draw("Monte", "UNO, Dos"))
        assertFailsWith<IllegalArgumentException> { strict.record("Monte", " uno ") }
        assertEquals(listOf("Primera captura"), strict.achievements)
        assertEquals(0, strict.survivors)
        assertEquals(Position.MISSED, strict.record("Monte", "").encounters.last().place)
    }

    @Test fun fullTeamRequiresSixActiveMembersAndPersistsAfterALoss() {
        var run = ExternalRun(123)
        repeat(5) { run = run.record("A$it", "N$it").move(it, Position.BOX) }
        run = run.record("B", "Otro")
        assertFalse("Equipo completo" in run.achievements)
        repeat(5) { run = run.move(it, Position.TEAM) }
        assertTrue("Equipo completo" in run.move(0, Position.DEAD).achievements)
    }

    @Test fun drawDoesNotConsumeAnEncounter() {
        val run = ExternalRun(12)
        val choice = run.draw("Zona 1", "Uno, Dos, Tres")
        assertTrue(choice in listOf("Uno", "Dos", "Tres"))
        assertEquals(choice, run.draw(" zona 1 ", "Uno,Dos,Tres,uno"))
        assertEquals(choice, run.draw("zona 1", "Tres, Uno, Dos"))
        assertTrue(run.encounters.isEmpty())
        assertFailsWith<IllegalArgumentException> { run.draw("Ruta", "Uno, uno") }
    }

    @Test fun recordsAndReopensAGenerationNineRun() {
        compose.setContent { LocalPlay({}, {}) }
        fun tap(tag: String) {
            if (tag != "diary") compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("menu-$tag"))
            compose.onNodeWithTag("menu-$tag").performScrollTo().performClick()
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("advanced-local").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("advanced-local").performScrollTo().performClick()
        tap("diary")
        compose.onNodeWithContentDescription("Nombre de partida").performTextInput("Paldea")
        tap("create-run")
        compose.onNodeWithContentDescription("Zona").performTextInput("Costa")
        compose.onNodeWithContentDescription("Captura o candidatos").performTextInput("Uno,Dos")
        tap("draw")
        tap("capture")
        tap("dead-0")
        compose.onNodeWithText("Costa · Cementerio").assertExists()
        tap("close-run")
        tap("open-0")
        tap("undo")
        tap("close-run")
        tap("open-0")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Costa · Equipo"))
        compose.onNodeWithText("Costa · Equipo").performScrollTo().assertIsDisplayed()
    }
}
