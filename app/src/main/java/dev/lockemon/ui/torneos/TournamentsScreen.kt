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

internal fun tournamentLoadError(error: Exception): String = when (error) {
    is PocketBaseException -> error.serverMessage ?: "El servidor rechazó la consulta (HTTP ${error.status})."
    is java.io.IOException -> "Sin conexión al torneo. Reintentando…"
    else -> "No se pudo leer el cuadro del torneo."
}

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
    var creating by remember(room) { mutableStateOf(false) }
    var revision by remember(room) { mutableIntStateOf(0) }
    var loadError by remember(room) { mutableStateOf<String?>(null) }
    fun act(operation: suspend () -> Unit) {
        if (busy) return
        revision++
        busy = true
        scope.launch {
            try {
                operation()
                board = repository.board(room)
                loadError = null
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
                val before = revision
                try {
                    val updated = repository.board(room)
                    if (!busy && before == revision) {
                        board = updated
                        loadError = null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!busy && before == revision) loadError = tournamentLoadError(e)
                }
            }
            delay(3_000)
        }
    }
    fun display(id: String) = if (id.isBlank()) "Por determinar" else
        state.members.firstOrNull { it.userId == id }?.name ?: "Antiguo miembro"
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
        loadError?.let { Text(it, style = gbaText()) }
        val current = board
        if (current == null && loadError == null) Text("Cargando torneos…", style = gbaText())
        if (current?.tournaments?.isEmpty() == true) {
            TabCard("PISTA LIBRE", color, Modifier.fillMaxWidth()) {
                Text(if (admin) "Crea un torneo e invita a tu sala." else "Cuando se abra la inscripción podrás apuntarte aquí.", style = gbaText())
            }
        }
        if (current != null) {
            val matches = current.matches.groupBy { it.tournament }
            val entrants = current.entries.groupBy({ it.tournament }, { it.user })
            TournamentStandings(current, user, ::display)
            current.tournaments.sortedBy { cup ->
                when {
                    matches[cup.id].orEmpty().any { it.upNext(user) } -> 0
                    cup.status == "finished" -> 2
                    else -> 1
                }
            }.forEach { cup ->
                key(cup.id) {
                    TournamentCard(cup, entrants[cup.id].orEmpty(), matches[cup.id].orEmpty(), user, admin, busy,
                        ::display, { join -> act { repository.entry(cup.id, join) } }, { act { repository.draw(cup.id) } },
                        { playing = it }, { match, winner ->
                            if (match.native) arbitration = match to winner
                            else act { repository.result(match.id, winner) }
                        })
                }
            }
        }
        if (onCopyTeam != null) TournamentAction("COPIAR EQUIPO SHOWDOWN", color, onCopyTeam)
        if (admin && !creating) TournamentAction("NUEVO TORNEO", color) { creating = true }
        if (admin && creating) TabCard("NUEVO TORNEO", color, Modifier.fillMaxWidth()) {
            GbaTextField(value = name, onValueChange = { name = it.take(80) }, placeholder = "Nombre", contentDescription = "Nombre del torneo")
            RoomAction(formats.getValue(format), "format", {
                val choices = formats.keys.toList()
                format = choices[(choices.indexOf(format) + 1) % choices.size]
            }, Modifier.fillMaxWidth(), detail = "Pulsa para cambiar las reglas")
            RoomAction("CREAR TORNEO", "create", {
                act {
                    repository.create(room, name.trim(), format)
                    name = ""
                    creating = false
                }
            }, Modifier.fillMaxWidth(), tone = color, enabled = !busy && name.isNotBlank())
            RoomAction("CANCELAR", "cancel", { creating = false }, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
}

@Composable
private fun TournamentAction(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    RoomAction(label, "tournament-$label", onClick, Modifier.fillMaxWidth(), tone = color)
}
