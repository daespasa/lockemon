package dev.lockemon.ui.title

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@OptIn(ExperimentalTestApi::class)
class TitleScreenTest {
    @get:Rule val compose = createComposeRule()
    @Test fun homeReachesOfflinePlayAndTrainerWithoutAnAccount() {
        var entry: LocalEntry? = null
        compose.setContent { AdventureHome("boy", { entry = it }, {}, {}) }
        compose.onNodeWithTag("home-trainer").performScrollTo().performClick()
        compose.onNodeWithTag("home-sound").assertExists()
        compose.onNodeWithTag("home-back").performScrollTo().performClick()
        compose.onNodeWithTag("home-new").performScrollTo().performClick()
        org.junit.Assert.assertEquals(LocalEntry.NEW, entry)
    }

    @Test fun masterMuteKeepsTheTwoMenuChoices() {
        var options by mutableStateOf(dev.lockemon.data.GameOptions())
        compose.setContent {
            CompositionLocalProvider(dev.lockemon.data.LocalGameOptions provides options) {
                AdventureHome("boy", {}, {}, { options = it(options) })
            }
        }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        tap("home-trainer")
        tap("home-music")
        tap("home-sound")
        compose.onNodeWithTag("home-music").assertIsNotEnabled().assertIsOff()
        compose.onNodeWithTag("home-effects").assertIsNotEnabled().assertIsOn()
        tap("home-sound")
        compose.onNodeWithTag("home-music").assertIsEnabled().assertIsOff()
        tap("home-effects").assertIsOff()
    }

    private fun gate(signedIn: Boolean?) = compose.setContent {
        TitleGate(signedIn, welcome = { Text("bienvenida") }, rooms = { Text("mis salas") })
    }

    @Test
    fun startNavigatesToWelcomeWithoutSession() {
        gate(false)
        compose.onNodeWithText("PULSA START").assertExists()
        compose.onNodeWithText("© fans de Lockemon · sin ánimo de lucro").assertExists()
        compose.onNodeWithText("bienvenida").assertDoesNotExist()
        compose.onRoot().performKeyInput { pressKey(Key.ButtonStart) }
        compose.onNodeWithText("bienvenida").assertExists()
        compose.onNodeWithText("PULSA START").assertDoesNotExist()
    }

    @Test
    fun startNavigatesToRoomsWithSession() {
        gate(true)
        compose.onNodeWithTag("title").performClick()
        compose.onNodeWithText("mis salas").assertExists()
        compose.onNodeWithText("bienvenida").assertDoesNotExist()
    }

    @Test
    fun startWaitsForSessionRestoreThenRoutes() {
        var signedIn by mutableStateOf<Boolean?>(null)
        compose.setContent { TitleGate(signedIn, welcome = { Text("bienvenida") }, rooms = { Text("mis salas") }) }
        compose.onRoot().performKeyInput { pressKey(Key.ButtonA) }
        compose.onNodeWithTag("restoring").assertExists()
        compose.onNodeWithText("PULSA START").assertDoesNotExist()
        signedIn = true
        compose.onNodeWithText("mis salas").assertExists()
    }
}
