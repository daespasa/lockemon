package dev.lockemon.game

import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.hardware.input.InputManager
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.data.*
import dev.lockemon.ui.gba.EmeraldFont
import kotlin.math.roundToInt

internal val bodies = listOf(ConsoleBody, Color(0xFF273663), Color(0xFF6D2841), Color(0xFF433665), Color.Black)
internal val keys = listOf(0xFF1C2A28, 0xFF122044, 0xFF42182A, 0xFF2C1A40, 0xFF202020)

@Composable
internal fun Modifier.positioned(rect: Rect): Modifier = with(LocalDensity.current) {
    offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
        .size(rect.width.toDp(), rect.height.toDp())
}

@Composable
internal fun PlayerConsole(
    ds: Boolean, editing: Boolean, close: () -> Unit, save: ((GameOptions) -> GameOptions) -> Unit,
    onKey: (Int, Boolean) -> Unit, onMenu: () -> Unit, onSpeed: () -> Unit,
    onDisplay: (Display) -> Unit, onPen: (Offset?) -> Unit, gb: Boolean = false, screen: @Composable () -> Unit,
) {
    val options = LocalGameOptions.current
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val space = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        if (space.isEmpty()) return@BoxWithConstraints
        val id = if (gb) (if (space.width >= space.height) "gb-h" else "gb-v") else Consoles.key(ds, space.width >= space.height)
        val profiles = options.consoles.profiles[id] ?: ConsoleProfiles()
        val drafts = remember(editing) { mutableMapOf<String, EditorDraft>() }
        val state = if (editing) drafts.getOrPut(id) { EditorDraft(profiles) } else null
        val design = state?.profiles?.current ?: profiles.current
        val classic = !gb && !options.leftHanded && design == ConsoleDesign()
        val base = remember(ds, gb, space, density, options.buttons, options.leftHanded) {
            val layout = classicParts(ds, space.width, space.height, density, options.buttons, gb)
            if (options.leftHanded) layout.leftHanded(space.width) else layout
        }
        val rects = remember(base, design) { if (classic) base else design.arrange(base, space, density, ds) }
        if (ds && !editing) SideEffect { onDisplay(design.display) }
        if (classic && !editing) {
            if (ds) NdsConsoleShell(onKey, onMenu, onSpeed) {}
            else ConsoleShell(onKey, onMenu, onSpeed) {}
        } else Box(Modifier.fillMaxSize().background(bodies[design.theme]))
        // Keep the native surface at a single composition site through all profile changes.
        Box(Modifier.positioned(rects.getValue(Part.SCREEN))) { screen() }
        if (!classic && !editing) {
            CustomKeys(rects, design, ds, onKey, onMenu, onSpeed, onPen)
        }
        if (state != null) key(id) {
            ConsoleEditor(id, state, base, space, close) {
                val updated = drafts.mapValues { it.value.profiles }
                save { latest ->
                    latest.copy(consoles = Consoles(latest.consoles.profiles + updated))
                }
                close()
            }
        }
    }
}

