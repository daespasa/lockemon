package dev.lockemon.game

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.swordfish.libretrodroid.GLRetroView
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.data.LocalGameOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class NdsControl(val label: String, val description: String, val key: Int)
internal data class NdsLayout(val screen: Rect, val controls: Map<NdsControl, Rect>)

private val up = NdsControl("↑", "Arriba", KeyEvent.KEYCODE_DPAD_UP)
private val down = NdsControl("↓", "Abajo", KeyEvent.KEYCODE_DPAD_DOWN)
private val left = NdsControl("←", "Izquierda", KeyEvent.KEYCODE_DPAD_LEFT)
private val right = NdsControl("→", "Derecha", KeyEvent.KEYCODE_DPAD_RIGHT)
private val x = NdsControl("X", "Botón X", KeyEvent.KEYCODE_BUTTON_X)
private val y = NdsControl("Y", "Botón Y", KeyEvent.KEYCODE_BUTTON_Y)
private val a = NdsControl("A", "Botón A", KeyEvent.KEYCODE_BUTTON_A)
private val b = NdsControl("B", "Botón B", KeyEvent.KEYCODE_BUTTON_B)
private val l = NdsControl("L", "Gatillo izquierdo", KeyEvent.KEYCODE_BUTTON_L1)
private val r = NdsControl("R", "Gatillo derecho", KeyEvent.KEYCODE_BUTTON_R1)
private val select = NdsControl("SELECT", "Select", KeyEvent.KEYCODE_BUTTON_SELECT)
private val start = NdsControl("START", "Start", KeyEvent.KEYCODE_BUTTON_START)
private val speed = NdsControl("▶▶", "Cambiar velocidad", -1)
private val pause = NdsControl("Ⅱ", "Pausa", -2)

internal fun ndsLayout(width: Float, height: Float, ratio: Float = 2f / 3): NdsLayout {
    val wide = width >= height && width >= 432
    val scale = minOf(1f, width / 272f, height / (if (wide) 176f else 250f))
    if (scale <= 0f) return ndsLayoutAtSize(272f, 250f, false, ratio).scaled(0f)
    val layout = ndsLayoutAtSize(width / scale, height / scale, wide, ratio)
    return if (scale == 1f) layout else layout.scaled(scale)
}

private fun NdsLayout.scaled(scale: Float): NdsLayout {
    fun Rect.scaled() = Rect(left * scale, top * scale, right * scale, bottom * scale)
    return NdsLayout(screen.scaled(), controls.mapValues { (_, rect) -> rect.scaled() })
}

private fun ndsLayoutAtSize(width: Float, height: Float, wide: Boolean, ratio: Float): NdsLayout {
    val target = 44f
    val availableWidth = (width - if (wide) 288 else 16).coerceAtLeast(0f)
    val availableHeight = (height - if (wide) 12 else 190).coerceAtLeast(0f)
    val screenWidth = minOf(availableWidth, availableHeight * ratio)
    val screenHeight = screenWidth / ratio
    val screenLeft = (width - screenWidth) / 2
    val screenTop = if (wide) (height - screenHeight) / 2 else maxOf(0f, (height - screenHeight - 190) / 2)
    val screen = Rect(screenLeft, screenTop, screenLeft + screenWidth, screenTop + screenHeight)
    val keys = buildMap {
        fun place(control: NdsControl, xx: Float, yy: Float, w: Float = target) {
            put(control, Rect(xx, yy, xx + w, yy + target))
        }
        val leftX = 4f
        val rightX = width - 136f
        val top = if (wide) (height - 176) / 2 else screen.bottom + 2
        place(l, leftX, top)
        place(r, width - 48, top)
        place(up, leftX + 44, top)
        place(left, leftX, top + 44)
        place(right, leftX + 88, top + 44)
        place(down, leftX + 44, top + 88)
        place(x, rightX + 44, top)
        place(y, rightX, top + 44)
        place(a, rightX + 88, top + 44)
        place(b, rightX + 44, top + 88)
        if (wide) {
            place(select, leftX, top + 132, 76f)
            place(speed, leftX + 82, top + 132)
            place(start, rightX, top + 132, 76f)
            place(pause, rightX + 82, top + 132)
        } else {
            val center = (width - 264) / 2
            place(select, center, top + 132, 76f)
            place(start, center + 80, top + 132, 76f)
            place(speed, center + 160, top + 132)
            place(pause, center + 208, top + 132)
        }
    }
    return NdsLayout(screen, keys)
}

private val directionalControls = setOf(up, down, left, right)

