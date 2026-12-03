package dev.lockemon.ui.entrenador

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.RouletteResult
import dev.lockemon.data.RouletteSlot
import dev.lockemon.data.RouletteSpin
import dev.lockemon.data.RoomState
import dev.lockemon.data.RoomDto
import dev.lockemon.data.TrainerProfile
import dev.lockemon.ui.TestGameData
import dev.lockemon.ui.sala.RewardsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PilotScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun trainerCanPreviewAndSaveAppearance() {
        var saved: List<String>? = null
        val profile = TrainerProfile("Lucía", "girl", "grass", "", 160, 2, 0, 0, emptyMap(), emptyList(), false)
        compose.setContent {
            TrainerScreen(profile, TestGameData, editable = true, busy = false, failed = false, onRetry = {},
                onSave = { avatar, banner, title, done -> saved = listOf(avatar, banner, title); done() }, onClose = {})
        }
        compose.onNodeWithText("Dominguero · Nv. 3").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-edit-trainer").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("edit")
        compose.onNodeWithTag("option-banner").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-save-trainer").performClick()
        assertEquals(listOf("girl", "beach", "default"), saved)
    }

    @Test
    fun wheelRequestsTheEarnedTurnAndShowsServerPrize() {
        val turn = RouletteSpin("turn1", 1, listOf(RouletteSlot("nothing", 1)))
        var requested = ""
        compose.setContent {
            var result by remember { mutableStateOf<Pair<String, RouletteResult>?>(null) }
            val room = RoomState(RoomDto("r1", "Sala"), emptyList(), emptyList(), listOf(turn))
            RewardsScreen(room, TestGameData, busy = false, lastResult = result,
                onSpin = { id -> requested = id; result = id to RouletteResult("nothing", 0) })
        }
        compose.onNodeWithTag("menu-spin").performClick()
        compose.mainClock.advanceTimeBy(2000)
        compose.onNodeWithText("Nada").assertExists()
        assertEquals("turn1", requested)
        compose.onNodeWithTag("menu-spin").assertDoesNotExist()
    }
}
