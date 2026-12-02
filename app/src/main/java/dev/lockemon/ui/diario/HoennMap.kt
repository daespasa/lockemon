package dev.lockemon.ui.diario

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import dev.lockemon.ui.theme.Ink
import dev.lockemon.ui.theme.MedalBadge
import dev.lockemon.ui.theme.PlayerPin
import kotlin.math.cos
import kotlin.math.sin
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
// ponytail: sin zoom con los dedos; a escala entera el mapa ya ocupa el ancho del móvil. Añadirlo si cuesta tocar los pines.
@Composable
fun HoennMap(members: List<MemberView>, data: GameData, onPlayer: (MemberView) -> Unit, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val image by produceState<ImageBitmap?>(null, assets) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.open("gamedata/sprites/hoenn.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    // Última posición conocida de cada jugador, para cuando guarda en un interior sin sección.
    val last = remember { mutableMapOf<String, Pair<Float, Float>>() }
    val mine = members.firstOrNull { it.isMe }?.badges ?: 0
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        val scale = (constraints.maxWidth / MAP_W).coerceAtLeast(1)
        val tile = with(density) { (8 * scale).toDp() }
        Box(Modifier.size(with(density) { (MAP_W * scale).toDp() }, with(density) { (MAP_H * scale).toDp() })
            .testTag("hoenn-map").semantics { contentDescription = "Mapa de Hoenn" }) {
            Canvas(Modifier.matchParentSize()) {
                image?.let { drawImage(it, dstSize = IntSize(MAP_W * scale, MAP_H * scale), filterQuality = FilterQuality.None) }
            }
            GYMS.forEachIndexed { i, sec ->
                val (cx, cy) = data.sectionBox(sec)?.center() ?: return@forEachIndexed
                MedalBadge(i, got = i < mine, Modifier.testTag("gym-$i").offset(tile * cx - 10.dp, tile * cy - 10.dp).size(20.dp))
            }
            val placed = members.mapNotNull { m ->
                pinTile(m.summary, data, last[m.memberId])?.also { last[m.memberId] = it }?.let { m to it }
            }
            placed.groupBy({ it.second }, { it.first }).forEach { (pos, group) ->
                group.forEachIndexed { k, m ->
                    // Varios en la misma sección: en círculo para que no se tapen.
                    val angle = 2 * Math.PI * k / group.size
                    val r = if (group.size > 1) 10.dp else 0.dp
                    val x = tile * pos.first + r * cos(angle).toFloat()
                    val y = tile * pos.second + r * sin(angle).toFloat()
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
    }
}
