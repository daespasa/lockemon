package dev.lockemon.ui.torneos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.data.*
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.ItemSprite

internal val formats = mapOf("libre" to "LIBRE", "level_cap" to "LÍMITE DE NIVEL", "no_legendaries" to "SIN LEGENDARIOS")
private val indigo = Section.TORNEOS.color
private val gold = Color(0xFFFFDB65)
private val mist = Color(0xFFE6E9FA)

private val TournamentMatch.ready get() = first.isNotEmpty() && second.isNotEmpty()
private fun TournamentMatch.includes(user: String) = user == first || user == second
internal fun TournamentMatch.upNext(user: String) = ready && includes(user) && status != "confirmed"

private fun roundName(round: Int, last: Int) = when (last - round) {
    0 -> "FINAL"
    1 -> "SEMIFINALES"
    2 -> "CUARTOS"
    else -> "RONDA $round"
}

@Composable
private fun Caption(value: String, modifier: Modifier = Modifier) {
    Text(value, modifier, style = gbaText().copy(fontSize = 20.sp, lineHeight = 23.sp, shadow = Shadow.None, color = indigo))
}

@Composable
internal fun TournamentCard(
    cup: Tournament, entrants: List<String>, matches: List<TournamentMatch>, user: String,
    admin: Boolean, busy: Boolean, display: (String) -> String, join: (Boolean) -> Unit, draw: () -> Unit,
    play: (TournamentMatch) -> Unit, report: (TournamentMatch, String) -> Unit,
) {
    val joined = user in entrants
    val finished = cup.status == "finished"
    val last = matches.maxOfOrNull { it.round }?.coerceIn(0, 32) ?: 0
    val next = matches.firstOrNull { it.upNext(user) }
    val focus = next?.round ?: matches.firstOrNull { it.ready && it.status != "confirmed" }?.round ?: last
    var round by rememberSaveable(cup.id, focus) { mutableIntStateOf(focus) }
    val header = when {
        finished -> "TORNEO FINALIZADO"
        cup.status == "open" -> if (joined) "INSCRIPCIÓN CONFIRMADA" else "INSCRIPCIÓN ABIERTA"
        next != null && round == focus -> "TU DUELO · ${roundName(focus, last)}"
        else -> "EN JUEGO"
    }
    TabCard(header, indigo, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ItemSprite(if (finished) "coin-case" else Section.TORNEOS.icon, 32)
                Column(Modifier.weight(1f)) {
                    Text(cup.name, Modifier.semantics { heading() }, style = gbaText().copy(lineHeight = 26.sp))
                    Caption("${formats[cup.format] ?: cup.format} · ${entrants.size} ${if (entrants.size == 1) "inscrito" else "inscritos"}")
                }
            }
            if (cup.status == "open") {
                Text(when {
                    entrants.isEmpty() -> "Sé el primero en inscribirte."
                    else -> entrants.joinToString("  ·  ") { display(it) + if (it == user) " (tú)" else "" }
                }, Modifier.fillMaxWidth().background(mist).padding(8.dp), style = gbaText().copy(lineHeight = 26.sp))
                if (admin && entrants.size >= 2) {
                    RoomAction("SORTEAR CUADRO", "draw-${cup.id}", draw, Modifier.fillMaxWidth(), tone = gold, enabled = !busy)
                }
                RoomAction(if (joined) "SALIR DEL TORNEO" else "INSCRIBIRME", "join-${cup.id}", { join(!joined) },
                    Modifier.fillMaxWidth(), tone = if (joined) Color.White else indigo, enabled = !busy)
                if (entrants.size < 2) Caption("El sorteo necesita al menos dos jugadores.")
                return@Column
            }
            if (finished && cup.winner.isNotBlank()) {
                Text("Campeón · ${display(cup.winner)}", Modifier.fillMaxWidth().background(gold).padding(8.dp), style = gbaText())
            }
            if (last == 0) {
                Caption("Preparando el cuadro…")
                return@Column
            }
            val visible = round.coerceIn(1, last)
            val group = matches.filter { it.round == visible }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (last > 1) RoomAction("<", "previous-${cup.id}", { round = visible - 1 }, Modifier.width(48.dp),
                    description = "Ronda anterior", enabled = visible > 1)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Caption(roundName(visible, last))
                    Caption("Cerrados · ${group.count { it.status == "confirmed" }}/${group.size}")
                }
                if (last > 1) RoomAction(">", "next-${cup.id}", { round = visible + 1 }, Modifier.width(48.dp),
                    description = "Ronda siguiente", enabled = visible < last)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(last) { i ->
                    Box(Modifier.weight(1f).height(5.dp).background(when {
                        i + 1 == visible -> indigo
                        i + 1 < visible -> gold
                        else -> GbaShadow
                    }))
                }
            }
            group.withIndex().sortedByDescending { it.value.upNext(user) }.forEach { (slot, match) ->
                key(match.id) {
                    Duel(match, slot + 1, user, admin, busy, display, { play(match) }, { report(match, it) })
                }
            }
        }
    }
}

