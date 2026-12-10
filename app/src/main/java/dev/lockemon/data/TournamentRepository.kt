package dev.lockemon.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
internal data class Tournament(
    val id: String,
    val name: String,
    val format: String,
    val status: String,
    val winner: String = "",
)

@Serializable
internal data class TournamentEntry(val tournament: String, val user: String)

@Serializable
internal data class TournamentMatch(
    val id: String,
    val tournament: String,
    val round: Int,
    val status: String,
    val winner: String = "",
    @SerialName("player_a") val first: String = "",
    @SerialName("player_b") val second: String = "",
    @SerialName("reported_by") val reportedBy: String = "",
    val native: Boolean = false,
)

internal data class TournamentBoard(
    val tournaments: List<Tournament>,
    val entries: List<TournamentEntry>,
    val matches: List<TournamentMatch>,
)

internal class TournamentRepository(private val pb: PocketBaseClient) {
    private val json = Json { ignoreUnknownKeys = true }
    suspend fun board(room: String): TournamentBoard {
        require(room.matches(Regex("[a-z0-9]{15}")))
        val filter = "room = '$room'"
        return TournamentBoard(
            pb.list("tournaments", filter, Tournament.serializer(), sort = "-created"),
            pb.list("tournament_entries", filter, TournamentEntry.serializer()),
            pb.list("tournament_matches", filter, TournamentMatch.serializer(), sort = "round,slot"),
        )
    }

    suspend fun create(room: String, name: String, format: String) = action("", buildJsonObject {
        put("room", room)
        put("name", name)
        put("format", format)
    })

    suspend fun entry(id: String, active: Boolean) = action("/$id/entry", buildJsonObject { put("active", active) })
    suspend fun draw(id: String) = action("/$id/draw")
    suspend fun result(id: String, winner: String, overrideBattle: Boolean = false) =
        action("/matches/$id/result", buildJsonObject {
            put("winner", winner)
            put("override", overrideBattle)
        })

    suspend fun battle(id: String, team: String? = null, choice: String? = null, turn: Int = 0, rematch: Int = 0): TournamentBattle {
        val result = pb.post("/api/lockemon/tournaments/matches/$id/battle", buildJsonObject {
            team?.let { put("team", it) }
            choice?.let { put("choice", it); put("turn", turn); put("rematch", rematch) }
        })
        return json.decodeFromJsonElement(TournamentBattle.serializer(), result)
    }

    private suspend fun action(path: String, body: JsonObject = buildJsonObject {}) {
        pb.post("/api/lockemon/tournaments$path", body)
    }
}

@Serializable
internal data class BattleMove(val move: String, val disabled: Boolean = false)

@Serializable
internal data class ActiveBattlePokemon(val moves: List<BattleMove> = emptyList(), val trapped: Boolean = false)

@Serializable
internal data class BattlePokemon(val ident: String, val condition: String, val active: Boolean)

@Serializable
internal data class BattleSide(val pokemon: List<BattlePokemon> = emptyList())

@Serializable
internal data class BattleRequest(
    val wait: Boolean = false,
    val active: List<ActiveBattlePokemon> = emptyList(),
    val forceSwitch: List<Boolean> = emptyList(),
    val side: BattleSide? = null,
)

@Serializable
internal data class BattleSprite(val number: Int, val name: String, val shiny: Boolean)

@Serializable
internal data class TournamentBattle(
    val ready: List<Boolean>,
    val turn: Int,
    val rematch: Int,
    val revision: Int = 0,
    val waiting: Boolean,
    val request: BattleRequest? = null,
    val history: List<String>,
    val active: List<BattleSprite> = emptyList(),
    val winner: String = "",
)
