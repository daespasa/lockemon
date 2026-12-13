package dev.lockemon.game

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.lockemon.data.*

internal val Part.label get() = when (this) {
    Part.SCREEN -> "Pantalla"
    Part.PAD -> "Cruceta"
    Part.SPEED -> "Velocidad"
    Part.PAUSE -> "Pausa"
    else -> name
}

internal val Part.button get() = when (this) {
    Part.A -> KeyEvent.KEYCODE_BUTTON_A
    Part.B -> KeyEvent.KEYCODE_BUTTON_B
    Part.X -> KeyEvent.KEYCODE_BUTTON_X
    Part.Y -> KeyEvent.KEYCODE_BUTTON_Y
    Part.L -> KeyEvent.KEYCODE_BUTTON_L1
    Part.R -> KeyEvent.KEYCODE_BUTTON_R1
    Part.START -> KeyEvent.KEYCODE_BUTTON_START
    Part.SELECT -> KeyEvent.KEYCODE_BUTTON_SELECT
    else -> null
}

internal fun classicParts(ds: Boolean, w: Float, h: Float, density: Float, buttons: ButtonSize, gb: Boolean = false): Map<Part, Rect> {
    if (!ds) {
        val s = shellLayout(w, h, density, buttons)
        val screen = if (gb) {
            val width = minOf(s.screen.width, s.screen.height * 10 / 9)
            val size = Size(width, width * .9f)
            Rect(s.screen.center - Offset(size.width / 2, size.height / 2), size)
        } else s.screen
        return mapOf(Part.SCREEN to screen, Part.PAD to s.dpad, Part.A to s.a, Part.B to s.b,
            Part.L to s.l, Part.R to s.r, Part.START to s.start, Part.SELECT to s.select,
            Part.SPEED to s.speed, Part.PAUSE to s.menu).filterKeys { !gb || it != Part.L && it != Part.R }
    }
    val layout = ndsLayout(w / density, h / density)
    fun Rect.pixels() = Rect(topLeft * density, size * density)
    val pad = layout.controls.filterKeys { it.key in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT }.values
    return buildMap {
        put(Part.SCREEN, layout.screen.pixels())
        put(Part.PAD, Rect(pad.minOf { it.left }, pad.minOf { it.top }, pad.maxOf { it.right }, pad.maxOf { it.bottom }).pixels())
        for ((key, rect) in layout.controls) {
            val part = when (key.key) {
                -1 -> Part.SPEED
                -2 -> Part.PAUSE
                else -> Part.entries.firstOrNull { it.button == key.key } ?: continue
            }
            put(part, rect.pixels())
        }
    }
}

// The first editor saved the center of the whole window when cycling DS modes.
internal fun ConsoleDesign.placement(part: Part, ds: Boolean): Placement {
    val p = get(part)
    return if (ds && part == Part.SCREEN && p == Placement(.5f, .5f)) Placement() else p
}

internal fun ConsoleDesign.arrange(
    base: Map<Part, Rect>, space: Size, density: Float, ds: Boolean,
): Map<Part, Rect> = base.mapValues { (id, rect) ->
    val p = placement(id, ds)
    if (p.scale == 1f && p.x == null && p.y == null && (id != Part.SCREEN || display == Display.STACK) &&
        rect.left >= 0f && rect.top >= 0f && rect.right <= space.width && rect.bottom <= space.height) return@mapValues rect
    val ratio = if (id == Part.SCREEN) {
        if (ds) display.ratio else if (Part.L !in base) 10f / 9 else 1.5f
    } else rect.width / rect.height.coerceAtLeast(1f)
    val maxW = minOf(space.width, space.height * ratio)
    val minW = density * when (id) {
        Part.PAD -> 132f
        Part.SCREEN -> 80f
        else -> 44f * maxOf(1f, ratio)
    }
    val dsScreen = ds && id == Part.SCREEN
    val initial = if (dsScreen) minOf(rect.width, rect.height * ratio) else rect.width
    if (dsScreen && p == Placement()) {
        val size = Size(initial, initial / ratio)
        return@mapValues Rect(rect.center - Offset(size.width / 2, size.height / 2), size)
    }
    val width = (initial * p.scale).coerceIn(minOf(minW, maxW), maxW)
    val size = Size(width, width / ratio.coerceAtLeast(.001f))
    val x = p.x?.times(space.width) ?: rect.center.x
    val y = p.y?.times(space.height) ?: rect.center.y
    Rect(Offset(
        (x - size.width / 2).coerceIn(0f, (space.width - size.width).coerceAtLeast(0f)),
        (y - size.height / 2).coerceIn(0f, (space.height - size.height).coerceAtLeast(0f)),
    ), size)
}

internal fun Map<Part, Rect>.hit(point: Offset, design: ConsoleDesign, hide: Boolean): Part? =
    keys.lastOrNull { it != Part.SCREEN && (!hide || it == Part.PAUSE) &&
        !design[it].hidden && getValue(it).contains(point) }

internal fun Display.stylus(point: Offset, screen: Rect): Offset? {
    if (!screen.contains(point)) return null
    val p = Offset((point.x - screen.left) / screen.width, (point.y - screen.top) / screen.height)
    return p.takeIf {
        when (this) {
            Display.STACK -> p.y >= .5f
            Display.REVERSE -> p.y < .5f
            Display.SIDE -> p.x >= .5f
            Display.SWAP -> p.x < .5f
            Display.TOP -> false
            Display.BOTTOM -> true
        }
    }
}

/** Swap sides without reversing the action diamond or moving the shoulder buttons. */
internal fun Map<Part, Rect>.leftHanded(width: Float): Map<Part, Rect> {
    val actions = setOf(Part.A, Part.B, Part.X, Part.Y)
    val buttons = filterKeys { it in actions }.values
    val shift = width - buttons.minOf { it.left } - buttons.maxOf { it.right }
    return mapValues { (id, rect) ->
        when (id) {
            Part.PAD -> rect.translate(Offset(width - rect.right - rect.left, 0f))
            in actions -> rect.translate(Offset(shift, 0f))
            else -> rect
        }
    }
}
