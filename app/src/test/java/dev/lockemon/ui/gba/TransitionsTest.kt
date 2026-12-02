package dev.lockemon.ui.gba

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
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

    private fun animatorScale(value: Float) = Settings.Global.putFloat(
        ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE, value)

    private fun changePage(scale: Float): Unit {
        animatorScale(scale)
        var page by mutableStateOf("uno")
        compose.mainClock.autoAdvance = false
        compose.setContent { FadeTransition(page) { Text(it) } }
        compose.runOnIdle { page = "dos"; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        compose.mainClock.advanceTimeByFrame()
    }

    @Test
    fun transitionsDisabledWithReducedMotion() {
        animatorScale(0f)
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { BattleSwirl({ done = true }) }
        compose.mainClock.advanceTimeByFrame()
        assertTrue(done)
        compose.onAllNodesWithTag("battleSwirl").assertCountEquals(0)
    }

    @Test
    fun fadeCutsInstantlyWithReducedMotion() {
        changePage(0f)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("dos").assertExists()
        assertTrue(compose.onAllNodesWithText("uno").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun fadeKeepsOldPageForAFrameWithAnimations() {
        changePage(1f)
        compose.onNodeWithText("uno").assertExists()
        compose.mainClock.advanceTimeBy(400)
        assertTrue(compose.onAllNodesWithText("uno").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("dos").assertExists()
    }

    @Test
    fun shrinkToMapFinishesAtOnceWithReducedMotion() {
        animatorScale(0f)
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { rememberShrinkToMap(true) { done = true } }
        compose.mainClock.advanceTimeByFrame()
        assertTrue(done)
    }

    @Test
    fun shrinkToMapTakesItsTimeWithAnimations() {
        animatorScale(1f)
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { rememberShrinkToMap(true) { done = true } }
        compose.mainClock.advanceTimeBy(300)
        assertFalse(done)
        compose.mainClock.advanceTimeBy(900)
        assertTrue(done)
    }

    @Test
    fun swirlRunsAndFinishesWithAnimations() {
        animatorScale(1f)
        var done = false
        compose.mainClock.autoAdvance = false
        compose.setContent { BattleSwirl({ done = true }) }
        compose.mainClock.advanceTimeBy(300)
        compose.onAllNodesWithTag("battleSwirl").assertCountEquals(1)
        assertFalse(done)
        compose.mainClock.advanceTimeBy(400)
        assertTrue(done)
    }
}
