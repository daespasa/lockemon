package dev.lockemon.ui.sala

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.WorldPage
import dev.lockemon.data.WorldRoom
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WorldScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aPublicRoomCanBeSelectedOnTheMapAndJoined() {
        val room = WorldRoom("forest", "Ruta Luna", "leaf")
        var opened: WorldRoom? = null
        compose.setContent {
            WorldScreen(WorldPage(listOf(room)), false, false, emptySet(), {}, {}, {}, { opened = it }, {})
        }
        compose.onNodeWithTag("world-room-forest").performClick()
        assertNull(opened)
        compose.onNodeWithTag("world-join").performClick()
        assertEquals(room, opened)
    }
}
