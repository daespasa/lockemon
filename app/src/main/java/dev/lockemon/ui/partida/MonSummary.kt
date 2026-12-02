package dev.lockemon.ui.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.lockemon.gen3.*
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.PokemonSprite

private val PAGES = listOf("INFO" to "INFO", "STATS" to "ESTAD.", "MOVES" to "MOVS.")
private val STAT_NAMES = listOf("PS", "ATAQUE", "DEFENSA", "VELOCIDAD", "AT. ESP.", "DEF. ESP.") // orden de Stats
private val SHOWN = listOf(0, 1, 2, 4, 5, 3) // orden del juego: Vel al final
private val Up = Color(0xFFD83828)
private val Down = Color(0xFF3858D8)

/** Variocolor de Gen 3: (TID ^ SID ^ PID alto ^ PID bajo) < 8. */
internal fun Pokemon.isShiny(): Boolean {
    val parts = otId xor pid
    return ((parts xor (parts ushr 16)) and 0xffffL) < 8
}

/** Ficha del juego, solo de lectura: INFO, ESTADÍSTICAS y MOVIMIENTOS. Un huevo solo muestra sus ciclos. */
// ponytail: las páginas se cambian tocando las pestañas (o con la cruceta sobre ellas); sin atajos L/R.
@Composable
fun MonSummary(mon: Pokemon, data: GameData, onClose: () -> Unit) {
    val species = data.species(mon.species)
    var page by rememberSaveable(mon.pid) { mutableIntStateOf(0) }
    val color = Section.PARTIDA.color
    GbaWindow(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mon.isEgg) {
                Text("Huevo", style = gbaText())
                // En un huevo, la amistad guarda los ciclos que faltan para que eclosione.
                Text("Ciclos para eclosionar: ${mon.friendship}", style = gbaText())
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    species?.let { PokemonSprite(it.nationalId, shiny = mon.isShiny(), sizeDp = 96) }
                    Column(Modifier.padding(start = 10.dp)) {
                        val name = mon.nickname.ifBlank { species?.nameEs ?: "Pokémon" }
                        Text(name, style = gbaText())
                        // Con mote, debajo la especie (el nombre por defecto es la especie en mayúsculas).
                        if (species != null && !name.equals(species.nameEs, ignoreCase = true)) Text(species.nameEs, style = gbaText())
                        mon.level?.let { Text("Nv. $it", style = gbaText()) }
                    }
                }
                SmallTabs(PAGES.map { it.second }, page, color, { "summary-${PAGES[it].first}" }) { page = it }
                when (page) {
                    0 -> Info(mon, species, data)
                    1 -> StatsPage(mon, species, data)
                    else -> Moves(mon, data)
                }
            }
            MenuWindow(listOf(MenuOption("CERRAR", "close-summary", onClose)))
        }
    }
}

@Composable
private fun Field(label: String, value: String, valueModifier: Modifier = Modifier, valueColor: Color = GbaInk) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = gbaText())
        Text(value, style = gbaText().copy(color = valueColor), modifier = valueModifier)
    }
}

@Composable
private fun TypeChip(type: String) {
    Text(typeLabel(type).uppercase(), style = gbaText(), modifier = Modifier
        .background(typeColor(type), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp))
}

@Composable
private fun Info(mon: Pokemon, species: SpeciesInfo?, data: GameData) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("TIPO", style = gbaText(), modifier = Modifier.weight(1f))
            species?.types?.forEach { TypeChip(it) }
        }
        Field("NATURALEZA", natureOf(mon.pid).nameEs)
        Field("OBJETO", data.item(mon.heldItem)?.nameEs ?: "Ninguno")
        Field("ENTRENADOR", mon.otName)
        Field("Nº ID", "%05d".format(mon.otId and 0xffff))
    }
}

@Composable
private fun StatsPage(mon: Pokemon, species: SpeciesInfo?, data: GameData) {
    val stats = mon.effectiveStats(data)?.toList()
    val nature = natureOf(mon.pid)
    val ivs = mon.ivs.toList(); val evs = mon.evs.toList()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row { listOf("", "VALOR", "IV", "EV").forEachIndexed { i, h ->
            Text(h, style = gbaText(), modifier = Modifier.weight(if (i == 0) 2f else 1f)) } }
        SHOWN.forEach { i ->
            val (tag, tint) = when (i) {
                nature.up -> "stat-up-$i" to Up
                nature.down -> "stat-down-$i" to Down
                else -> "stat-$i" to GbaInk
            }
            Row {
                Text(STAT_NAMES[i], style = gbaText().copy(color = tint), modifier = Modifier.weight(2f))
                Text(stats?.get(i)?.toString() ?: "—", style = gbaText().copy(color = tint), modifier = Modifier.weight(1f).testTag(tag))
                Text("${ivs[i]}", style = gbaText(), modifier = Modifier.weight(1f))
                Text("${evs[i]}", style = gbaText(), modifier = Modifier.weight(1f))
            }
        }
        val ability = species?.abilityIds?.let { it.getOrNull(mon.abilitySlot) ?: it.firstOrNull() }?.let(data::ability)
        Text("HABILIDAD", style = gbaText(), modifier = Modifier.padding(top = 6.dp))
        TextBox(Modifier.fillMaxWidth()) {
            Column {
                Text(ability?.nameEs ?: "—", style = gbaText())
                ability?.desc?.takeIf { it.isNotBlank() }?.let { Text(it, style = gbaText()) }
            }
        }
    }
}

@Composable
private fun Moves(mon: Pokemon, data: GameData) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        mon.moves.forEachIndexed { i, id ->
            val move = data.move(id)
            if (move == null) { Text("—", style = gbaText()); return@forEachIndexed }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(move.nameEs, style = gbaText(), modifier = Modifier.weight(1f))
                    if (move.type.isNotBlank()) TypeChip(move.type)
                }
                // ponytail: el máximo es el PP base; los Más PP no se leen de la partida todavía.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PP ${mon.pp[i]}/${move.pp}", style = gbaText())
                    Text("Pot. ${move.power.takeIf { it > 1 } ?: "—"}", style = gbaText())
                    Text("Prec. ${move.accuracy.takeIf { it > 0 } ?: "—"}", style = gbaText())
                }
                if (move.desc.isNotBlank()) Text(move.desc, style = gbaText().copy(color = GbaInk.copy(alpha = 0.75f)))
            }
        }
    }
}
