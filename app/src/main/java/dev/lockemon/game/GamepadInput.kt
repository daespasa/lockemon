package dev.lockemon.game

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.swordfish.libretrodroid.GLRetroView

private val gamepadKeys = setOf(
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START,
)

/**
 * RetroPad key for a physical gamepad key, or null when the event is not the emulator's
 * (system BACK, keyboards, volume). Android A/B and X/Y are swapped relative to RetroPad, for both GBA and NDS.
 */
fun gamepadKey(keyCode: Int, source: Int): Int? {
    // SOURCE_* share the CLASS_BUTTON bit with keyboards, so compare whole masks.
    val fromPad = source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
        source and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD
    if (!fromPad || keyCode !in gamepadKeys) return null
    return when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
        KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
        KeyEvent.KEYCODE_BUTTON_X -> KeyEvent.KEYCODE_BUTTON_Y
        KeyEvent.KEYCODE_BUTTON_Y -> KeyEvent.KEYCODE_BUTTON_X
        else -> keyCode
    }
}

/** The active emulator view; MainActivity routes gamepad events here so B never becomes BACK. */
object GamepadInput {
    @Volatile
    var target: GLRetroView? = null

    /** Abre o cierra el menú de pausa con el botón central (MODE) del mando, también en pausa. */
    @Volatile
    var onMenu: (() -> Unit)? = null

    /** R2 del mando cambia la velocidad de emulación; no llega al núcleo (la GBA no tiene R2). */
    @Volatile
    var onSpeed: (() -> Unit)? = null

    fun onKey(event: KeyEvent): Boolean {
        val speed = onSpeed
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_R2 && speed != null) {
            if (event.action == KeyEvent.ACTION_UP) speed()
            return true
        }
        val menu = onMenu
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE && menu != null) {
            if (event.action == KeyEvent.ACTION_UP) menu()
            return true
        }
        val view = target ?: return false
        val key = gamepadKey(event.keyCode, event.source) ?: return false
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) return true
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) return true
        view.sendKeyEvent(event.action, key)
        return true
    }

    fun onMotion(event: MotionEvent): Boolean {
        val view = target ?: return false
        if (event.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK ||
            event.actionMasked != MotionEvent.ACTION_MOVE
        ) return false
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y))
        view.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y))
        return true
    }
}
