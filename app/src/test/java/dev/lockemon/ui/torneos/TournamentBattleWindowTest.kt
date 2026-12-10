package dev.lockemon.ui.torneos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.lockemon.data.PocketBaseClient
import dev.lockemon.data.TournamentRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class TournamentBattleWindowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun onlyOffersTeamSubmissionWhenThisPlayerHasNotSentOne() {
        val response = """{"ready":[true,false],"turn":0,"rematch":0,"waiting":false,"history":[]}"""
        PocketBaseClient("https://fixture.invalid", MockEngine {
            respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }).use { pb ->
            val repository = TournamentRepository(pb)
            val playerIndex = androidx.compose.runtime.mutableIntStateOf(0)
            compose.setContent { TournamentBattleWindow("match", "Pikachu", repository, playerIndex.intValue) {} }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Esperando al rival…").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("battle-team").assertDoesNotExist()
            compose.runOnIdle { playerIndex.intValue = 1 }
            compose.onNodeWithTag("battle-team").assertIsDisplayed()
        }
    }

    @Test
    fun submitsTheCurrentTurnAndDisplaysTheEngineResult() {
        val played = AtomicBoolean()
        val headers = headersOf(HttpHeaders.ContentType, "application/json")
        val response = """{"ready":[true,true],"turn":7,"rematch":2,"waiting":false,"history":[],
            "request":{"active":[{"moves":[{"move":"Thunderbolt"}]}]}}"""
        val completed = """{"ready":[true,true],"turn":8,"rematch":2,"waiting":false,
            "history":["|move|p1a: Zapdos|Thunderbolt|p2a: Squirtle"],"winner":"user1"}"""
        PocketBaseClient("https://fixture.invalid", MockEngine { request ->
            val body = (request.body as TextContent).text
            if (body.contains("choice")) {
                assertTrue(body.contains("\"choice\":\"move 1\""))
                assertTrue(body.contains("\"turn\":7"))
                assertTrue(body.contains("\"rematch\":2"))
                played.set(true)
            }
            respond(if (played.get()) completed else response, headers = headers)
        }).use { pb ->
            val repository = TournamentRepository(pb)
            compose.setContent { TournamentBattleWindow("match", null, repository) {} }
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("battle-move-0").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("battle-move-0").performClick()
            compose.waitUntil(5_000) {
                played.get() && compose.onAllNodesWithText("Combate terminado").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Combate terminado").assertIsDisplayed()
            compose.onNodeWithText("Zapdos usó Thunderbolt.").assertIsDisplayed()
        }
    }
}
