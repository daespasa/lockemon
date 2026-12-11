package dev.lockemon.ui.sala

import androidx.compose.runtime.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.RoomDto
import dev.lockemon.data.RoomEmblem
import dev.lockemon.data.RoomMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SalaPickerScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun joinWithCodeUsesServerAlphabetAndOpensRoomCard() {
        val joined = mutableListOf<String>()
        var opened = ""
        compose.setContent {
            SalaPickerScreen(listOf(RoomCard.of(RoomDto("r1", "Los Cracks"), null)), false, { opened = it }, { joined += it },
                { _, _, _, _ -> }, {})
        }
        compose.onNodeWithText("LOS CRACKS").assertExists()
        compose.onNodeWithTag("room-r1").performClick()
        assertEquals("r1", opened)
        compose.onNodeWithTag("action-0").performClick()
        compose.onNodeWithTag("key-I").assertDoesNotExist() // el servidor no usa I, O, 0 ni 1
        compose.onNodeWithTag("key-O").assertDoesNotExist()
        compose.onNodeWithTag("key-1").assertDoesNotExist()
        // En una pantalla baja el teclado se desplaza.
        for (c in "AB2CDE") compose.onNodeWithTag("key-$c").performScrollTo().performClick()
        compose.onNodeWithTag("cmd-1").performScrollTo().performClick()
        assertEquals(listOf("AB2CDE"), joined)
    }

    @Test
    fun roomNameAllowsSpacesAndDigitsOnTheFirstKeyboardPage() {
        compose.setContent { SalaPickerScreen(emptyList(), false, {}, {}, { _, _, _, _ -> }, {}) }
        compose.onNodeWithTag("action-1").performClick()
        for (tag in listOf("key-L", "key-space", "key-2", "key-0")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
        }
        compose.onNodeWithContentDescription("Nombre de la sala: L 20").assertExists()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun cursorStaysInRangeWhenTheListShrinks() {
        var rooms by mutableStateOf(listOf(RoomCard.of(RoomDto("r1", "Uno"), null), RoomCard.of(RoomDto("r2", "Dos"), null)))
        var retry by mutableStateOf<(() -> Unit)?>({})
        var options = 0
        compose.setContent { SalaPickerScreen(rooms, false, {}, {}, { _, _, _, _ -> }, { options++ }, retry) }
        // Cursor en la última acción (OPCIONES), luego la lista se vacía y desaparece «VOLVER A CARGAR».
        repeat(8) { compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) } }
        rooms = emptyList()
        retry = null
        compose.waitForIdle()
        compose.onNodeWithTag("cursor-action-2", useUnmergedTree = true).assertExists()
        compose.onRoot().performKeyInput { pressKey(Key.ButtonA) }
        compose.runOnIdle { assertEquals(1, options) }
    }

    @Test
    fun creatorCanChooseAnEmblemAndTheIndividualModeBeforeImportingTheRom() {
        var mode by mutableStateOf(RoomMode.PRIVATE)
        var emblem by mutableStateOf(RoomEmblem.LEAF)
        var accepted = ""
        compose.setContent {
            RoomIdentityScreen("NUEVA PARTIDA", "Ruta 01", mode, emblem, { emblem = it }, {},
                { accepted = it }, onMode = { mode = it })
        }
        compose.onNodeWithTag("emblem-star").performScrollTo().performClick()
        compose.onNodeWithTag("room-mode-solo").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("identity-accept").performClick()
        assertEquals(RoomEmblem.STAR, emblem)
        assertEquals(RoomMode.SOLO, mode)
        assertEquals("Ruta 01", accepted)
    }

    @Test
    fun scanOptionWhenAvailable() {
        var scans = 0
        var scanner by androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null)
        compose.setContent { SalaPickerScreen(emptyList(), false, {}, {}, { _, _, _, _ -> }, {}, onScan = scanner) }
        compose.onNodeWithText("ESCANEAR UN QR").assertDoesNotExist()
        scanner = { scans++ }
        compose.onNodeWithText("ESCANEAR UN QR").performClick()
        org.junit.Assert.assertEquals(1, scans)
    }

    @Test
    fun emptyRoomsShowsGuideAndCreationStepsAreShown() {
        compose.setContent { SalaPickerScreen(emptyList(), false, {}, {}, { _, _, _, _ -> }, {}) }
        compose.onNodeWithText("Aún no estás en ninguna sala. Crea una o únete con un código.").assertExists()
        compose.onNodeWithTag("action-1").performClick()
        compose.onNodeWithText("PASO 1/3 · NOMBRE DE LA SALA").assertExists()
    }

    @Test
    fun identityScreenShowsStepAndRomNoteWhenCreating() {
        compose.setContent {
            RoomIdentityScreen("NUEVA PARTIDA", "Ruta 01", RoomMode.PRIVATE, RoomEmblem.LEAF, {}, {}, {}, onMode = {})
        }
        compose.onNodeWithText("PASO 2/3 · SALA Y ROM").assertExists()
        compose.onNodeWithText("Al aceptar se pedirá tu archivo .gba de Pokémon Esmeralda en español.").assertExists()
        compose.onNodeWithText("Locke en solitario").assertExists()
    }
}
