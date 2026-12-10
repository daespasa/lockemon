package dev.lockemon.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.gen3.*
import dev.lockemon.ui.partida.PartidaScreen
import dev.lockemon.ui.theme.LockemonTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PartidaScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun exportShowsShowdownTextAndCopies() {
        val zero = Stats(0, 0, 0, 0, 0, 0)
        val mon = Pokemon(1, 3, "Hoja", "Dani", 1, 0, 100, 70, List(4) { 0 }, List(4) { 0 },
            zero, Stats(31, 31, 31, 31, 31, 31), false, 0, 0, 5, 18, 19, null)
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            listOf(mon), emptyList(), emptyList(), 0, emptyMap(), 1)
        val state = roomFixture(save)
        compose.setContent { LockemonTheme { PartidaScreen(state, TestGameData) } }
        compose.onNodeWithTag("menu-export").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        val expected = "Hoja (Bulbasaur)\nLevel: 5\nLonely Nature"
        compose.onNodeWithText(expected).assertExists()
        compose.onNodeWithTag("menu-copy").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithText("EQUIPO COPIADO").assertExists()
        val clipboard = RuntimeEnvironment.getApplication().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(expected, clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    @Test
    fun duplicatePidsRenderWithoutCrashing() {
        val zero = Stats(0, 0, 0, 0, 0, 0)
        val mon = Pokemon(1, 3, "Hoja", "Dani", 1, 0, 100, 70, List(4) { 0 }, List(4) { 0 },
            zero, zero, false, 0, 0, 5, 18, 19, null)
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            listOf(mon, mon.copy(nickname = "Copia")), emptyList(), emptyList(), 0, emptyMap(), 1)
        val state = roomFixture(save).let { s -> s.copy(members = s.members.map { if (it.isMe) it.copy(deadPids = listOf(7, 7)) else it }) }
        compose.setContent { LockemonTheme { PartidaScreen(state, TestGameData) } }
        compose.onNodeWithText("Hoja", substring = true).assertExists()
        compose.onNodeWithText("Copia", substring = true).assertExists()
        compose.onNodeWithTag("page-MUERTOS").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("card-MUERTOS").assertExists()
    }

    @Test
    fun emptyBoxesShowsTextBoxAndMuertosTabWorks() {
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            emptyList(), List(14) { List(30) { null } }, emptyList(), 0, emptyMap(), 1)
        compose.setContent { LockemonTheme { PartidaScreen(roomFixture(save), TestGameData) } }
        compose.onNodeWithTag("page-CAJAS").performClick()
        compose.onNodeWithText("Aún no tienes Pokémon en las cajas.").assertExists()
        compose.onNodeWithTag("page-MUERTOS").performClick()
        compose.onNodeWithText("Sin muertos registrados").assertExists()
    }

    @Test
    fun emptyStateIsTextBox() {
        compose.setContent { LockemonTheme { PartidaScreen(roomFixture(), TestGameData) } }
        compose.onNodeWithText("Aún no has guardado.").assertExists()
        compose.onNodeWithTag("page-EQUIPO").assertIsSelected()
    }

    @Test
    fun tappingPartyMonOpensSummary() {
        val zero = Stats(0, 0, 0, 0, 0, 0)
        val mon = Pokemon(1, 3, "Hoja", "Dani", 1, 0, 100, 70, List(4) { 0 }, List(4) { 0 },
            zero, Stats(31, 31, 31, 31, 31, 31), false, 0, 0, 5, 18, 19, null)
        val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 0,
            listOf(mon), emptyList(), emptyList(), 0, emptyMap(), 1)
        compose.setContent { LockemonTheme { PartidaScreen(roomFixture(save), TestGameData) } }
        compose.onNodeWithTag("mon-1").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("summary-INFO").assertExists()
        compose.onNodeWithTag("menu-close-summary").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("summary-INFO").assertDoesNotExist()
    }
}
