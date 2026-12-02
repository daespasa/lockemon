package dev.lockemon.ui.sala

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.RoomDto
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SalaPickerScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun joinWithCodeUsesServerAlphabetAndOpensRoomCard() {
        val joined = mutableListOf<String>()
        var opened = ""
        compose.setContent {
            SalaPickerScreen(listOf(RoomCard.of(RoomDto("r1", "Los Cracks"), null)), false, { opened = it }, { joined += it },
                { _, _ -> }, {})
        }
        compose.onNodeWithText("LOS CRACKS").assertExists()
        compose.onNodeWithTag("room-r1").performClick()
        assertEquals("r1", opened)
        compose.onNodeWithTag("action-0").performClick()
        compose.onNodeWithTag("key-I").assertDoesNotExist() // el servidor no usa I, O, 0 ni 1
        compose.onNodeWithTag("key-O").assertDoesNotExist()
        compose.onNodeWithTag("key-1").assertDoesNotExist()
        for (c in "AB2CDE") compose.onNodeWithTag("key-$c").performClick()
        compose.onNodeWithTag("cmd-1").performClick()
        assertEquals(listOf("AB2CDE"), joined)
    }
}
