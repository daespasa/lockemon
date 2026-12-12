package dev.lockemon.ui.diario

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.lockemon.data.MemberView
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.SmallTabs
import dev.lockemon.ui.theme.Ink
import dev.lockemon.ui.theme.MedalBadge
import dev.lockemon.ui.theme.PlayerPin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// hoenn.webp: mapa de región del PokéNav, 31×19 teselas de 8 px.
private const val MAP_W = 248
private const val MAP_H = 152

/** Ciudades de gimnasio en el orden de las medallas. */
private val GYMS = listOf("RUSTBORO_CITY", "DEWFORD_TOWN", "MAUVILLE_CITY", "LAVARIDGE_TOWN",
    "PETALBURG_CITY", "FORTREE_CITY", "MOSSDEEP_CITY", "SOOTOPOLIS_CITY").map { "MAPSEC_$it" }

/**
 * Mapa real de Hoenn a escala entera (el mayor múltiplo que cabe en el ancho), con los sellos de los
 * gimnasios (en color los que tienes) y un pin por jugador en la sección donde guardó.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoennMap(members: List<MemberView>, data: GameData, onPlayer: (MemberView) -> Unit, modifier: Modifier = Modifier,
             lastPositions: MutableMap<String, Pair<Float, Float>>? = null) {
    val assets = LocalContext.current.assets
    var image by remember(assets) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(assets) {
        image = withContext(Dispatchers.IO) {
            runCatching { assets.open("gamedata/sprites/hoenn.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    // Última posición conocida de cada jugador, para cuando guarda en un interior sin sección.
    val localPositions = remember { mutableMapOf<String, Pair<Float, Float>>() }
    val last = lastPositions ?: localPositions
    val mine = members.firstOrNull { it.isMe }?.badges ?: 0
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        val baseScale = (constraints.maxWidth / MAP_W).coerceAtLeast(1)
        val width = MAP_W * baseScale
        val height = MAP_H * baseScale
        var zoom by rememberSaveable { mutableFloatStateOf(1f) }
        var pan by remember(baseScale) { mutableStateOf(Offset.Zero) }
        val step = zoom.roundToInt()
        val scale = baseScale * step
        fun changeView(newZoom: Float, drag: Offset = Offset.Zero) {
            val newStep = newZoom.roundToInt()
            val halfX = width * (newStep - 1) / 2f
            val halfY = height * (newStep - 1) / 2f
            val shifted = pan * (newStep.toFloat() / zoom.roundToInt()) + drag
            pan = Offset(shifted.x.coerceIn(-halfX, halfX), shifted.y.coerceIn(-halfY, halfY))
            zoom = newZoom
        }
        val transform = rememberTransformableState { zoomChange, panChange, _ ->
            changeView((zoom * zoomChange).coerceIn(1f, 3f), panChange)
        }
        val left = (pan.x - width * (step - 1) / 2f).roundToInt()
        val top = (pan.y - height * (step - 1) / 2f).roundToInt()
        val tile = with(density) { (8 * scale).toDp() }
        val leftDp = with(density) { left.toDp() }
        val topDp = with(density) { top.toDp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(with(density) { width.toDp() }, with(density) { height.toDp() })
                .clipToBounds().transformable(transform, canPan = { zoom.roundToInt() > 1 }, lockRotationOnZoomPan = true)
                .testTag("hoenn-map").semantics { contentDescription = "Mapa de Hoenn" }) {
                Canvas(Modifier.matchParentSize()) {
                    image?.let {
                        drawImage(it, dstOffset = IntOffset(left, top), dstSize = IntSize(MAP_W * scale, MAP_H * scale),
                            filterQuality = FilterQuality.None)
                    }
                }
                GYMS.forEachIndexed { i, sec ->
                    val (cx, cy) = data.sectionBox(sec)?.center() ?: return@forEachIndexed
                    MedalBadge(i, got = i < mine, Modifier.testTag("gym-$i")
                        .offset(leftDp + tile * cx - 10.dp, topDp + tile * cy - 10.dp).size(20.dp))
                }
                val placed = members.mapNotNull { m ->
                    pinTile(m.summary, data, last[m.memberId])?.also { last[m.memberId] = it }?.let { m to it }
                }
                placed.groupBy({ it.second }, { it.first }).forEach { (pos, group) ->
                    group.forEachIndexed { k, m ->
                        // Varios en la misma sección: en círculo para que no se tapen.
                        val angle = 2 * Math.PI * k / group.size
                        val r = if (group.size > 1) 10.dp else 0.dp
                        val x = leftDp + tile * pos.first + r * cos(angle).toFloat()
                        val y = topDp + tile * pos.second + r * sin(angle).toFloat()
                        val color = runCatching { Color(android.graphics.Color.parseColor(m.color)) }.getOrDefault(Ink.route)
                        Column(Modifier.offset(x - 22.dp, y - 58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (m.isMe) Text("Tú", style = gbaText().copy(color = Color.White, fontSize = gbaText().fontSize * 0.6f,
                                lineHeight = gbaText().lineHeight * 0.6f),
                                modifier = Modifier.background(Ink.ink, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp))
                            else Spacer(Modifier.height(14.dp))
                            PlayerPin(m.name.firstOrNull() ?: '?', color, m.isMe,
                                Modifier.testTag("pin-${m.memberId}")
                                    .clickable(onClickLabel = "Ver partida de ${m.name}", role = Role.Button) { onPlayer(m) }
                                    .clearAndSetSemantics { contentDescription = "${m.name}, ${m.badges} medallas" })
                        }
                    }
                }
            }
            SmallTabs(listOf("1×", "2×", "3×"), step - 1, Section.DIARIO.color,
                { "map-zoom-${it + 1}" }, { changeView((it + 1).toFloat()) })
        }
    }
}
