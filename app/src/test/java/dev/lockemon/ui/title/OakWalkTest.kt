package dev.lockemon.ui.title

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.*
import dev.lockemon.game.LocalPlay
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OakWalkTest {
    @get:Rule val compose = createComposeRule()
    private var options by mutableStateOf(GameOptions())
    private fun start() {
        compose.setContent {
            var entry by remember { mutableStateOf<LocalEntry?>(null) }
            val update: ((GameOptions) -> GameOptions) -> Unit = { options = it(options) }
            CompositionLocalProvider(LocalGameOptions provides options) {
                OakHost({ entry = it }, {}) {
                    if (entry == null) AdventureHome("boy", { entry = it }, {}, update)
                    else LocalPlay(update, { entry = null })
                }
            }
        }
        tap("home-trainer")
    }
    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
    private fun marked(tag: String) {
        compose.waitUntil(8000) {
            compose.onAllNodes(hasTestTag(tag) and SemanticsMatcher("Objetivo de Oak") {
                it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.StateDescription) { "" }
                    .startsWith("Señalado por Oak")
            })
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    @Test fun walkUsesTheRealAdventureAndSettingsWithoutChangingPreferences() {
        start()
        tap("oak-replay")
        tap("oak-live")
        marked("home-new")
        tap("home-new")
        for (stop in OakStop.entries.drop(1)) {
            marked(stop.target)
            compose.onNodeWithTag("oak-walk-next").performClick()
        }
        compose.onNodeWithTag("oak-question-ROM").assertExists()
        assertEquals(GameOptions(), options)
    }

    @Test fun guidanceFollowsMusicPrerequisites() {
        options = GameOptions(sound = false, menuMusic = false)
        start()
        tap("oak-talk")
        tap("oak-question-SONG")
        marked("audio-sound")
        tap("audio-sound")
        marked("audio-music")
        tap("audio-music")
        marked("audio-track-AUTO")
        compose.onNodeWithTag("oak-walk-exit").performClick()
        compose.onNodeWithTag("audio-track-AUTO").assertIsFocused()
    }

    @Test fun independentSoundControlsSurviveMasterMute() {
        start()
        tap("home-audio")
        tap("audio-track-ARENA")
        tap("audio-game")
        tap("audio-NAV")
        tap("audio-GUIDE")
        tap("audio-sound")
        compose.onNodeWithTag("audio-NAV").assertIsNotEnabled()
        tap("audio-sound")
        assertEquals(MusicChoice.ARENA, options.musicChoice)
        assertEquals(false, options.gameSound)
        assertEquals(setOf(EffectGroup.NAV, EffectGroup.GUIDE), options.mutedEffects)
        assertEquals(true, options.menuEffects)
    }

    @Test fun questionsOpenTheRealControlAndLeaveItUsable() {
        start()
        tap("oak-talk")
        tap("oak-question-SEED")
        marked("menu-preset")
        compose.onNodeWithTag("oak-walk-next").performClick()
        tap("oak-question-LEFT")
        marked("comfort-left")
        compose.onNodeWithTag("oak-walk-exit").performClick()
        tap("comfort-left")
        assertEquals(true, options.leftHanded)
    }
}
