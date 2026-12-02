package dev.lockemon.ui.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.gen3.*
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.theme.*
import kotlinx.serialization.json.*

private val types = mapOf(
    "grass" to ("Planta" to Color(0xff94cc84)), "fire" to ("Fuego" to Color(0xfff28a6a)),
    "water" to ("Agua" to Color(0xff86b4ee)), "electric" to ("Eléctrico" to Color(0xfff6da6a)),
    "psychic" to ("Psíquico" to Color(0xffee9ac2)), "normal" to ("Normal" to Color(0xffd6d0bc)),
    "flying" to ("Volador" to Color(0xffbccdf2)), "fighting" to ("Lucha" to Color(0xffd88a74)),
    "rock" to ("Roca" to Color(0xffd6c488)), "steel" to ("Acero" to Color(0xffccd4dc)),
    "poison" to ("Veneno" to Color(0xffc49ad6)), "dark" to ("Siniestro" to Color(0xff9a8c88)),
    "ice" to ("Hielo" to Color(0xffbce8ee)), "ground" to ("Tierra" to Color(0xffe6cc98)),
    "bug" to ("Bicho" to Color(0xffc6d676)), "dragon" to ("Dragón" to Ink.partida), "ghost" to ("Fantasma" to Ink.admin),
)

internal fun typeLabel(type: String) = types[type]?.first ?: type

@Composable
internal fun PokemonLine(mon: Pokemon, data: GameData) {
    val species = data.species(mon.species)
    Line {
        Box(Modifier.size(48.dp).background(types[species?.types?.firstOrNull()]?.second ?: Ink.paper, CircleShape)
            .border(2.dp, Ink.ink, CircleShape), contentAlignment = Alignment.Center) {
            if (mon.isEgg) Icon(PixelIcons.egg, null, Modifier.size(24.dp), tint = Ink.ink)
            else if (species != null) {
                val parts = mon.otId xor mon.pid
                val shiny = ((parts xor (parts ushr 16)) and 0xffffL) < 8
                PokemonSprite(species.nationalId, shiny = shiny, sizeDp = 46, hop = true)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(if (mon.isEgg) "Huevo" else mon.nickname.ifBlank { species?.nameEs ?: "Pokémon" }, style = gbaText())
            if (!mon.isEgg && species != null) Text(species.nameEs, style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
        }
        Column(horizontalAlignment = Alignment.End) {
            mon.level?.let { Text("Nv $it", style = gbaText()) }
            if (mon.currentHp != null && mon.maxHp != null) Text("${mon.currentHp}/${mon.maxHp} PS", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun DeathLine(pid: Long, events: List<EventDto>, member: MemberView, data: GameData) {
    val event = events.firstOrNull { it.member == member.memberId && it.kind == "death" && it.payload["pid"]?.jsonPrimitive?.longOrNull == pid }
    val mon = member.summary?.let { summary -> summary.party.find { it.pid == pid } ?: summary.boxes.asSequence().flatten().filterNotNull().find { it.pid == pid } }
    val species = (event?.payload?.get("species")?.jsonPrimitive?.intOrNull ?: mon?.species)?.let(data::species)
    Line {
        species?.let { PokemonSprite(it.nationalId, sizeDp = 48, hop = true) }
        Text(event?.payload?.get("nickname")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: mon?.nickname?.ifBlank { null } ?: species?.nameEs ?: "Pokémon $pid", Modifier.padding(8.dp), style = gbaText())
        if (species != null) Text(species.nameEs, style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartidaScreen(state: RoomState, data: GameData) {
    val member = state.members.firstOrNull { it.isMe }
    val save = member?.summary
    var tab by rememberSaveable(state.room.id) { mutableIntStateOf(0) }
    var export by rememberSaveable(state.room.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Mi partida", style = gbaText(), modifier = Modifier.padding(vertical = 12.dp))
        IndexTabs(listOf("Equipo", "Cajas", "Mochila", "Bajas"), tab) { tab = it }
        key(tab) {
            GbaWindow(modifier = Modifier.fillMaxSize()) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(4.dp)) {
                if (save == null && tab != 3) {
                    item("empty") { Text("Partida sin empezar") }
                } else when (tab) {
                    0 -> {
                        val party = save!!.party
                        if (party.isEmpty()) item("empty") { Text("Partida sin empezar") }
                        itemsIndexed(party, key = { i, m -> "party-$i-${m.pid}" }) { _, m -> PokemonLine(m, data) }
                        if (party.any { !it.isEgg && data.species(it.species) != null }) {
                            item("export") { InkButton("Exportar a Showdown", { export = true }) }
                        }
                    }
                    1 -> save!!.boxes.forEachIndexed { index, box ->
                        val filled = box.withIndex().filter { it.value != null }
                        item("box-$index") {
                            val name = save.boxNames.getOrNull(index).orEmpty().ifBlank { "Caja ${index + 1}" }
                            Text("$name · ${filled.size}/${box.size}", style = gbaText(),
                                modifier = Modifier.padding(vertical = 8.dp))
                        }
                        items(filled, key = { "slot-$index-${it.index}" }) { PokemonLine(it.value!!, data) }
                    }
                    2 -> {
                        val entries = save!!.bag.values.flatten().filter { it.item != 0 && it.quantity > 0 }
                            .groupBy { it.item }
                        if (entries.isEmpty()) item("empty") { Text("Mochila vacía") }
                        items(entries.keys.toList(), key = { it }) { id ->
                            val item = data.item(id)
                            Line {
                                item?.sprite?.takeIf { it.isNotBlank() }?.let { ItemSprite(it, sizeDp = 44) }
                                Text(item?.nameEs ?: "Objeto $id", Modifier.weight(1f).padding(start = 8.dp), style = gbaText())
                                Text("×${entries.getValue(id).sumOf { it.quantity }}", style = gbaText())
                            }
                        }
                    }
                    3 -> {
                        if (member == null || member.deadPids.isEmpty()) item("empty") { Text("Sin bajas registradas") }
                        else itemsIndexed(member.deadPids, key = { i, pid -> "death-$i-$pid" }) { _, pid -> DeathLine(pid, state.events, member, data) }
                    }
                }
            } }
        }
    }
    if (export && save != null) {
        val text = remember(save.party, data) { ShowdownExport.team(save.party, data) }
        val clipboard = LocalClipboardManager.current
        var copied by remember(text) { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { export = false }, containerColor = Color.Transparent, dragHandle = null) {
            GbaWindow(modifier = Modifier.fillMaxWidth().padding(8.dp)) { Column(Modifier.fillMaxWidth()) {
                Text("Equipo para Showdown", style = gbaText())
                SelectionContainer(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) { Text(text) }
                InkButton(if (copied) "Equipo copiado" else "Copiar equipo", {
                    clipboard.setText(AnnotatedString(text))
                    copied = true
                }, primary = true)
            } }
        }
    }
}
