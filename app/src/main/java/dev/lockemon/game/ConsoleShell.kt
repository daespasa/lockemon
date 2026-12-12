package dev.lockemon.game

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.data.ButtonSize
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.ui.gba.ChoiceMenu
import dev.lockemon.ui.gba.EmeraldFont
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.title.LogoYellow
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

// Carcasa con el cielo verde del título; los botones, en gris carbón como los de la GBA.
/** Carcasa de la consola; también pinta la franja de las barras del sistema en partida. */
internal val ConsoleBody = Color(0xFF195E51)
private val BodyEdge = Color(0xFF0C3B3A)
private val Bezel = Color(0xFF07211F)
private val KeyColor = Color(0xFF1C2A28)
private val KeyPressed = Color(0xFF070D0C)
private val KeyMark = Color(0xFF52625F)
private val Label = Color(0xFFF8F8F0)
private val Scrim = Color(0xCC07211F)

private const val MARGIN = 6f
private const val BEZEL = 10f
private const val GAP = 8f
private const val SHOULDER_W = 96f
private const val TOUCH = 44f
private const val SMALL_W = 64f
private const val AB_GAP = 12f

/** Rectángulos del marco en px: pantalla GBA, controles (zonas táctiles) y botón de menú. */
internal data class ShellLayout(
    val screen: Rect, val dpad: Rect, val a: Rect, val b: Rect,
    val l: Rect, val r: Rect, val select: Rect, val start: Rect, val menu: Rect,
    /** Avance rápido (⏩): junto a la pausa en vertical, junto a START en horizontal. */
    val speed: Rect,
    /** Zona táctil de la cruceta: algo mayor que su cuadro, pero sin entrar en el bisel. */
    val dpadReach: Rect,
) {
    val controls get() = listOf(dpad, a, b, l, r, select, start, menu, speed)
}

/** Escala entera de 240×160 si cabe; si no, la mayor con la misma proporción. */
private fun fit(w: Float, h: Float): Size {
    val k = minOf(floor(w / 240f), floor(h / 160f))
    val s = (if (k >= 1f) k else minOf(w / 240f, h / 160f)).coerceAtLeast(0f)
    return Size(240f * s, 160f * s)
}

private fun Rect.centeredAt(c: Offset) = Rect(Offset(c.x - width / 2, c.y - height / 2), size)

/**
 * Coloca la pantalla y los controles en un área de [width]×[height] px. Los controles se reservan
 * primero y la pantalla ocupa el resto, así que nunca se tapan. En horizontal, controles a los lados.
 */
