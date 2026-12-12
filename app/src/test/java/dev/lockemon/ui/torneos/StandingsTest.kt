package dev.lockemon.ui.torneos

import dev.lockemon.data.*
import kotlin.test.assertEquals
import org.junit.Test

class StandingsTest {
    @Test fun rankingsIgnoreByesAndUnconfirmedResultsAndPrioritizeTitles() {
        val games = listOf(
            TournamentMatch("1", "cup", 1, "confirmed", "a", "a", ""),
            TournamentMatch("2", "cup", 1, "confirmed", "b", "b", "c"),
            TournamentMatch("3", "cup", 2, "confirmed", "a", "b", "a"),
            TournamentMatch("4", "second", 1, "reported", "c", "a", "c"),
            TournamentMatch("5", "second", 1, "confirmed", "b", "b", "d"),
        )
        val board = TournamentBoard(listOf(Tournament("cup","Liga","libre","finished","a"),
            Tournament("second","Copa","libre","playing")), emptyList(), games)
        assertEquals(listOf(Standing("a",1,1,0), Standing("b",0,2,1), Standing("c",0,0,1),
            Standing("d",0,0,1)), board.standings())
    }
}
