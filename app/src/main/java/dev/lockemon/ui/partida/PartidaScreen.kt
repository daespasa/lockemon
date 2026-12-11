package dev.lockemon.ui.partida

import androidx.compose.ui.platform.testTag

import androidx.compose.ui.semantics.Role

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
import androidx.compose.foundation.clickable
import dev.lockemon.ui.gba.*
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
internal fun typeColor(type: String) = types[type]?.second ?: Ink.paper

@Composable
internal fun PokemonLine(mon: Pokemon, data: GameData, onClick: (() -> Unit)? = null) {
    val species = data.species(mon.species)
    LineRow(if (onClick != null) Modifier.testTag("mon-${mon.pid}")
        .clickable(onClickLabel = "Ver ficha", role = Role.Button, onClick = onClick) else Modifier) {
        Box(Modifier.size(48.dp).background(types[species?.types?.firstOrNull()]?.second ?: Ink.paper, CircleShape)
            .border(2.dp, Ink.ink, CircleShape), contentAlignment = Alignment.Center) {
            if (mon.isEgg) Icon(PixelIcons.egg, null, Modifier.size(24.dp), tint = Ink.ink)
            else if (species != null) {
                PokemonSprite(species.nationalId, shiny = mon.isShiny(), sizeDp = 46, hop = true)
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
    LineRow {
        species?.let { PokemonSprite(it.nationalId, sizeDp = 48, hop = true) }
        Text(event?.payload?.get("nickname")?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?: mon?.nickname?.ifBlank { null } ?: species?.nameEs ?: "Pokémon $pid", Modifier.padding(8.dp), style = gbaText())
        if (species != null) Text(species.nameEs, style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
    }
}

@Composable
private fun LineRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, content = content)

private val ndsPocketNames = mapOf(
    "items" to "Objetos", "key_items" to "Objetos clave", "machines" to "MT y MO",
    "mail" to "Cartas", "medicine" to "Medicinas", "berries" to "Bayas",
    "balls" to "Poké Balls", "battle" to "Combate",
)

private val PAGES = listOf("EQUIPO", "CAJAS", "MOCHILA", "MUERTOS")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartidaScreen(
    state: RoomState, data: GameData, onRestore: (() -> Unit)? = null, onRules: (() -> Unit)? = null,
) {
    val member = state.members.firstOrNull { it.isMe }
    val save = member?.summary
    var tab by rememberSaveable(state.room.id) { mutableIntStateOf(0) }
    var export by rememberSaveable(state.room.id) { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Pokemon?>(null) }
    viewing?.let { MonDialog(it, data) { viewing = null } }
    val nds = save?.version == null && state.room.platform == Platform.NDS
    val color = Section.PARTIDA.color
    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(horizontal = 12.dp)) {
        onRules?.let {
            RoomAction("REGLAMENTO DEL LOCKE", "partida-rules", it, Modifier.fillMaxWidth(),
                icon = { ItemSprite("card-key", 24) })
        }
        onRestore?.let {
            RoomAction("RESTAURAR ÚLTIMO GUARDADO", "partida-restore", it, Modifier.fillMaxWidth())
        }
        Box(Modifier.padding(vertical = 10.dp)) {
            SmallTabs(PAGES, tab, color, { "page-${PAGES[it]}" }) { tab = it }
        }
        key(tab) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (save == null && tab != 3) {
                    item("empty") { TextBox(Modifier.fillMaxWidth()) { Text("Aún no has guardado.", style = gbaText()) } }
                } else when (tab) {
                    0 -> {
                        val party = save!!.party
                        item("party") {
                            TabCard("EQUIPO", color, Modifier.fillMaxWidth()) {
                                if (party.isEmpty()) Text("Aún no tienes Pokémon.", style = gbaText())
                                party.forEach { PokemonLine(it, data) { viewing = it } }
                            }
                        }
                        if (party.any { !it.isEgg && data.species(it.species) != null }) item("export") {
                            MenuWindow(listOf(MenuOption("EXPORTAR A SHOWDOWN", "export") { export = true }))
                        }
                    }
                    1 -> {
                        val boxes = save!!.boxes
                        if (!nds && boxes.all { box -> box.all { it == null } }) {
                            item("boxes-empty") {
                                TextBox(Modifier.fillMaxWidth()) { Text("Aún no tienes Pokémon en las cajas.", style = gbaText()) }
                            }
                        } else boxes.forEachIndexed { index, box ->
                            val filled = box.filterNotNull()
                            if (nds || filled.isNotEmpty()) item("box-$index") {
                                val name = save.boxNames.getOrNull(index).orEmpty().ifBlank { "Caja ${index + 1}" }
                                val label = if (nds && index + 1 == state.room.graveyardBox) "$name · Cementerio" else name
                                TabCard("$label · ${filled.size}/${box.size}", color, Modifier.fillMaxWidth()) {
                                    filled.forEach { PokemonLine(it, data) { viewing = it } }
                                }
                            }
                        }
                    }
                    2 -> {
                        val pockets = if (nds) ndsPocketNames.mapNotNull { (id, name) ->
                            save!!.bag[id]?.let { name to it }
                        } else listOf("MOCHILA" to save!!.bag.values.flatten())
                        for ((name, slots) in pockets) {
                            val entries = slots.filter { it.item != 0 && it.quantity > 0 }.groupBy { it.item }
                            item("bag-$name") {
                                TabCard(name, color, Modifier.fillMaxWidth()) {
                                    if (entries.isEmpty()) Text(if (nds) "Bolsillo vacío" else "Mochila vacía", style = gbaText())
                                    entries.forEach { (id, stacks) ->
                                        val item = data.item(id)
                                        LineRow {
                                            item?.sprite?.takeIf { it.isNotBlank() }?.let { ItemSprite(it, sizeDp = 44) }
                                            Text(item?.nameEs ?: "Objeto $id", Modifier.weight(1f).padding(start = 8.dp), style = gbaText())
                                            Text("×${stacks.sumOf { it.quantity }}", style = gbaText())
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> item("losses") {
                        TabCard("MUERTOS", color, Modifier.fillMaxWidth()) {
                            if (member == null || member.deadPids.isEmpty()) Text("Sin muertos registrados", style = gbaText())
                            else member.deadPids.forEach { DeathLine(it, state.events, member, data) }
                        }
                    }
                }
            }
        }
    }
    if (export && save != null) {
        val text = remember(save.party, data) { ShowdownExport.team(save.party, data) }
        val clipboard = LocalClipboardManager.current
        var copied by remember(text) { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { export = false }, containerColor = Color.Transparent, dragHandle = null) {
            Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextBox(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    SelectionContainer(Modifier.verticalScroll(rememberScrollState())) { Text(text, style = gbaText()) }
                }
                MenuWindow(listOf(MenuOption(if (copied) "EQUIPO COPIADO" else "COPIAR EQUIPO", "copy") {
                    clipboard.setText(AnnotatedString(text))
                    copied = true
                }, MenuOption("CERRAR", "close-export") { export = false }))
            }
        }
    }
}

/** Ficha de un Pokémon sobre la pantalla; atrás o CERRAR la cierran. */
@Composable
internal fun MonDialog(mon: Pokemon, data: GameData, onClose: () -> Unit) =
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) { MonSummary(mon, data, onClose) }