internal fun shellLayout(width: Float, height: Float, density: Float, size: ButtonSize): ShellLayout {
    fun dp(v: Float) = v * density
    val (padDp, abDp) = when (size) { ButtonSize.S -> 120f to 52f; ButtonSize.M -> 138f to 60f; ButtonSize.L -> 156f to 68f }
    val m = dp(MARGIN); val bz = dp(BEZEL); val g = dp(GAP); val t = dp(TOUCH)
    val pad = Rect(0f, 0f, dp(padDp), dp(padDp))
    val ab = dp(abDp)
    val abBlock = Rect(0f, 0f, 2 * ab + dp(AB_GAP), ab * 1.5f)
    fun abAt(block: Rect) = Rect(Offset(block.right - ab, block.top), Size(ab, ab)) to
        Rect(Offset(block.left, block.bottom - ab), Size(ab, ab))
    val l = Rect(m, m, m + dp(SHOULDER_W), m + t)
    val r = Rect(width - m - dp(SHOULDER_W), m, width - m, m + t)
    val smallTop = height - m - t

    if (width < height) {
        val menu = Rect(Offset(width / 2 - g / 2 - t, m), Size(t, t))
        val speed = Rect(Offset(width / 2 + g / 2, m), Size(t, t))
        val select = Rect(width / 2 - g / 2 - dp(SMALL_W), smallTop, width / 2 - g / 2, smallTop + t)
        val start = Rect(width / 2 + g / 2, smallTop, width / 2 + g / 2 + dp(SMALL_W), smallTop + t)
        val padsH = maxOf(pad.height, abBlock.height)
        val area = Rect(m + bz, l.bottom + g + bz, width - m - bz, smallTop - g - padsH - g - bz)
        val s = fit(area.width, area.height)
        val screen = Rect(Offset(area.center.x - s.width / 2, area.top), s)
        // Cruceta y A/B, abajo, al alcance del pulgar y justo encima de START/SELECT.
        val cy = smallTop - 2 * g - padsH / 2
        val dpad = pad.centeredAt(Offset(m + g + pad.width / 2, cy))
        val (a, b) = abAt(abBlock.centeredAt(Offset(width - m - g - abBlock.width / 2, cy)))
        val reach = dpad.inflate(dpad.width / 4)
        return ShellLayout(screen, dpad, a, b, l, r, select, start, menu, speed,
            reach.copy(top = maxOf(reach.top, screen.bottom + bz + g / 2)))
    }
    val col = maxOf(pad.width, abBlock.width, dp(SHOULDER_W)) + 2 * m
    val select = Rect(m, smallTop, m + dp(SMALL_W), smallTop + t)
    val menu = Rect(Offset(select.right + g, smallTop), Size(t, t))
    val start = Rect(width - m - dp(SMALL_W), smallTop, width - m, smallTop + t)
    val speed = Rect(Offset(start.left - g - t, smallTop), Size(t, t))
    val area = Rect(col + bz, m + bz, width - col - bz, height - m - bz)
    val screen = Rect(Offset.Zero, fit(area.width, area.height)).centeredAt(area.center)
    val dpad = pad.centeredAt(Offset(col / 2, height / 2))
    val (a, b) = abAt(abBlock.centeredAt(Offset(width - col / 2, height / 2)))
    val reach = dpad.inflate(dpad.width / 4)
    return ShellLayout(screen, dpad, a, b, l, r, select, start, menu, speed,
        reach.copy(left = maxOf(reach.left, 0f), right = minOf(reach.right, screen.left - bz - g / 2)))
}

/**
 * Teclas bajo un dedo. La cruceta acepta el toque algo fuera de su cuadro y lo reparte en ocho
 * sectores, así que las diagonales pulsan dos direcciones.
 */
internal fun keysAt(s: ShellLayout, p: Offset): Set<Int> {
    val slack = s.a.width * 0.12f
    listOf(
        s.l to KeyEvent.KEYCODE_BUTTON_L1, s.r to KeyEvent.KEYCODE_BUTTON_R1,
        s.select to KeyEvent.KEYCODE_BUTTON_SELECT, s.start to KeyEvent.KEYCODE_BUTTON_START,
        s.a.inflate(slack) to KeyEvent.KEYCODE_BUTTON_A, s.b.inflate(slack) to KeyEvent.KEYCODE_BUTTON_B,
    ).firstOrNull { it.first.contains(p) }?.let { return setOf(it.second) }
    if (!s.dpadReach.contains(p) || s.menu.contains(p) || s.speed.contains(p)) return emptySet()
    return dpadDirections(s.dpad, p)
}

