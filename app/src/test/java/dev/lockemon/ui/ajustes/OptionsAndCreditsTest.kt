package dev.lockemon.ui.ajustes

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.GameOptions
import dev.lockemon.ui.gba.FrameStyle
import dev.lockemon.ui.gba.LocalFrameStyle
import dev.lockemon.ui.gba.TextSpeed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalTestApi::class)
class OptionsAndCreditsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun frameStyleAppliesImmediately() {
        var options by mutableStateOf(GameOptions())
        var logout = 0
        compose.setContent {
            ProvideGameOptions(options) {
                Text("marco ${LocalFrameStyle.current.name}")
                OptionsScreen(options, { options = it(options) }, "http://x", {}, {}, { logout++ }, {})
            }
        }
        compose.onNodeWithText("marco EMERALD").assertExists()
        compose.onNodeWithText("TIPO 2").assertExists()
        compose.onNodeWithTag("option-frame").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) // un toque avanza al siguiente
        compose.onNodeWithText("marco PAPER").assertExists()
        compose.onNodeWithText("TIPO 3").assertExists()
        assertEquals(FrameStyle.PAPER, options.frame)
        compose.onNodeWithTag("option-sound").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(false, options.sound)
        // Cerrar sesión pide confirmación.
        compose.onNodeWithTag("option-logout").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        assertEquals(0, logout)
        compose.onNodeWithTag("choice-0").performClick()
        assertEquals(1, logout)
    }

    @Test
    fun creditsContainLegalNotice() {
        compose.setContent { CreditsScreen {} }
        compose.onNodeWithText(LEGAL_NOTICE).assertExists()
        // El aviso es fijo y sale enseguida; los créditos se leen de assets en segundo plano: esperar a ellos.
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("LibretroDroid", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        for (source in listOf("PokeAPI", "PokeAPI/sprites", "Showdown", "pret/pokeemerald", "WikiDex", "Pixelarticons",
            "Emerald Pixel Vector", "mGBA", "LibretroDroid")) {
            compose.onNode(hasText(source, substring = true, ignoreCase = true)).assertExists()
        }
    }

    @Test
    fun soundPanelReturnsToOptionsWithGameAndMenuIndependent() {
        var options by mutableStateOf(GameOptions())
        compose.setContent { OptionsScreen(options, { options = it(options) }, "http://x", {}, {}, {}, {}) }
        for (tag in listOf("option-audio", "audio-game", "audio-track-TRAIL", "audio-done")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
        }
        compose.onNodeWithTag("option-audio").assertExists()
        assertEquals(false, options.gameSound)
        assertEquals(true, options.menuMusic && options.menuEffects)
        assertEquals(dev.lockemon.data.MusicChoice.TRAIL, options.musicChoice)
    }

    @Test
    fun quickChangesComposeInsteadOfOverwriting() {
        val changes = mutableListOf<(GameOptions) -> GameOptions>()
        compose.setContent { OptionsScreen(GameOptions(), { changes += it }, "http://x", {}, {}, {}, {}) }
        compose.onNodeWithTag("option-sound").performClick()
        compose.onNodeWithTag("option-vibration").performClick()
        // Ambas se aplican sobre el último valor, no sobre la instantánea compuesta.
        val result = changes.fold(GameOptions()) { o, f -> f(o) }
        assertEquals(false, result.sound)
        assertEquals(false, result.vibration)
    }

    @Test
    fun holdingRightStepsThroughEveryValue() {
        var options by mutableStateOf(GameOptions())
        compose.setContent { OptionsScreen(options, { options = it(options) }, "http://x", {}, {}, {}, {}) }
        compose.onNodeWithTag("option-speed").assertExists()
        val seen = mutableListOf(options.textSpeed)
        repeat(3) {
            compose.onNodeWithTag("option-speed").performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionRight) }
            seen += options.textSpeed
        }
        assertEquals(listOf(TextSpeed.MID, TextSpeed.FAST, TextSpeed.SLOW, TextSpeed.MID), seen)
    }

    @Test
    fun gameSpeedCycles() {
        var options by mutableStateOf(GameOptions())
        compose.setContent { OptionsScreen(options, { options = it(options) }, "http://x", {}, {}, {}, {}) }
        compose.onNodeWithTag("option-gamespeed").assertTextContains("1×", substring = true).performClick()
        compose.onNodeWithTag("option-gamespeed").assertTextContains("2×", substring = true)
        assertEquals(2, options.speed)
        compose.onNodeWithTag("option-buttons").assertTextContains("MEDIANOS", substring = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("option-buttons").assertTextContains("GRANDES", substring = true)
    }

    @Test
    fun emulatorPickerKeepsTheInternalOptionAvailable() {
        var chosen: String? = "unset"
        compose.setContent {
            OptionsScreen(GameOptions(), {}, "http://x", {}, {}, {}, {},
                emulatorPackage = "external.missing", onEmulatorChange = { packageName, done ->
                    chosen = packageName
                    done()
                })
        }
        compose.onNodeWithTag("option-emulator").performScrollTo().performClick()
        compose.onNodeWithText("EMULADOR").assertExists()
        compose.onNodeWithTag("emulator-internal").performClick()
        assertEquals(null, chosen)
        compose.onNodeWithTag("option-emulator").assertExists()
    }

    @Test
    fun closeOnlyForAdmins() {
        var closed = 0
        var admin by mutableStateOf(false)
        compose.setContent {
            OptionsScreen(GameOptions(), {}, "http://x", {}, {}, {}, {}, onClose = if (admin) ({ closed++ }) else null)
        }
        compose.onNodeWithTag("option-close").assertDoesNotExist()
        admin = true
        compose.onNodeWithTag("option-close").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("¿Cerrar el locke? Se queda la clasificación de ahora.").assertExists()
        compose.onNodeWithTag("choice-0").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun optionsHasLegalRow() {
        var legal = 0
        compose.setContent { OptionsScreen(GameOptions(), {}, "http://x", {}, {}, {}, {}, onLegal = { legal++ }) }
        compose.onNodeWithTag("option-legal").performScrollTo().performClick()
        assertEquals(1, legal)
    }

    private fun enterPassword(text: String) {
        compose.onNodeWithTag("choice-4").performClick() // BORRAR CUENTA
        compose.onNodeWithTag("delete-password").performTextInput(text)
    }

    @Test
    fun deleteAccountAsksPasswordThenConfirm() {
        val sent = mutableListOf<String>()
        compose.setContent { LegalScreen(onDelete = { sent += it }, onDeleted = {}, onBack = {}) }
        enterPassword("a@b #1=ñ")
        // La contraseña no se ve ni la lee TalkBack.
        compose.onAllNodes(hasText("a@b #1=ñ", substring = true)).assertCountEquals(0)
        compose.onAllNodes(hasContentDescription("a@b", substring = true)).assertCountEquals(0)
        assertEquals(emptyList(), sent)
        compose.onNodeWithTag("choice-0").performClick() // CONTINUAR
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Se borrarán tu cuenta", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList(), sent)
        compose.onNodeWithTag("choice-1").performClick() // NO: vuelve al menú sin borrar
        assertEquals(emptyList(), sent)
        compose.onNodeWithTag("choice-4").assertExists()
    }

    @Test
    fun deleteAccountLogsOut() {
        val sent = mutableListOf<String>()
        var deleted = 0
        compose.setContent { LegalScreen(onDelete = { sent += it }, onDeleted = { deleted++ }, onBack = {}) }
        enterPassword("A@b")
        compose.onNodeWithTag("choice-0").performClick() // CONTINUAR
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("choice-1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("choice-0").performClick() // SÍ
        compose.waitUntil(5_000) { deleted == 1 }
        assertEquals(listOf("A@b"), sent)
    }

    @Test
    fun wrongPasswordExplainsAndClearsTheField() {
        compose.setContent {
            LegalScreen(onDelete = { throw dev.lockemon.data.PocketBaseException(400) }, onDeleted = {}, onBack = {})
        }
        enterPassword("mala")
        compose.onNodeWithTag("choice-0").performClick() // CONTINUAR
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("choice-1").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("choice-0").performClick() // SÍ
        compose.waitUntil(5_000) { compose.onAllNodesWithText("contraseña no es correcta", substring = true).fetchSemanticsNodes().isNotEmpty() }
        // Vuelve al campo, vacío.
        compose.onNodeWithTag("delete-password").assertTextEquals("")
    }
}
