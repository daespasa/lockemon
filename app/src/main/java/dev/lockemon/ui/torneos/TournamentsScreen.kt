package dev.lockemon.ui.torneos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.PocketBaseException
import dev.lockemon.data.TournamentMatch
import dev.lockemon.data.RoomState
import dev.lockemon.data.TournamentBoard
import dev.lockemon.data.TournamentRepository
import dev.lockemon.ui.gba.GbaTextField
import dev.lockemon.ui.gba.RoomAction
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.TabCard
import dev.lockemon.ui.gba.gbaText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TournamentsScreen(
    state: RoomState,
    repository: TournamentRepository,
    user: String,
    admin: Boolean,
    team: String?,
    onCopyTeam: (() -> Unit)?,
) {
    val room = state.room.id
    var board by remember(room) { mutableStateOf<TournamentBoard?>(null) }
    var name by remember(room) { mutableStateOf("") }
    var format by remember(room) { mutableStateOf("libre") }
    var error by remember(room) { mutableStateOf<String?>(null) }
    var busy by remember(room) { mutableStateOf(false) }
    var arbitration by remember(room) { mutableStateOf<Pair<TournamentMatch, String>?>(null) }
    var playing by remember(room) { mutableStateOf<TournamentMatch?>(null) }
    val scope = rememberCoroutineScope()
    val color = Section.TORNEOS.color
    val formats = mapOf("libre" to "LIBRE", "level_cap" to "LÍMITE DE NIVEL", "no_legendaries" to "SIN LEGENDARIOS")
    fun act(operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                operation()
                board = repository.board(room)
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = (e as? PocketBaseException)?.serverMessage ?: e.localizedMessage ?: "No se pudo actualizar el torneo"
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(room, repository) {
        while (true) {
            if (!busy) {
                try {
                    val updated = repository.board(room)
                    if (!busy) board = updated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (board == null) error = (e as? PocketBaseException)?.serverMessage ?: e.localizedMessage ?: "No se pudieron cargar los torneos"
                }
            }
            delay(3_000)
        }
    }
    fun display(id: String) = state.members.firstOrNull { it.userId == id }?.name ?: "Por determinar"
    playing?.let { match ->
        Dialog(onDismissRequest = { playing = null }) {
            val playerIndex = listOf(match.first, match.second).indexOf(user)
            TournamentBattleWindow(match.id, team, repository, playerIndex) {
                playing = null
            }
        }
    }
    arbitration?.let { (match, winner) ->
        Dialog(onDismissRequest = { arbitration = null }) {
            TabCard("RESOLVER DUELO", color, Modifier.fillMaxWidth()) {
                Text("¿Confirmar a ${display(winner)} como ganador y cerrar el combate?", style = gbaText())
                TournamentAction("CONFIRMAR DECISIÓN", color) {
                    arbitration = null
                    act { repository.result(match.id, winner, overrideBattle = true) }
                }
                TournamentAction("CANCELAR", color) { arbitration = null }
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        error?.let { Text(it, style = gbaText()) }
        if (admin) TabCard("NUEVO TORNEO", color, Modifier.fillMaxWidth()) {
            GbaTextField(value = name, onValueChange = { name = it.take(80) }, placeholder = "Nombre", contentDescription = "Nombre del torneo")
            TournamentAction(formats.getValue(format), color, {
                val choices = formats.keys.toList()
                format = choices[(choices.indexOf(format) + 1) % choices.size]
            })
            if (name.isNotBlank() && !busy) TournamentAction("CREAR TORNEO", color, {
                act { repository.create(room, name, format); name = "" }
            })
        }
        if (onCopyTeam != null) TournamentAction("COPIAR EQUIPO SHOWDOWN", color, onCopyTeam)
        val current = board
        if (current == null && error == null) Text("Cargando torneos…", style = gbaText())
        if (current?.tournaments?.isEmpty() == true) Text("Todavía no hay torneos.", style = gbaText())
        current?.tournaments?.forEach { tournament ->
            val entries = current.entries.filter { it.tournament == tournament.id }
            val joined = entries.any { it.user == user }
            TabCard(tournament.name, color, Modifier.fillMaxWidth()) {
                Text(formats[tournament.format].orEmpty(), style = gbaText())
                if (tournament.winner.isNotEmpty()) Text("Ganador: ${display(tournament.winner)}", style = gbaText())
                if (tournament.status == "open") {
                    Text("Inscritos: ${entries.size}", style = gbaText())
                    if (!busy) TournamentAction(if (joined) "SALIR DEL TORNEO" else "INSCRIBIRME", color, {
                        act { repository.entry(tournament.id, !joined) }
                    })
                    if (admin && entries.size >= 2 && !busy) TournamentAction("SORTEAR CUADRO", color, {
                        act { repository.draw(tournament.id) }
                    })
                }
                current.matches.filter { it.tournament == tournament.id }.forEach { match ->
                    Text("Ronda ${match.round} · ${display(match.first)} / ${display(match.second)}", style = gbaText())
                    if (match.winner.isNotEmpty()) {
                        val label = if (match.status == "confirmed") "Ganador" else "Resultado propuesto"
                        Text("$label: ${display(match.winner)}", style = gbaText())
                    }
                    val participants = listOf(match.first, match.second)
                    if (participants.none { it.isEmpty() }) {
                        TournamentAction(
                            if (match.status == "pending" && user in participants) "COMBATIR" else "VER COMBATE",
                            color, { playing = match },
                        )
                    }
                    if (!busy && match.status != "confirmed" && participants.none { it.isEmpty() } &&
                        (admin || (!match.native && user in participants))) {
                        if (match.status == "pending" || admin) participants.forEach { winner ->
                            TournamentAction(
                                if (match.native) "RESOLVER: ${display(winner)}" else "VICTORIA: ${display(winner)}", color, {
                                    if (match.native) arbitration = match to winner
                                    else act { repository.result(match.id, winner) }
                                },
                            )
                        }
                        if (match.status == "reported" && !admin && match.reportedBy != user) {
                            TournamentAction("CONFIRMAR RESULTADO", color, {
                                act { repository.result(match.id, match.winner) }
                            })
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun TournamentAction(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    RoomAction(label, "tournament-$label", onClick, tone = color)
}
