package dev.lockemon.ui.ajustes

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.GameOptions
import dev.lockemon.ui.gba.FrameStyle
import dev.lockemon.ui.gba.LocalFrameStyle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OptionsAndCreditsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun frameStyleAppliesImmediately() {
        var options by mutableStateOf(GameOptions())
        var logout = 0
        compose.setContent {
            ProvideGameOptions(options) {
                Text("marco ${LocalFrameStyle.current.name}")
                OptionsScreen(options, { options = it }, "http://x", {}, {}, { logout++ }, {})
            }
        }
        compose.onNodeWithText("marco EMERALD").assertExists()
        compose.onNodeWithText("TIPO 2").assertExists()
        compose.onNodeWithContentDescription("MARCO, TIPO 2").performClick() // un toque avanza al siguiente
        compose.onNodeWithText("marco PAPER").assertExists()
        compose.onNodeWithText("TIPO 3").assertExists()
        assertEquals(FrameStyle.PAPER, options.frame)
        compose.onNodeWithTag("option-sound").performClick()
        assertEquals(false, options.sound)
        // Cerrar sesión pide confirmación.
        compose.onNodeWithTag("option-logout").performClick()
        assertEquals(0, logout)
        compose.onNodeWithTag("choice-0").performClick()
        assertEquals(1, logout)
    }

    @Test
    fun creditsContainLegalNotice() {
        compose.setContent { CreditsScreen {} }
        compose.waitUntil(5_000) { compose.onAllNodesWithText(LEGAL_NOTICE).fetchSemanticsNodes().isNotEmpty() }
        for (source in listOf("PokeAPI", "PokeAPI/sprites", "Showdown", "pret/pokeemerald", "WikiDex", "Pixelarticons",
            "Lexend", "Pixelify Sans", "Emerald Pixel Vector", "mGBA", "LibretroDroid")) {
            compose.onNode(hasText(source, substring = true, ignoreCase = true)).assertExists()
        }
    }
}