internal fun dpadDirections(dpad: Rect, p: Offset): Set<Int> {
    val dx = p.x - dpad.center.x
    val dy = p.y - dpad.center.y
    if (hypot(dx, dy) < dpad.width * 0.08f) return emptySet()
    // tan(67,5°): cada eje cubre 135°, así que los sectores de 45° entre ejes pulsan los dos.
    return buildSet {
        if (abs(dy) <= abs(dx) * 2.414f) add(if (dx > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
        if (abs(dx) <= abs(dy) * 2.414f) add(if (dy > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP)
    }
}

/**
 * Marco de GBA alrededor de [screen]. Cada dedo pulsa la tecla que tiene debajo y la suelta al
 * levantarse o al deslizarse a otra ([onKey] recibe la tecla y si baja). Lee tamaño y vibración de OPCIONES.
 */
@Composable
internal fun ConsoleShell(
    onKey: (key: Int, down: Boolean) -> Unit, onMenu: () -> Unit, onSpeed: () -> Unit = {}, screen: @Composable () -> Unit,
) {
    val options = LocalGameOptions.current
    val view = LocalView.current
    val send by rememberUpdatedState(onKey)
    val vibrate by rememberUpdatedState(options.vibration)
    var pressed by remember { mutableStateOf(emptySet<Int>()) }
    Box(Modifier.fillMaxSize().background(ConsoleBody)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val density = LocalDensity.current.density
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val s = remember(w, h, density, options.buttons) { shellLayout(w, h, density, options.buttons) }
            Canvas(Modifier.fillMaxSize().pointerInput(s) {
                var held = emptySet<Int>()
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val now = event.changes.filter { it.pressed }.flatMapTo(mutableSetOf()) { keysAt(s, it.position) }
                            (held - now).forEach { send(it, false) }
                            (now - held).forEach { send(it, true) }
                            if (vibrate && (now - held).isNotEmpty()) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            held = now
                            pressed = now
                            event.changes.forEach { if (keysAt(s, it.position).isNotEmpty()) it.consume() }
                        }
                    }
                } finally {
                    held.forEach { send(it, false) }
                    pressed = emptySet()
                }
            }) { drawShell(s, pressed, density) }
            Box(Modifier.at(s.screen)) { screen() }
            // Rótulo bajo el bisel, como en la consola, si cabe sobre los controles.
            val mark = Rect(s.screen.left, s.screen.bottom + (BEZEL + GAP) * density, s.screen.right,
                s.screen.bottom + (BEZEL + GAP + 24) * density)
            if (w < h && mark.bottom < minOf(s.dpad.top, s.a.top)) {
                Box(Modifier.at(mark), contentAlignment = Alignment.Center) {
                    Text("LOCKEMON", style = SmallLabel.copy(color = LogoYellow))
                }
            }

            val lift = 2 * density
            @Composable
            fun Key(rect: Rect, key: Int, description: String, label: String = "", style: TextStyle = KeyLabel,
                    align: Alignment = Alignment.Center, modifier: Modifier = Modifier) {
                Box(modifier.at(rect).graphicsLayer { translationY = if (key in pressed) lift else 0f }.semantics {
                    role = Role.Button
                    contentDescription = description
                    onClick {
                        send(key, true)
                        view.postDelayed({ send(key, false) }, 100)
                        true
                    }
                }, contentAlignment = align) { if (label.isNotEmpty()) Text(label, style = style) }
            }
            Key(s.l, KeyEvent.KEYCODE_BUTTON_L1, "Gatillo izquierdo", "L")
            Key(s.r, KeyEvent.KEYCODE_BUTTON_R1, "Gatillo derecho", "R")
            Key(s.a, KeyEvent.KEYCODE_BUTTON_A, "Botón A", "A", KeyLabel.copy(color = LogoYellow))
            Key(s.b, KeyEvent.KEYCODE_BUTTON_B, "Botón B", "B", KeyLabel.copy(color = LogoYellow))
            Key(s.select, KeyEvent.KEYCODE_BUTTON_SELECT, "Select", "SELECT", SmallLabel, Alignment.BottomCenter)
            Key(s.start, KeyEvent.KEYCODE_BUTTON_START, "Start", "START", SmallLabel, Alignment.BottomCenter)
            Box(Modifier.at(s.dpad).testTag("dpad")) {
                val third = s.dpad.width / 3
                fun arm(col: Int, row: Int) = Rect(Offset(s.dpad.left + col * third, s.dpad.top + row * third), Size(third, third))
                Key(arm(1, 0), KeyEvent.KEYCODE_DPAD_UP, "Arriba", modifier = Modifier.relativeTo(s.dpad))
                Key(arm(0, 1), KeyEvent.KEYCODE_DPAD_LEFT, "Izquierda", modifier = Modifier.relativeTo(s.dpad))
                Key(arm(2, 1), KeyEvent.KEYCODE_DPAD_RIGHT, "Derecha", modifier = Modifier.relativeTo(s.dpad))
                Key(arm(1, 2), KeyEvent.KEYCODE_DPAD_DOWN, "Abajo", modifier = Modifier.relativeTo(s.dpad))
            }
            Box(Modifier.at(s.menu).clickable(role = Role.Button, onClickLabel = "Pausar") { onMenu() }
                .semantics { contentDescription = "Menú de pausa" })
            Box(Modifier.at(s.speed).testTag("key-speed").clickable(role = Role.Button, onClickLabel = "Cambiar velocidad") { onSpeed() }
                .semantics { contentDescription = "Velocidad ${options.speed}×" }, contentAlignment = Alignment.Center) {
                Text(if (options.speed == 1) "▶▶" else "${options.speed}×", style = SmallLabel.copy(color = Label))
            }
        }
    }
}