@Composable
private fun CustomKeys(
    rects: Map<Part, Rect>, design: ConsoleDesign, ds: Boolean, onKey: (Int, Boolean) -> Unit,
    onMenu: () -> Unit, onSpeed: () -> Unit, onPen: (Offset?) -> Unit,
) {
    val view = LocalView.current
    val options = LocalGameOptions.current
    val vibrate by rememberUpdatedState(options.vibration)
    val send by rememberUpdatedState(onKey)
    val pause by rememberUpdatedState(onMenu)
    val speed by rememberUpdatedState(onSpeed)
    val pen by rememberUpdatedState(onPen)
    var hide by remember(design.autoHide) { mutableStateOf(false) }
    if (design.autoHide) DisposableEffect(view) {
        val manager = view.context.getSystemService(InputManager::class.java)
        fun refresh() {
            hide = manager.inputDeviceIds.any { manager.getInputDevice(it)?.supportsSource(InputDevice.SOURCE_GAMEPAD) == true }
        }
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refresh()
            override fun onInputDeviceRemoved(deviceId: Int) = refresh()
            override fun onInputDeviceChanged(deviceId: Int) = refresh()
        }
        manager.registerInputDeviceListener(listener, null)
        refresh()
        onDispose { manager.unregisterInputDeviceListener(listener) }
    }
    var knob by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(emptySet<Int>()) }
    Box(Modifier.fillMaxSize().pointerInput(rects, design, hide) {
        var held = emptySet<Int>()
        var touching = false
        var owner: PointerId? = null
        try {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val now = mutableSetOf<Int>()
                    var point: Offset? = null
                    if (event.changes.none { it.id == owner && it.pressed }) {
                        owner = null
                        knob = Offset.Zero
                    }
                    for (change in event.changes) {
                        if (!change.pressed) continue
                        val part = if (owner == change.id) Part.PAD else rects.hit(change.position, design, hide)
                        when (part) {
                            Part.PAD -> {
                                val pad = rects.getValue(part)
                                if (!design.stick) now += dpadDirections(pad, change.position)
                                else if (owner == change.id || owner == null) {
                                    owner = change.id
                                    val offset = change.position - pad.center
                                    val radius = pad.width / 3
                                    knob = offset * (radius / maxOf(radius, offset.getDistance()))
                                    now += dpadDirections(pad, change.position)
                                }
                            }
                            Part.PAUSE -> if (!change.previousPressed) pause()
                            Part.SPEED -> if (!change.previousPressed) speed()
                            null -> if (ds && point == null) point = design.display.stylus(change.position, rects.getValue(Part.SCREEN))
                            else -> part.button?.let(now::add)
                        }
                        change.consume()
                    }
                    if (point != null || touching) pen(point)
                    touching = point != null
                    (held - now).forEach { send(it, false) }
                    (now - held).forEach { send(it, true) }
                    if (vibrate && !held.containsAll(now)) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    held = now
                    pressed = now
                }
            }
        } finally {
            held.forEach { send(it, false) }
            if (touching) pen(null)
            pressed = emptySet()
            knob = Offset.Zero
        }
    }) {
        fun Modifier.action(title: String, key: Int?): Modifier = semantics {
            role = Role.Button
            contentDescription = title
            onClick {
                if (key != null) {
                    send(key, true)
                    view.postDelayed({ send(key, false) }, 100)
                } else if (title == Part.PAUSE.label) pause() else speed()
                true
            }
        }
        for ((part, rect) in rects) {
            if (part == Part.SCREEN || design[part].hidden || (hide && part != Part.PAUSE)) continue
            val modifier = Modifier.positioned(rect).alpha(design[part].opacity / 100f)
            val color = Color(keys[design.theme])
            if (part == Part.PAD) {
                Box(if (design.stick) modifier.background(color, RoundedCornerShape(50)) else modifier) {
                    for ((key, arrow, x, y, label) in directions) {
                        val unit = rect.width / 3
                        Box(Modifier.positioned(Rect(Offset(x * unit, y * unit), Size(unit, unit)))
                            .background(if (key in pressed) Color.Black else color, RoundedCornerShape(6.dp))
                            .action(label, key),
                            contentAlignment = Alignment.Center) {
                            Text(arrow, color = Color.White)
                        }
                    }
                    Box(Modifier.align(Alignment.Center).offset {
                        IntOffset(knob.x.roundToInt(), knob.y.roundToInt())
                    }.fillMaxSize(.333f).background(
                        if (design.stick) Color.Gray else color, RoundedCornerShape(if (design.stick) 50 else 0)))
                }
            } else {
                val label = when (part) {
                    Part.PAUSE -> "Ⅱ"
                    Part.SPEED -> "${options.speed}×"
                    else -> part.label
                }
                Box(modifier.background(if (part.button in pressed) Color.Black else color,
                    RoundedCornerShape(if (design.rounded) 50 else 18)).action(if (part == Part.SPEED) "Velocidad $label" else part.label, part.button),
                    contentAlignment = Alignment.Center) {
                    Text(label, style = TextStyle(fontFamily = EmeraldFont, fontSize = if (label.length > 2) 16.sp else 24.sp),
                        color = Color.White, maxLines = 1)
                }
            }
        }
    }
}

private data class Direction(val key: Int, val arrow: String, val x: Int, val y: Int, val label: String)
private val directions = listOf(Direction(KeyEvent.KEYCODE_DPAD_UP, "↑", 1, 0, "Arriba"),
    Direction(KeyEvent.KEYCODE_DPAD_LEFT, "←", 0, 1, "Izquierda"), Direction(KeyEvent.KEYCODE_DPAD_RIGHT, "→", 2, 1, "Derecha"),
    Direction(KeyEvent.KEYCODE_DPAD_DOWN, "↓", 1, 2, "Abajo"))
