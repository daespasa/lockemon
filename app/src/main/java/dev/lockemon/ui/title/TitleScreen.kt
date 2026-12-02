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
import dev.lockemon.ui.gba.rememberReducedMotion
import dev.lockemon.ui.theme.PokemonSprite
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
 * La Task 4 cambia `welcome` por la bienvenida del profesor en AppNav.
 */
@Composable
fun TitleGate(signedIn: Boolean?, welcome: @Composable () -> Unit, rooms: @Composable () -> Unit) {
    var started by rememberSaveable { mutableStateOf(false) }
    when {
        !started || signedIn == null -> TitleScreen { started = true }
        signedIn -> rooms()
        else -> welcome()
    }
}

/** Pantalla de título de estilo GBA. Tocar en cualquier sitio, START o A llaman a [onStart]. */
@Composable
fun TitleScreen(onStart: () -> Unit) {
    val reduced = rememberReducedMotion()
    val density = LocalDensity.current
    val unit = with(density) { 3.dp.roundToPx() }.coerceAtLeast(1)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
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
        val spriteDp = with(density) { minOf(w * 0.8f, h * 0.42f).toDp().value.toInt() }
        val fontPx = (unit * 2 / 3 * density.fontScale).roundToInt().coerceAtLeast(1)
        val smallPx = (unit / 3 * density.fontScale).roundToInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(bottom = with(density) { (smallPx * 24 + unit * 4).toDp() }),
            horizontalAlignment = Alignment.CenterHorizontally) {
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
            Spacer(Modifier.weight(0.4f))
        }
        // Franja oscura inferior, como las de los títulos de la GBA, para que el aviso se lea bien.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(TextShade).navigationBarsPadding()
            .padding(vertical = with(density) { (unit * 2).toDp() }), contentAlignment = Alignment.Center) {
            Text(
                buildAnnotatedString {
                    appendInlineContent("copyright", "©")
                    append(" fans de Lockemon · sin ánimo de lucro")
                },
                style = pixelText(smallPx, density).copy(shadow = null),
                inlineContent = mapOf("copyright" to InlineTextContent(
                    Placeholder(0.5.em, 0.5.em, PlaceholderVerticalAlign.TextCenter)) { CopyrightSign() }),
            )
        }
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
    fontSize = (16 * px / (density.density * density.fontScale)).sp,
    lineHeight = (24 * px / (density.density * density.fontScale)).sp,
    shadow = Shadow(TextShade, Offset(px.toFloat(), px.toFloat()), 0f),
)

private fun DrawScope.drawSky(unit: Int) {
    val band = (size.height / Sky.size / unit).toInt().coerceAtLeast(1) * unit
    Sky.forEachIndexed { i, color ->
        val top = i * band.toFloat()
        val bottom = if (i == Sky.lastIndex) size.height else top + band
        drawRect(color, Offset(0f, top), Size(size.width, bottom - top))
    }
}

/** Nubes de píxeles que avanzan hacia la izquierda; [progress] va de 0 a 1 en un ciclo y vuelve a empezar. */
private fun DrawScope.drawClouds(unit: Int, progress: Float) {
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
