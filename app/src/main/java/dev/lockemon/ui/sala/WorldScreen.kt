package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.RoomEmblem
import dev.lockemon.data.WorldPage
import dev.lockemon.data.WorldRoom
import dev.lockemon.ui.gba.*

@Composable
internal fun WorldScreen(
    page: WorldPage?, busy: Boolean, hasPrevious: Boolean, myRooms: Set<String>,
    onLoad: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onOpen: (WorldRoom) -> Unit, onBack: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler { onBack() }
    Column(
        Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp).testTag("room-world"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SignWindow(Modifier.fillMaxWidth()) { Text("MUNDO LOCKE", style = gbaText()) }
        val visibleRooms = page?.rooms.orEmpty()
        if (visibleRooms.isEmpty()) {
            GbaWindow(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(when {
                        busy -> "Buscando salas públicas…"
                        page == null -> "No se pudo cargar el mundo."
                        else -> "No hay salas públicas abiertas en esta página."
                    }, style = gbaText())
                    if (!busy) RoomAction("ACTUALIZAR", "world-refresh", onLoad, Modifier.fillMaxWidth())
                }
            }
        } else key(visibleRooms.first().id) {
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).background(WorldGrass).testTag("world-route"),
            ) {
                itemsIndexed(visibleRooms, key = { _, room -> room.id }) { index, room ->
                    val joined = room.id in myRooms
                    WorldStop(room, index % 2 == 0, joined) {
                        if (!busy) {
                            if (joined) onOpen(room) else selected = room.id
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RoomAction("VOLVER", "world-back", onBack, Modifier.weight(1f))
            if (!busy && hasPrevious) RoomAction("ANTERIOR", "world-prev", onPrevious, Modifier.weight(1f))
            if (!busy && page?.next != null) RoomAction("SIGUIENTE", "world-next", onNext, Modifier.weight(1f))
        }
    }
    page?.rooms?.firstOrNull { it.id == selected }?.let { room ->
        Dialog(onDismissRequest = { selected = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SignWindow(Modifier.fillMaxWidth()) { Text("¿Unirte a ${room.name}?", style = gbaText()) }
                ChoiceMenu(listOf("VOLVER", "UNIRME"), onChoose = {
                    selected = null
                    if (it == 1 && !busy) onOpen(room)
                }, onB = { selected = null }, tags = listOf("world-cancel", "world-join"))
            }
        }
    }
}

private val WorldGrass = Color(0xFFA8D68E)
private val WorldShade = Color(0xFF76B579)
private val WorldRoad = Color(0xFFF4D89A)
private val WorldWater = Color(0xFF7ABFC6)

@Composable
private fun WorldStop(room: WorldRoom, left: Boolean, joined: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = if (left) Alignment.CenterStart else Alignment.CenterEnd) {
        Canvas(Modifier.matchParentSize()) {
            val center = size.width / 2
            val stop = if (left) size.width * .29f else size.width * .71f
            val path = Path().apply {
                moveTo(center, 0f)
                lineTo(center, size.height / 2)
                lineTo(stop, size.height / 2)
                moveTo(center, size.height / 2)
                lineTo(center, size.height)
            }
            drawPath(path, WorldRoad, style = Stroke(width = 12.dp.toPx()))
            val tile = 14.dp.toPx()
            val bank = if (left) size.width - tile * 3 else tile
            drawRect(WorldWater, Offset(bank, tile * 2), Size(tile * 2, tile * 2))
            drawRect(WorldWater, Offset(bank - tile, tile * 3), Size(tile, tile))
            val grove = bank + tile
            drawRect(WorldShade, Offset(grove + tile / 4, 0f), Size(tile / 2, tile / 4))
            drawRect(WorldShade, Offset(grove, tile / 4), Size(tile, tile / 2))
            drawRect(WorldShade, Offset(grove + tile / 4, tile * .75f), Size(tile / 2, tile / 4))
        }
        RoomAction(room.name, "world-room-${room.id}", onClick, Modifier.fillMaxWidth(.65f).padding(8.dp),
            tone = WorldRoad, detail = if (joined) "Ya estás dentro" else null,
            icon = { RoomMark(RoomEmblem.from(room.emblem)) })
    }
}
