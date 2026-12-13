package dev.lockemon.ui.title

import androidx.compose.ui.test.*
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

    @Test fun comfortSettingsCanBeChangedWithoutLogin() {
        var options = dev.lockemon.data.GameOptions()
        compose.setContent { AdventureHome("boy", {}, {}, { options = it(options) }) }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        tap("home-trainer")
        tap("home-comfort")
        compose.onNodeWithTag("comfort-left").assertIsOff()
        tap("comfort-left")
        tap("comfort-large")
        assertEquals(true, options.leftHanded && options.largeText)
        tap("comfort-back")
        compose.onNodeWithTag("home-back").assertExists()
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
