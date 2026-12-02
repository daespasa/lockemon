package dev.lockemon.ui.gba

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

enum class FrameStyle { CLASSIC, EMERALD, PAPER }

val LocalFrameStyle = compositionLocalOf { FrameStyle.EMERALD }

/** Anillos del marco de fuera adentro, en píxeles GBA; el último color es el relleno. */
internal class Frame(val rings: List<Pair<Color, Int>>, val fill: Color, val cut: Int)

internal fun frameOf(style: FrameStyle) = when (style) {
    FrameStyle.CLASSIC -> Frame(listOf(Color(0xFF181818) to 1, Color(0xFFA0A0A8) to 1), Color.White, 1)
    FrameStyle.EMERALD -> Frame(
        listOf(Color(0xFF484858) to 1, Color(0xFF7890C8) to 2, Color(0xFFD8E0F8) to 1), Color(0xFFFFFFFF), 2)
    FrameStyle.PAPER -> Frame(
        listOf(Color(0xFF6A4A28) to 1, Color(0xFFE8D8A8) to 1, Color(0xFF9A7848) to 1), Color(0xFFF8F0D8), 1)
}

/** Rectángulo con las esquinas recortadas `cut` píxeles, como las ventanas de la GBA. */
private fun DrawScope.notched(color: Color, l: Float, t: Float, r: Float, b: Float, cut: Float) {
    if (r - l <= 2 * cut || b - t <= 2 * cut) return
    drawRect(color, Offset(l + cut, t), Size(r - l - 2 * cut, b - t))
    drawRect(color, Offset(l, t + cut), Size(r - l, b - t - 2 * cut))
}

/** Marco dibujado en píxeles enteros: cada píxel GBA mide 3 dp redondeados a px. */
@Composable
fun GbaWindow(
    frame: FrameStyle = LocalFrameStyle.current,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) = FramedBox(frameOf(frame), modifier, content)

@Composable
internal fun FramedBox(f: Frame, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val unit = with(LocalDensity.current) { 3.dp.roundToPx() }.coerceAtLeast(1)
    val border = f.rings.sumOf { it.second }
    Box(
        modifier.drawBehind {
            var inset = 0
            f.rings.forEach { (c, w) ->
                val cut = if (inset == 0) f.cut else maxOf(f.cut - inset, 1)
                notched(c, inset * unit.toFloat(), inset * unit.toFloat(),
                    size.width - inset * unit, size.height - inset * unit, cut * unit.toFloat())
                inset += w
            }
            val i = inset * unit.toFloat()
            notched(f.fill, i, i, size.width - i, size.height - i, unit.toFloat())
        }.padding(with(LocalDensity.current) { ((border + 3) * unit).toDp() }),
    ) { content() }
}

/** Triángulo de píxeles: ▼ (diálogo) o ▶ (cursor). */
@Composable
internal fun PixelArrow(color: Color, down: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val p = Path().apply {
            if (down) { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height) }
            else { moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height) }
            close()
        }
        drawPath(p, color)
    }
}

/** Cruceta/teclado: arriba, abajo, izquierda, derecha, A (aceptar) y B (borrar/atrás). */
internal fun Modifier.gbaKeys(
    onUp: () -> Unit = {}, onDown: () -> Unit = {}, onLeft: () -> Unit = {}, onRight: () -> Unit = {},
    onA: () -> Unit = {}, onB: () -> Unit = {}, onSelect: (() -> Unit)? = null,
): Modifier = onKeyEvent { e ->
    if (e.type != KeyEventType.KeyDown || e.nativeKeyEvent.repeatCount > 0) return@onKeyEvent false
    when (e.key) {
        Key.DirectionUp -> onUp()
        Key.DirectionDown -> onDown()
        Key.DirectionLeft -> onLeft()
        Key.DirectionRight -> onRight()
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA, Key.Z -> onA()
        Key.Backspace, Key.ButtonB, Key.X, Key.Escape -> onB()
        Key.ButtonSelect -> onSelect?.invoke() ?: return@onKeyEvent false
        else -> return@onKeyEvent false
    }
    true
}