@Composable
private fun Duel(
    match: TournamentMatch, slot: Int, user: String, admin: Boolean, busy: Boolean,
    display: (String) -> String, play: () -> Unit, report: (String) -> Unit,
) {
    val mine = match.upNext(user)
    val confirmed = match.status == "confirmed"
    val reported = match.status == "reported"
    val bye = confirmed && !match.ready
    val status = when {
        bye -> "PASE DIRECTO"
        confirmed -> "CERRADO"
        reported -> "POR CONFIRMAR"
        !match.ready -> "ESPERANDO RIVAL"
        mine -> "LISTO PARA COMBATIR"
        else -> "PENDIENTE"
    }
    Column(Modifier.fillMaxWidth().border(2.dp, if (mine) indigo else GbaShadow)
        .background(if (mine) mist else Color.White).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Caption("DUELO $slot · $status")
        val players = listOf(match.first, match.second)
        players.forEachIndexed { index, id ->
            if (id.isBlank() && bye) return@forEachIndexed
            val won = confirmed && id.isNotEmpty() && match.winner == id
            Row(Modifier.fillMaxWidth().background(if (won) gold else Color.Transparent).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Caption(if (index == 0) "A" else "B")
                Text(if (id.isBlank()) "Por determinar" else display(id) + if (id == user) " (tú)" else "",
                    Modifier.weight(1f), style = gbaText().copy(lineHeight = 25.sp))
                if (won) Caption("GANÓ")
            }
        }
        if (reported) Text("Propuesta · ${display(match.winner)}", style = gbaText())
        if (!match.ready) return@Column
        val fight = mine && !reported
        RoomAction(if (fight) "COMBATIR" else "VER COMBATE", "fight-${match.id}", play,
            Modifier.fillMaxWidth(), tone = if (fight) indigo else Color.White)
        if (confirmed || (!admin && (!mine || match.native))) return@Column
        if (reported && !admin) {
            if (match.reportedBy != user) RoomAction("CONFIRMAR RESULTADO", "confirm-${match.id}",
                { report(match.winner) }, Modifier.fillMaxWidth(), tone = gold, enabled = !busy)
            else Caption("A la espera de tu rival.")
        } else {
            var expanded by remember(match.status, match.native) { mutableStateOf(false) }
            RoomAction(when {
                expanded -> "CANCELAR"
                match.native -> "ARBITRAR"
                else -> "ANOTAR RESULTADO"
            }, "score-${match.id}", { expanded = !expanded }, Modifier.fillMaxWidth(), enabled = !busy)
            if (expanded) players.forEachIndexed { index, id ->
                RoomAction("Gana ${if (index == 0) "A" else "B"} · ${display(id)}", "win-${match.id}-$index",
                    { report(id) }, Modifier.fillMaxWidth(), tone = gold, enabled = !busy)
            }
        }
    }
}
