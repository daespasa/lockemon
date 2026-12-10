package dev.lockemon.ui.torneos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.lockemon.data.PocketBaseException
import dev.lockemon.data.TournamentBattle
import dev.lockemon.data.TournamentRepository
import dev.lockemon.ui.gba.RoomAction
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.TabCard
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.theme.PokemonSprite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun TournamentBattleWindow(
    match: String,
    team: String?,
    repository: TournamentRepository,
    playerIndex: Int = -1,
    onClose: () -> Unit,
) {
    var state by remember(match) { mutableStateOf<TournamentBattle?>(null) }
    var busy by remember(match) { mutableStateOf(false) }
    var error by remember(match) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val color = Section.TORNEOS.color
    fun action(label: String, op: suspend () -> TournamentBattle) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                state = op()
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = (e as? PocketBaseException)?.serverMessage ?: e.localizedMessage ?: "No se pudo enviar $label"
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(match, repository) {
        while (true) {
            if (!busy) {
                try {
                    val updated = repository.battle(match)
                    if (!busy && updated.revision >= (state?.revision ?: 0)) state = updated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = (e as? PocketBaseException)?.serverMessage ?: e.localizedMessage ?: "No se pudo cargar el combate"
                }
            }
            delay(1_750)
        }
    }
    val value = state
    val request = value?.request
    TabCard("COMBATE GEN 3", color, Modifier.fillMaxWidth()) {
        Column(
            Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (value?.active?.isNotEmpty() == true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    value.active.forEach { pokemon ->
                        Column {
                            PokemonSprite(pokemon.number, shiny = pokemon.shiny, sizeDp = 48)
                            Text(pokemon.name, style = gbaText())
                        }
                    }
                }
            }
            if (value == null) Text("Cargando combate…", style = gbaText())
            error?.let { Text(it, style = gbaText()) }
            if (value != null && value.winner.isNotEmpty()) Text("Combate terminado", style = gbaText())
            else if (value != null && !value.ready.all { it }) {
                Text("Equipos listos: ${value.ready.count { it }} de 2", style = gbaText())
                when (value.ready.getOrNull(playerIndex)) {
                    true -> Text("Esperando al rival…", style = gbaText())
                    false -> if (!team.isNullOrBlank()) {
                        RoomAction("ENVIAR MI EQUIPO", "battle-team",
                            { action("el equipo") { repository.battle(match, team = team) } }, tone = color, enabled = !busy)
                    }
                    null -> Unit
                }
            } else if (value?.waiting == true || request?.wait == true) {
                Text("Esperando al rival…", style = gbaText())
            }
            if (value != null && value.winner.isEmpty() && !value.waiting && request != null && !request.wait) {
                fun choose(choice: String) = action("la acción") {
                    repository.battle(match, choice = choice, turn = value.turn, rematch = value.rematch)
                }
                val active = request.active.firstOrNull()
                active?.moves?.forEachIndexed { index, move ->
                    RoomAction(move.move, "battle-move-$index", { choose("move ${index + 1}") },
                        tone = color, enabled = !busy && !move.disabled)
                }
                if (active?.trapped != true) request.side?.pokemon?.forEachIndexed { index, pokemon ->
                    if (!pokemon.active && !pokemon.condition.endsWith("fnt")) {
                        RoomAction("CAMBIAR A ${pokemon.ident.substringAfter(": ")}", "battle-switch-$index",
                            { choose("switch ${index + 1}") }, tone = color, enabled = !busy)
                    }
                }
            }
            value?.history.orEmpty().mapNotNull(::battleLine).takeLast(10).forEach {
                Text(it, style = gbaText())
            }
        }
        RoomAction("CERRAR", "battle-close", onClose, tone = color)
    }
}

private fun battleLine(line: String): String? {
    val fields = line.split('|')
    val pokemon = fields.getOrNull(2)?.substringAfter(": ").orEmpty()
    val detail = fields.getOrNull(3).orEmpty()
    return when (fields.getOrNull(1)) {
        "move" -> "$pokemon usó $detail."
        "switch" -> "$pokemon entró al combate."
        "faint" -> "$pokemon se debilitó."
        "turn" -> "Turno $pokemon"
        "-damage", "-heal" -> "$pokemon · PS ${detail.substringBefore(' ')}"
        else -> null
    }
}
