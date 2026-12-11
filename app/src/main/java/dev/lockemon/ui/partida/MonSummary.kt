package dev.lockemon.ui.partida

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.lockemon.gen3.*
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.PokemonSprite
import dev.lockemon.ui.theme.ItemSprite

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
@Composable
fun MonSummary(mon: Pokemon, data: GameData, onClose: () -> Unit) {
    val species = data.species(mon.species)
    var page by rememberSaveable(mon.pid) { mutableIntStateOf(0) }
    val color = Section.PARTIDA.color
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    GbaWindow(modifier = Modifier.fillMaxWidth().testTag("mon-summary").onPreviewKeyEvent { event ->
        if (mon.isEgg || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val direction = when (event.key) {
            Key.ButtonL1 -> -1
            Key.ButtonR1 -> 1
            else -> return@onPreviewKeyEvent false
        }
        if (event.nativeKeyEvent.repeatCount == 0) page = (page + direction + PAGES.size) % PAGES.size
        true
    }.focusRequester(focus).focusable()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                key(page) {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        when (page) {
                            0 -> Info(mon, species, data)
                            1 -> StatsPage(mon, species, data)
                            else -> Moves(mon, data)
                        }
                    }
                }
            }
            MenuWindow(listOf(MenuOption("CERRAR", "close-summary", onClose)))
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = gbaText(), modifier = Modifier.weight(1f))
        Text(value, style = gbaText(), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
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
        val held = data.item(mon.heldItem)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            held?.sprite?.takeIf { it.isNotBlank() }?.let { ItemSprite(it, sizeDp = 24) }
            Box(Modifier.weight(1f)) { Field("OBJETO", held?.nameEs ?: "Ninguno") }
        }
        Field("ENTRENADOR", mon.otName)
        Field("Nº ID", "%05d".format(mon.otId and 0xffff))
        Field(if (mon.metLevel == 0) "ECLOSIONÓ EN" else "LUGAR DE ENCUENTRO", data.metLocationName(mon.metLocation) ?: "—")
        Field("AMISTAD", mon.friendship.toString())
        Field("EXPERIENCIA", mon.experience.toString())
        val level = mon.level ?: species?.growthRate?.levelFor(mon.experience)
        val next = if (level != null && level in 1..99 && species != null) {
            (species.growthRate.expAt(level + 1) - mon.experience).coerceAtLeast(0).toString()
        } else if (level == 100) "Nivel máximo" else "—"
        Field("PARA SIGUIENTE NV.", next)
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
            val label = when (i) {
                nature.up -> "${STAT_NAMES[i]} ▲"
                nature.down -> "${STAT_NAMES[i]} ▼"
                else -> STAT_NAMES[i]
            }
            val natureDesc = when (i) {
                nature.up -> "Sube por naturaleza"
                nature.down -> "Baja por naturaleza"
                else -> null
            }
            Row {
                Text(label, style = gbaText().copy(color = tint), modifier = Modifier.weight(2f))
                val value = stats?.get(i)?.let { stat -> if (i == 0) "${mon.currentHp ?: stat}/$stat" else stat.toString() }
                Text(
                    value ?: "—",
                    style = gbaText().copy(color = tint),
                    modifier = Modifier.weight(1f).testTag(tag)
                        .then(if (natureDesc != null) Modifier.semantics { stateDescription = natureDesc } else Modifier),
                )
                Text("${ivs[i]}", style = gbaText(), modifier = Modifier.weight(1f))
                Text("${evs[i]}", style = gbaText(), modifier = Modifier.weight(1f))
            }
        }
        val abilityId = mon.abilityId ?: species?.abilityIds?.let { it.getOrNull(mon.abilitySlot) ?: it.firstOrNull() }
        val ability = abilityId?.let(data::ability)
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
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("PP ${mon.pp[i]}/${mon.maxPp(i, move.pp) ?: "—"}", style = gbaText())
                    Text("Pot. ${move.power.takeIf { it > 1 } ?: "—"}", style = gbaText())
                    Text("Prec. ${move.accuracy.takeIf { it > 0 } ?: "—"}", style = gbaText())
                }
                if (move.desc.isNotBlank()) Text(move.desc, style = gbaText().copy(color = GbaInk.copy(alpha = 0.75f)))
            }
        }
    }
}