private val KeyLabel = TextStyle(fontFamily = EmeraldFont, fontSize = 24.sp, color = Label)
private val SmallLabel = TextStyle(fontFamily = EmeraldFont, fontSize = 16.sp, color = Label.copy(alpha = 0.8f))

/** Coloca el elemento en [r] (px del marco). */
@Composable
private fun Modifier.at(r: Rect): Modifier {
    val d = LocalDensity.current
    return offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
        .size(with(d) { r.width.toDp() }, with(d) { r.height.toDp() })
}

/** Dentro de un contenedor colocado en [parent], descuenta su origen. */
private fun Modifier.relativeTo(parent: Rect) =
    offset { IntOffset(-parent.left.roundToInt(), -parent.top.roundToInt()) }

private fun DrawScope.raised(rect: Rect, radius: Float, down: Boolean, d: Float, color: Color = KeyColor) {
    // Sombra dura de 3 dp; al pulsar el botón baja 2 dp y la sombra queda en 1 dp.
    drawRoundRect(BodyEdge, rect.topLeft + Offset(0f, 3 * d), rect.size, CornerRadius(radius))
    drawRoundRect(if (down) KeyPressed else color, rect.topLeft + Offset(0f, if (down) 2 * d else 0f), rect.size, CornerRadius(radius))
}

