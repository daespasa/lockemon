package dev.lockemon.ui.title

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.gba.EmeraldFont
import dev.lockemon.ui.gba.gbaKeys
import dev.lockemon.ui.motion.rememberReducedMotion
import dev.lockemon.ui.theme.PokemonSprite
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Cielo verde esmeralda, de arriba abajo; cada banda es un color plano. Lo bastante oscuro para el texto claro. */
private val Sky = listOf(
    0xFF0C3B3A, 0xFF104641, 0xFF145249, 0xFF195E51, 0xFF1F6A59,
    0xFF267662, 0xFF2E826A, 0xFF378E73, 0xFF419A7C, 0xFF4CA686,
).map(::Color)
private val Silhouette = Color(0xFF07211F)
private val TextLight = Color(0xFFF8F8F0)
private val TextShade = Color(0xFF0C3B3A)

private class Cloud(val rows: List<String>, val x: Float, val y: Float)

private val Puff = listOf(".....####.......", "...########.###.", ".##############.", "################")
private val Wisp = listOf("...####.....", ".#########..", "############")

/** Capa de nubes: tamaño de su píxel en píxeles GBA, vueltas por ciclo y color. Las de delante van más rápido. */
private class CloudLayer(val scale: Int, val laps: Int, val color: Color, val clouds: List<Cloud>)

private val CloudLayers = listOf(
    CloudLayer(2, 1, Color.White.copy(alpha = 0.16f), listOf(
        Cloud(Wisp, .05f, .1f), Cloud(Puff, .6f, .17f), Cloud(Wisp, .32f, .42f), Cloud(Puff, .82f, .55f), Cloud(Wisp, .12f, .66f),
    )),
    // Las nubes cercanas pasan por debajo de Rayquaza y nunca por la fila de «PULSA START».
    CloudLayer(3, 2, Color(0xFFD4F0DE), listOf(Cloud(Puff, .1f, .62f), Cloud(Wisp, .66f, .69f))),
)

/** Un ciclo completo de nubes; al reiniciarse cada nube vuelve exactamente a su sitio. */
private const val CloudCycleMs = 120_000

/**
 * Tras la pantalla de título. Espera a saber si hay sesión: sin ella abre [welcome] y con ella [rooms].
 * `exit` de [welcome] vuelve a la pantalla de título. Al volver a crear la pantalla (girar el móvil)
 * no se repite el título: mientras se lee la sesión solo se ve el color de fondo.
 */
@Composable
fun TitleGate(
    signedIn: Boolean?, welcome: @Composable (exit: () -> Unit) -> Unit,
    startImmediately: Boolean = false, onLocal: (() -> Unit)? = null, rooms: @Composable () -> Unit,
) {
    var started by rememberSaveable { mutableStateOf(startImmediately) }
    LaunchedEffect(startImmediately) { if (startImmediately) started = true }
    when {
        !started -> TitleScreen(onLocal) { started = true }
        signedIn == null -> Box(Modifier.fillMaxSize().background(TextShade).testTag("restoring"))
        signedIn -> rooms()
        else -> welcome { started = false }
    }
}

