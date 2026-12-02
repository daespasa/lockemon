package dev.lockemon.ui.diario

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import dev.lockemon.data.MemberView
import dev.lockemon.gen3.*
import dev.lockemon.ui.TestGameData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class HoennMapTest {
    @get:Rule val compose = createComposeRule()

    private val data = object : GameData by TestGameData {
        override fun regionBox(mapGroup: Int, mapNum: Int) = if (mapGroup == 0) RegionBox(4, 11, 1, 1) else null
        override fun sectionBox(section: String) = RegionBox(10, 5, 1, 1)
    }
    private val save = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, 0, 9,
        emptyList(), emptyList(), emptyList(), 0, emptyMap(), 1)
    private fun member(id: String, summary: SaveSummary?) = MemberView(id, id, "#D2503C", id == "a", 0, summary, emptyList())

    @Test
    fun pinsOnlyForMembersWithSave() {
        var opened: String? = null
        compose.setContent { HoennMap(listOf(member("a", save), member("b", null)), data, { opened = it.memberId }) }
        compose.onNodeWithTag("pin-b").assertDoesNotExist()
        compose.onNodeWithTag("pin-a").performClick()
        assertEquals("a", opened)
    }

    @Test
    fun overlappingPinsSeparate() {
        compose.setContent { HoennMap(listOf(member("a", save), member("b", save)), data, {}) }
        val a = compose.onNodeWithTag("pin-a").fetchSemanticsNode().boundsInRoot.center
        val b = compose.onNodeWithTag("pin-b").fetchSemanticsNode().boundsInRoot.center
        assertTrue((a - b).getDistance() >= 12 * compose.density.density)
    }

    @Test
    fun eightGyms() {
        compose.setContent { HoennMap(emptyList(), data, {}) }
        (0..7).forEach { compose.onNodeWithTag("gym-$it").assertExists() }
    }

    @Test
    fun fitsWidthAtIntegerScale() {
        compose.setContent { Box(Modifier.width(360.dp)) { HoennMap(emptyList(), data, {}) } }
        val w = compose.onNodeWithTag("hoenn-map").fetchSemanticsNode().size.width
        assertTrue(w <= 360 * compose.density.density + 0.5f)
        assertEquals(0, w % 248)
    }

    @Test
    fun pinchAndTabsChangeZoomWithoutExpandingViewport() {
        compose.setContent { Box(Modifier.width(360.dp)) { HoennMap(emptyList(), data, {}) } }
        val map = compose.onNodeWithTag("hoenn-map")
        val size = map.fetchSemanticsNode().size
        map.performTouchInput {
            pinch(
                start0 = center - Offset(14f, 0f), end0 = center - Offset(100f, 0f),
                start1 = center + Offset(14f, 0f), end1 = center + Offset(100f, 0f),
            )
        }
        compose.onNodeWithTag("map-zoom-1").assertIsNotSelected()
        compose.onNodeWithTag("map-zoom-3").performClick().assertIsSelected()
        assertEquals(size, map.fetchSemanticsNode().size)
        compose.onNodeWithTag("map-zoom-1").performClick().assertIsSelected()
    }
}
