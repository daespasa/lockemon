package dev.lockemon.ui.torneos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.lockemon.data.TournamentBoard
import dev.lockemon.ui.gba.*

internal data class Standing(val user: String, val titles: Int, val wins: Int, val losses: Int)

internal fun TournamentBoard.standings(): List<Standing> {
    val champions = tournaments.filter { it.status == "finished" && it.winner.isNotBlank() }
        .groupingBy { it.winner }.eachCount()
    val games = matches.filter {
        it.status == "confirmed" && it.first.isNotBlank() && it.second.isNotBlank() &&
            it.first != it.second && (it.winner == it.first || it.winner == it.second)
    }
    val wins = games.groupingBy { it.winner }.eachCount()
    val losses = games.groupingBy { if (it.winner == it.first) it.second else it.first }.eachCount()
    return (champions.keys + wins.keys + losses.keys).map {
        Standing(it, champions[it] ?: 0, wins[it] ?: 0, losses[it] ?: 0)
    }.sortedWith(compareByDescending<Standing> { it.titles }.thenByDescending { it.wins }.thenBy { it.losses }.thenBy { it.user })
}

@Composable
internal fun TournamentStandings(board: TournamentBoard, user: String, display: (String) -> String) {
    val rows = remember(board) { board.standings() }
    if (rows.isEmpty()) return
    var show by rememberSaveable { mutableStateOf(false) }
    RoomAction(if (show) "OCULTAR CLASIFICACIÓN" else "CLASIFICACIÓN", "standings", { show = !show },
        Modifier.fillMaxWidth(), detail = "Historial de esta sala")
    if (!show) return
    TabCard("CLASIFICACIÓN", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
        Text("Solo duelos confirmados con rival.", style = gbaText())
        var rank = 1
        rows.forEachIndexed { index, row ->
            val previous = rows.getOrNull(index - 1)
            if (previous == null || previous.copy(user = row.user) != row) rank = index + 1
            Column(Modifier.fillMaxWidth().background(when {
                rank == 1 -> Color(0xFFFFDB65)
                row.user == user -> Color(0xFFE6E9FA)
                else -> Color.White
            }).padding(6.dp)) {
                Text("$rank · ${display(row.user)}" + if (row.user == user) " (tú)" else "", style = gbaText())
                Text("Copas ${row.titles} · Ganados ${row.wins} · Perdidos ${row.losses}", style = gbaText())
            }
        }
    }
}
