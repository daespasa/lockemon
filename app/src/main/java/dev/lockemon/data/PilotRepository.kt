package dev.lockemon.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class RouletteSpin(
    val id: String,
    val badge: Int,
    val options: List<RouletteSlot>,
    val result: RouletteResult? = null,
)

@Serializable
data class RouletteResult(
    val prize: String,
    val index: Int,
    val op: JsonObject? = null,
    val emptyBag: Boolean = false,
)

@Serializable
data class TrainerHistory(
    val room: String,
    val name: String,
    val place: Int,
    val winner: Boolean,
    val badges: Int,
    val deaths: Int,
    val captures: Int,
    val usage: Map<Int, Int> = emptyMap(),
    val moveUsage: Map<Int, Int> = emptyMap(),
    val team: List<Int> = emptyList(),
    val preset: String = "",
    val finished: String,
    val bestStreak: Int = 0,
)

@Serializable
data class TrainerProfile(
    val name: String,
    val avatar: String,
    val banner: String,
    val title: String,
    val points: Int,
    val badges: Int,
    val deaths: Int,
    val won: Int,
    val captureSpecies: Map<Int, Int>,
    val history: List<TrainerHistory>,
    val fullBox: Boolean,
)

class PilotRepository(private val pb: PocketBaseClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun spin(id: String): RouletteResult = json.decodeFromJsonElement(RouletteResult.serializer(),
        pb.post("/api/lockemon/roulette/${record(id)}/spin", JsonObject(emptyMap())))

    suspend fun trainer(id: String): TrainerProfile = json.decodeFromJsonElement(TrainerProfile.serializer(),
        pb.get("/api/lockemon/trainers/${record(id)}"))

    suspend fun avatar(id: String): String {
        val user = pb.get("/api/collections/users/records/${record(id)}")
        return user["trainer_avatar"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: user["avatar"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "boy"
    }

    suspend fun customize(id: String, avatar: String, banner: String, title: String) {
        pb.patch("/api/collections/users/records/${record(id)}", buildJsonObject {
            put("trainer_avatar", avatar)
            put("trainer_banner", banner)
            put("trainer_title", title)
        })
    }

    private fun record(id: String) = id.also { require(it.matches(Regex("[a-zA-Z0-9]+"))) }
}
