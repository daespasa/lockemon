package dev.lockemon.ui.gba

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TransitionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun transitionsDisabledWithReducedMotion() {
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var done = false
        var page by mutableStateOf("uno")
        compose.setContent {
            BattleSwirl({ done = true })
            FadeTransition(page) { Text(it) }
        }
        compose.waitForIdle()
        assertTrue(done)
        compose.onAllNodesWithTag("battleSwirl").assertCountEquals(0)
        page = "dos"
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.onNodeWithText("dos").assertExists()
        compose.onAllNodesWithTag("battleSwirl").assertCountEquals(0)
    }

    @Test
    fun swirlRunsAndFinishesWithAnimations() {
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { BattleSwirl({ done = true }) }
        compose.mainClock.advanceTimeBy(300)
        compose.onAllNodesWithTag("battleSwirl").assertCountEquals(1)
        assertTrue(!done)
        compose.mainClock.advanceTimeBy(400)
        assertTrue(done)
    }
}
