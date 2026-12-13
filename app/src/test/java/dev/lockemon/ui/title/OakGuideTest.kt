package dev.lockemon.ui.title

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import dev.lockemon.data.GameOptions
import dev.lockemon.ui.ajustes.ProvideGameOptions
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OakGuideTest {
    @get:Rule val compose = createComposeRule()

    @Test fun accessibleTypographyIncludesSecondaryMenuText() {
        compose.setContent {
            ProvideGameOptions(GameOptions(plainText = true, largeText = true)) {
                val detail = MaterialTheme.typography.bodyMedium
                assertEquals(FontFamily.SansSerif, detail.fontFamily)
                assertEquals(20.sp, detail.fontSize)
            }
        }
        compose.waitForIdle()
    }

    @Test fun comfortSettingsCanBeChangedWithoutLogin() {
        var options = dev.lockemon.data.GameOptions()
        compose.setContent { AdventureHome("boy", {}, {}, { options = it(options) }) }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        tap("home-trainer")
        tap("home-comfort")
        compose.onNodeWithTag("comfort-large").assertIsFocused()
        compose.onNodeWithTag("comfort-left").assertIsOff()
        tap("comfort-left")
        tap("comfort-large")
        assertEquals(true, options.leftHanded && options.largeText)
        tap("comfort-back")
        compose.onNodeWithTag("home-comfort").assertIsFocused()
        compose.onNodeWithTag("home-back").assertExists()
    }

    @Test fun helpKeepsItsTopicAndAnnouncesItsState() {
        compose.setContent { OakHelp("test", "¿QUÉ ELIJO?", "Elige tu juego.") }
        val button = compose.onNodeWithTag("help-test")
        button.assert(hasStateDescription("Ayuda cerrada")).performClick()
        button.assert(hasStateDescription("Ayuda abierta")).assertTextContains("¿QUÉ ELIJO?", substring = true)
        button.performClick()
        compose.onNodeWithText("Elige tu juego.").assertDoesNotExist()
    }

    @Test fun tutorialCanGoBackAndResumeAtTheRightDestination() {
        var route: OakPath? = null
        compose.setContent { AdventureHome("boy", {}, {}, {}, { route = it }) }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        tap("home-trainer")
        tap("oak-replay")
        tap("oak-JOIN")
        tap("oak-next")
        tap("oak-prev")
        tap("oak-prev")
        tap("oak-CREATE")
        tap("oak-next")
        tap("oak-next")
        assertEquals(OakPath.CREATE, route)
        tap("home-trainer")
        tap("oak-replay")
        tap("oak-skip")
        tap("home-back")
        compose.onNodeWithTag("home-new").assertExists()
    }
}