internal fun ndsKeysAt(layout: NdsLayout, point: Offset): Set<Int> {
    if (layout.screen.contains(point)) return emptySet()
    layout.controls.entries.firstOrNull { (control, rect) ->
        control !in directionalControls && rect.contains(point)
    }?.let { return if (it.key.key >= 0) setOf(it.key.key) else emptySet() }
    val dpad = Rect(layout.controls.getValue(left).left, layout.controls.getValue(up).top,
        layout.controls.getValue(right).right, layout.controls.getValue(down).bottom)
    return if (dpad.contains(point)) dpadDirections(dpad, point) else emptySet()
}

// LibretroDroid 0.13.2 accepts [0,1] and converts to the signed libretro coordinates itself.
internal fun ndsPointer(x: Float, y: Float, width: Float, height: Float, inset: Float = 0f): Offset? =
    if (width > 0 && height > 0 && x in (width * inset)..<(width * (1f - inset)) && y in height / 2..<height) Offset(x / width, y / height) else null

internal fun GLRetroView.installNdsTouch(inset: Float = 0f) {
    var pointer = -1
    setOnTouchListener { view, event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN && pointer == -1)) {
            val index = event.actionIndex
            pointer = if (ndsPointer(event.getX(index), event.getY(index), view.width.toFloat(), view.height.toFloat(), inset) != null)
                event.getPointerId(index) else -1
        }
        val released = event.actionMasked == MotionEvent.ACTION_CANCEL || event.actionMasked == MotionEvent.ACTION_UP ||
            (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.getPointerId(event.actionIndex) == pointer)
        if (released) pointer = -1
        if (event.actionMasked == MotionEvent.ACTION_UP) view.performClick()
        val index = event.findPointerIndex(pointer)
        val p = if (index >= 0) ndsPointer(event.getX(index), event.getY(index), view.width.toFloat(), view.height.toFloat(), inset) else null
        sendMotionEvent(GLRetroView.MOTION_SOURCE_POINTER, p?.x ?: -1f, p?.y ?: -1f)
        true
    }
}

@Composable
internal fun NdsConsoleShell(
    onKey: (Int, Boolean) -> Unit, onMenu: () -> Unit, onSpeed: () -> Unit,
    circlePad: Boolean? = null, screen: @Composable () -> Unit,
) {
    val send by rememberUpdatedState(onKey)
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val options = LocalGameOptions.current
    val vibrate by rememberUpdatedState(options.vibration)
    var pressed by remember { mutableStateOf(emptySet<Int>()) }
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0C3B3A)).safeDrawingPadding()) {
        val layout = ndsLayout(maxWidth.value, maxHeight.value, if (circlePad == null) 2f / 3 else 5f / 6)
        fun Modifier.place(rect: Rect) = offset(rect.left.dp, rect.top.dp).size(rect.width.dp, rect.height.dp)
        Canvas(Modifier.fillMaxSize().pointerInput(layout, density) {
            var held = emptySet<Int>()
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val now = event.changes.filter { it.pressed && !it.isConsumed }.flatMapTo(mutableSetOf()) {
                            ndsKeysAt(layout, it.position / density)
                        }
                        val added = now - held
                        (held - now).forEach { send(it, false) }
                        added.forEach { send(it, true) }
                        if (vibrate && added.isNotEmpty()) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        held = now
                        pressed = now
                        event.changes.forEach {
                            if (ndsKeysAt(layout, it.position / density).isNotEmpty()) it.consume()
                        }
                    }
                }
            } finally {
                held.forEach { send(it, false) }
                pressed = emptySet()
            }
        }) {}
        Box(Modifier.place(layout.screen).background(Color.Black)) { screen() }
        for ((control, rect) in layout.controls) {
            val base = Modifier.place(rect).background(
                if (control.key in pressed) Color(0xFF070D0C) else Color(0xFF1C2A28), RoundedCornerShape(8.dp),
            )
            val mode = if (circlePad == true) "Circle Pad" else "Cruceta"
            val input = when (control) {
                speed -> Modifier.clickable(role = Role.Button, onClickLabel = if (circlePad == null) control.description else "Cambiar tipo de control", onClick = onSpeed)
                pause -> Modifier.clickable(role = Role.Button, onClickLabel = control.description, onClick = onMenu)
                else -> Modifier.semantics {
                    role = Role.Button
                    onClick {
                        scope.launch {
                            send(control.key, true)
                            try {
                                delay(100)
                            } finally {
                                send(control.key, false)
                            }
                        }
                        true
                    }
                }
            }
            Box(base.then(input).semantics {
                contentDescription = if (control == speed && circlePad != null) mode else if (control == speed) "Velocidad ${options.speed}×" else control.description
            }, contentAlignment = Alignment.Center) {
                val label = when {
                    control != speed -> control.label
                    circlePad != null -> if (circlePad) "◎" else "+"
                    options.speed > 1 -> "${options.speed}×"
                    else -> control.label
                }
                Text(label, style = gbaText(), color = Color(0xFFF8F8F0))
            }
        }
    }
}