/** Pantalla de título de estilo GBA. Tocar en cualquier sitio, START o A llaman a [onStart]. */
@Composable
fun TitleScreen(onLocal: (() -> Unit)? = null, onStart: () -> Unit) {
    val reduced = rememberReducedMotion()
    val density = LocalDensity.current
    val unit = with(density) { 3.dp.roundToPx() }.coerceAtLeast(1)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    ImmersiveWhileShown()
    val loop = rememberInfiniteTransition("title")
    val drift = if (reduced) null else loop.animateFloat(0f, 1f, infiniteRepeatable(tween(CloudCycleMs, easing = LinearEasing)), "clouds")
    val blink = if (reduced) null else loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing)), "blink")
    val drop = remember { Animatable(if (reduced) 0f else 1f) }
    LaunchedEffect(Unit) { drop.animateTo(0f, tween(700, easing = FastOutSlowInEasing)) }

    BoxWithConstraints(
        Modifier.fillMaxSize().testTag("title")
            .clickable(interactionSource = null, indication = null, onClickLabel = "Empezar", role = Role.Button, onClick = onStart)
            .focusRequester(focus).focusable()
            .gbaKeys(onA = onStart)
            .onKeyEvent { e ->
                (e.type == KeyEventType.KeyDown && e.key == Key.ButtonStart && e.nativeKeyEvent.repeatCount == 0)
                    .also { if (it) onStart() }
            }
            .drawBehind { drawSky(unit); drawClouds(unit, drift?.value ?: 0f) },
    ) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        // Cada píxel del logo y del sprite ocupa un número entero de píxeles de pantalla.
        val logoPx = minOf(w * 9 / 10 / LogoPixelsWide, h / 5 / LogoPixelsHigh).coerceAtLeast(1)
        // Rayquaza un escalón entero por debajo del máximo: el logo y «PULSA START» se leen antes.
        val spriteScale = ((minOf(w * 0.8f, h * 0.42f) / 64).toInt() - 1).coerceAtLeast(1)
        val spriteDp = with(density) { ceil((64 * spriteScale).toDp().value).toInt() }
        // «PULSA START» (11 letras de unos 8 píxeles) cabe siempre en el 85 % del ancho.
        val fontPx = (unit * 4 / 3 * density.fontScale).roundToInt().coerceIn(1, maxOf(1, w * 85 / 100 / 88))
        val smallPx = (unit / 3 * density.fontScale).roundToInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.6f))
            Box(contentAlignment = Alignment.TopCenter) {
                Box(Modifier.padding(top = with(density) { (LogoPixelsHigh * logoPx * 2 / 3).toDp() })) {
                    PokemonSprite(384, sizeDp = spriteDp, silhouette = Silhouette)
                }
                Image(
                    rememberVectorPainter(LockemonLogo), "Lockemon",
                    Modifier.size(with(density) { (LogoPixelsWide * logoPx).toDp() }, with(density) { (LogoPixelsHigh * logoPx).toDp() })
                        .graphicsLayer {
                            val steps = (drop.value * h / 2 / logoPx).roundToInt()
                            translationY = -(steps * logoPx).toFloat()
                        },
                )
            }
            Spacer(Modifier.weight(0.5f))
            Text(
                "PULSA START", style = pixelText(fontPx, density),
                modifier = Modifier.graphicsLayer { alpha = if ((blink?.value ?: 0f) < 0.5f) 1f else 0f },
            )
            if (onLocal != null) Box(Modifier.heightIn(min = 44.dp)
                .clickable(role = Role.Button, onClick = onLocal).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center) {
                Text("JUEGO LOCAL", style = pixelText(smallPx.coerceAtLeast(1), density))
            }
            Spacer(Modifier.weight(0.4f))
        }
        // Franja oscura inferior, como las de los títulos de la GBA. Se mide con su texto, así que
        // ocupa lo que necesite con cualquier escala de fuente sin tapar «PULSA START».
        Box(Modifier.fillMaxWidth().background(TextShade).navigationBarsPadding()
            .padding(vertical = with(density) { (unit * 2).toDp() }), contentAlignment = Alignment.Center) {
            Text(
                buildAnnotatedString {
                    appendInlineContent("copyright", "©")
                    append(" fans de Lockemon · sin ánimo de lucro")
                },
                style = pixelText(smallPx, density).copy(shadow = null),
                inlineContent = mapOf("copyright" to InlineTextContent(
                    Placeholder(0.5.em, 0.5.em, PlaceholderVerticalAlign.TextCenter)) { CopyrightSign() }),
                textAlign = TextAlign.Center,
            )
        }
        }
    }
}

/** Pantalla completa como en la consola: oculta las barras del sistema mientras se ve (título y bienvenida). */
@Composable
internal fun ImmersiveWhileShown() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .firstNotNullOfOrNull { it as? Activity }?.window ?: return@DisposableEffect onDispose {}
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { bars.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

/** La fuente de Esmeralda no tiene «©»: se dibuja en pixel art con la misma rejilla (8 píxeles de ancho). */
private val Copyright = listOf(".#####.", "#.....#", "#.###.#", "#.#...#", "#.###.#", "#.....#", ".#####.")

@Composable
private fun CopyrightSign() = Canvas(Modifier.fillMaxSize()) {
    val cell = (size.width / 8).toInt().coerceAtLeast(1).toFloat()
    Copyright.forEachIndexed { y, row ->
        row.forEachIndexed { x, c -> if (c == '#') drawRect(TextLight, Offset(x * cell, y * cell), Size(cell, cell)) }
    }
}

/** Fuente de Esmeralda con cada píxel de la fuente (16 por em) a [px] píxeles de pantalla y sombra de uno. */
private fun pixelText(px: Int, density: Density) = TextStyle(
    fontFamily = EmeraldFont, color = TextLight,
    // toSp deshace la escala de fuente (también la no lineal de Android 14) para obtener px exactos.
    fontSize = with(density) { (16f * px).toSp() },
    lineHeight = with(density) { (24f * px).toSp() },
    shadow = Shadow(TextShade, Offset(px.toFloat(), px.toFloat()), 0f),
)

internal fun DrawScope.drawSky(unit: Int) {
    val band = (size.height / Sky.size / unit).toInt().coerceAtLeast(1) * unit
    Sky.forEachIndexed { i, color ->
        val top = i * band.toFloat()
        val bottom = if (i == Sky.lastIndex) size.height else top + band
        drawRect(color, Offset(0f, top), Size(size.width, bottom - top))
    }
}

/** Nubes de píxeles que avanzan hacia la izquierda; [progress] va de 0 a 1 en un ciclo y vuelve a empezar. */
internal fun DrawScope.drawClouds(unit: Int, progress: Float) {
    CloudLayers.forEach { layer ->
        val cell = unit * layer.scale
        layer.clouds.forEach { cloud ->
            val cloudWidth = cloud.rows[0].length * cell
            val span = size.width + cloudWidth
            val x = ((cloud.x * size.width - progress * layer.laps * span).mod(span) - cloudWidth).roundToInt()
            val y = (cloud.y * size.height / unit).roundToInt() * unit
            cloud.rows.forEachIndexed { row, line ->
                var col = 0
                while (col < line.length) {
                    if (line[col] != '#') { col++; continue }
                    val start = col
                    while (col < line.length && line[col] == '#') col++
                    drawRect(layer.color, Offset((x + start * cell).toFloat(), (y + row * cell).toFloat()),
                        Size(((col - start) * cell).toFloat(), cell.toFloat()))
                }
            }
        }
    }
}
