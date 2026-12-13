package dev.lockemon.ui.torneos

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.Tournament
import dev.lockemon.data.TournamentMatch
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TournamentCardTest {
    @get:Rule val compose = createComposeRule()
    @Test fun tournamentRequiresReviewBeforeCreation() {
        var calls = 0
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TournamentSetup("Liga", {}, "libre", {}, false, {}) { calls++ }
            }
        }
        compose.onNodeWithTag("create").assertDoesNotExist()
        compose.onNodeWithTag("review-cup").performScrollTo().performClick()
        compose.onNodeWithTag("cancel").performScrollTo().performClick()
        assertEquals(0, calls)
        compose.onNodeWithTag("review-cup").performScrollTo().performClick()
        compose.onNodeWithTag("create").performScrollTo().performClick()
        assertEquals(1, calls)
    }
    private val pending = TournamentMatch("m", "cup", 1, "pending", first = "Ana", second = "Luis")
    private var decision = ""
    private fun show(matches: List<TournamentMatch>, admin: Boolean = false, user: String = "Ana") {
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TournamentCard(Tournament("cup", "Liga", "libre", "playing"),
                    listOf("Ana", "Luis", "Leo"), matches, user, admin, false, { it }, {}, {},
                    { decision = it.id }, { _, winner -> decision = winner })
            }
        }
    }

    @Test fun serverRejectionsAreNotReportedAsNetworkFailures() {
        val denial = dev.lockemon.data.PocketBaseException(403, "Sin acceso a la sala")
        assertEquals("Sin acceso a la sala", tournamentLoadError(denial))
        assertEquals("Sin conexión al torneo. Reintentando…", tournamentLoadError(java.io.IOException()))
    }

    @Test fun onlyPlayableMatchesHaveActionsAndTheNextRoundIsReachable() {
        show(listOf(pending.copy(id = "bye", status = "confirmed", first = "Leo", second = "", winner = "Leo"),
            pending, pending.copy(id = "final", round = 2, first = "Leo", second = "")))
        compose.onNodeWithTag("fight-bye").assertDoesNotExist()
        compose.onNodeWithText("COMBATIR").performClick()
        assertEquals("m", decision)
        compose.onNodeWithTag("next-cup").performClick()
        compose.onNodeWithText("FINAL").assertExists()
        compose.onNodeWithTag("fight-final").assertDoesNotExist()
        compose.onNodeWithTag("previous-cup").performClick()
        compose.onNodeWithText("COMBATIR").assertExists()
    }

    @Test fun aProposalIsNotDisplayedAsAWin() {
        show(listOf(pending.copy(status = "reported", reportedBy = "Luis", winner = "Ana")))
        compose.onNodeWithText("GANÓ").assertDoesNotExist()
        compose.onNodeWithTag("confirm-m").performScrollTo().performClick()
        assertEquals("Ana", decision)
    }

    @Test fun onlyAdminsCanResolveNativeMatches() {
        show(listOf(pending.copy(native = true)), admin = true)
        compose.onNodeWithText("ARBITRAR").performScrollTo().performClick()
        compose.onNodeWithTag("win-m-1").performScrollTo().performClick()
        assertEquals("Luis", decision)
    }

    @Test fun spectatorsCanWatchButCannotResolve() {
        show(listOf(pending.copy(native = true)), user = "Leo")
        compose.onNodeWithTag("score-m").assertDoesNotExist()
        compose.onNodeWithText("VER COMBATE").performClick()
        assertEquals("m", decision)
    }
}
