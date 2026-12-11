package dev.lockemon.ui.diario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.MemberView
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.gba.GbaDivider
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.MenuOption
import dev.lockemon.ui.gba.MenuWindow
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.SmallTabs
import dev.lockemon.ui.gba.gbaText

/** Une el historial persistente con la última partida, también en servidores anteriores a la migración. */
internal fun MemberView.recordedLocations(): Set<Int> = buildSet {
    val save = summary
    val trainer = save?.let { (it.trainerId.toLong() and 0xffff) or ((it.secretId.toLong() and 0xffff) shl 16) }
    catchHistory?.takeIf { trainer == null || it.trainer == trainer }?.let { addAll(it.locations) }
    if (save == null) return@buildSet
    sequenceOf(save.party.asSequence(), save.boxes.asSequence().flatMap { it.asSequence().filterNotNull() },
        save.daycare.asSequence()).flatten().forEach { mon ->
        if (!mon.isEgg && mon.otId == trainer && (mon.metLevel ?: 0) in 1..100 &&
            mon.metLocation in 0 until 0xfd && (save.version == null || !mon.isEmeraldRouteGift())
        ) {
            add(mon.metLocation)
        }
    }
}

@Composable
internal fun RoutesDialog(member: MemberView, data: GameData, onClose: () -> Unit) {
    val routes = data.routes()
    val caught = remember(member) { member.recordedLocations() }
    var filter by rememberSaveable(member.memberId) { mutableIntStateOf(0) }
    val visible = when (filter) {
        1 -> routes.filter { it.metLocation in caught }
        2 -> routes.filterNot { it.metLocation in caught }
        else -> routes
    }
    Dialog(onDismissRequest = onClose) {
        GbaWindow(modifier = Modifier.fillMaxWidth().testTag("route-dialog")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (member.isMe) "MIS RUTAS" else "RUTAS DE ${member.name}", style = gbaText())
                SmallTabs(listOf("TODAS", "CAPTURA", "SIN REG."), filter, Section.DIARIO.color,
                    { "route-filter-$it" }, { filter = it })
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    if (visible.isEmpty()) item {
                        Text("No hay rutas en esta vista.", style = gbaText(), modifier = Modifier.padding(vertical = 8.dp))
                    }
                    items(visible, key = { it.number }) { route ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("route-${route.number}"),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(route.name, style = gbaText(), modifier = Modifier.weight(1f))
                            Text(if (route.metLocation in caught) "Capturada" else "Sin registro", style = gbaText())
                        }
                        GbaDivider()
                    }
                }
                MenuWindow(listOf(MenuOption("CERRAR", "close-routes", onClose)))
            }
        }
    }
}