private fun DrawScope.drawShell(s: ShellLayout, pressed: Set<Int>, d: Float) {
    fun down(k: Int) = k in pressed
    // Gatillos y bisel con el led de encendido.
    raised(s.l, 14 * d, down(KeyEvent.KEYCODE_BUTTON_L1), d, BodyEdge)
    raised(s.r, 14 * d, down(KeyEvent.KEYCODE_BUTTON_R1), d, BodyEdge)
    val bezel = s.screen.inflate(BEZEL * d)
    drawRoundRect(BodyEdge, bezel.topLeft + Offset(0f, 3 * d), bezel.size, CornerRadius(10 * d))
    drawRoundRect(Bezel, bezel.topLeft, bezel.size, CornerRadius(10 * d))
    drawRect(Color.Black, s.screen.topLeft, s.screen.size)
    drawCircle(LogoYellow, 2.5f * d, Offset(bezel.left + BEZEL * d / 2, s.screen.top + s.screen.height * 0.3f))

    // Cruceta en cruz: brazo pulsado más oscuro y flecha en cada brazo.
    val p = s.dpad
    val arm = p.width / 3
    val bars = listOf(Rect(p.left, p.top + arm, p.right, p.bottom - arm), Rect(p.left + arm, p.top, p.right - arm, p.bottom))
    bars.forEach { drawRoundRect(BodyEdge, it.topLeft + Offset(0f, 3 * d), it.size, CornerRadius(6 * d)) }
    bars.forEach { drawRoundRect(KeyColor, it.topLeft, it.size, CornerRadius(6 * d)) }
    val arms = listOf(
        KeyEvent.KEYCODE_DPAD_UP to Offset(1f, 0f), KeyEvent.KEYCODE_DPAD_LEFT to Offset(0f, 1f),
        KeyEvent.KEYCODE_DPAD_RIGHT to Offset(2f, 1f), KeyEvent.KEYCODE_DPAD_DOWN to Offset(1f, 2f),
    )
    arms.forEach { (key, cell) ->
        val tl = Offset(p.left + cell.x * arm, p.top + cell.y * arm)
        if (down(key)) drawRoundRect(KeyPressed, tl, Size(arm, arm), CornerRadius(6 * d))
        val c = tl + Offset(arm / 2, arm / 2)
        val dir = Offset(cell.x - 1, cell.y - 1)
        val tip = c + dir * (arm * 0.22f)
        val side = Offset(-dir.y, dir.x) * (arm * 0.18f)
        val back = c - dir * (arm * 0.08f)
        drawPath(Path().apply { moveTo(tip.x, tip.y); lineTo(back.x + side.x, back.y + side.y); lineTo(back.x - side.x, back.y - side.y); close() }, KeyMark)
    }
    drawCircle(KeyPressed.copy(alpha = 0.5f), arm * 0.28f, p.center)

    // A y B redondos; START y SELECT como cápsulas pequeñas con el nombre debajo.
    for ((rect, key) in listOf(s.a to KeyEvent.KEYCODE_BUTTON_A, s.b to KeyEvent.KEYCODE_BUTTON_B)) {
        raised(rect, rect.width / 2, down(key), d)
    }
    for ((rect, key) in listOf(s.select to KeyEvent.KEYCODE_BUTTON_SELECT, s.start to KeyEvent.KEYCODE_BUTTON_START)) {
        val pill = Rect(Offset(rect.center.x - 20 * d, rect.top + 6 * d), Size(40 * d, 12 * d))
        raised(pill, 6 * d, down(key), d)
    }
    // Menú: tres barras sobre un botón del color del bisel; el de velocidad, igual con su rótulo encima.
    raised(s.speed.deflate(6 * d), 8 * d, false, d, Bezel)
    val m = s.menu.deflate(6 * d)
    raised(m, 8 * d, false, d, Bezel)
    for (i in -1..1) {
        drawRect(Label, Offset(m.center.x - 8 * d, m.center.y + i * 6 * d - d), Size(16 * d, 2 * d))
    }
}

internal val PauseOptions = listOf("CONTINUAR", "OPCIONES", "SALIR DEL JUEGO")

/**
 * Menú de pausa con estilo de juego sobre el emulador detenido. [saving] sustituye el menú mientras
 * se guarda al salir. Con [covered] (OPCIONES encima) no se compone, así al volver pide el foco de nuevo.
 */
@Composable
internal fun PauseMenu(
    saving: Boolean, covered: Boolean, onContinue: () -> Unit, onSettings: () -> Unit, onExit: () -> Unit,
    onAssist: (() -> Unit)? = null, onEdit: (() -> Unit)? = null,
) {
    if (covered) return
    Box(
        Modifier.fillMaxSize().background(Scrim).pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (saving) GbaWindow { Text("Guardando la partida…", style = gbaText()) }
            else {
                val options = PauseOptions.toMutableList().apply {
                    if (onEdit != null) add(2, "PERSONALIZAR")
                    if (onAssist != null) add(2, "ASISTENTE")
                }
                ChoiceMenu(options, { when (options[it]) {
                    "CONTINUAR" -> onContinue()
                    "OPCIONES" -> onSettings()
                    "PERSONALIZAR" -> onEdit?.invoke()
                    "ASISTENTE" -> onAssist?.invoke()
                    else -> onExit()
                } }, onB = onContinue)
            }
        }
    }
}
