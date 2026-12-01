package dev.lockemon.game

import android.view.InputDevice
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GamepadInputTest {
    private val pad = InputDevice.SOURCE_GAMEPAD

    @Test
    fun gamepadBIsConsumedAndMappedToRetroA() {
        assertEquals(KeyEvent.KEYCODE_BUTTON_A, gamepadKey(KeyEvent.KEYCODE_BUTTON_B, pad))
        assertEquals(KeyEvent.KEYCODE_BUTTON_B, gamepadKey(KeyEvent.KEYCODE_BUTTON_A, pad))
    }

    @Test
    fun dpadAndStartPassThrough() {
        assertEquals(KeyEvent.KEYCODE_DPAD_UP, gamepadKey(KeyEvent.KEYCODE_DPAD_UP, pad or InputDevice.SOURCE_DPAD))
        assertEquals(KeyEvent.KEYCODE_BUTTON_START, gamepadKey(KeyEvent.KEYCODE_BUTTON_START, pad))
    }

    @Test
    fun systemBackAndKeyboardAreNotConsumed() {
        assertNull(gamepadKey(KeyEvent.KEYCODE_BACK, InputDevice.SOURCE_KEYBOARD))
        assertNull(gamepadKey(KeyEvent.KEYCODE_BACK, pad))
        assertNull(gamepadKey(KeyEvent.KEYCODE_BUTTON_B, InputDevice.SOURCE_KEYBOARD))
    }
}
