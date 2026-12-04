package dev.lockemon.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class EconomyStatus(
    val day: String,
    val missions: List<EconomyMission>,
    val dailyReady: Boolean,
    val dailyClaimed: Boolean,
    val scratchClaimed: Boolean,
    val gachaClaimed: Boolean,
    val shopRotation: ShopRotation? = null,
)

@Serializable
data class ShopRotation(val endsInMs: Long, val offers: List<ShopOffer>)

@Serializable
data class ShopOffer(val id: String, val item: Int, val regularPrice: Int, val price: Int, val purchased: Boolean)

@Serializable
data class EconomyMission(val id: String, val badges: Int, val coins: Int, val ready: Boolean, val claimed: Boolean)

@Serializable
data class EconomyResult(
    val action: String,
    val coins: Int,
    val price: Int,
    val item: String,
    val nonce: String = "",
    val op: JsonObject? = null,
)

class EconomyRepository(private val pb: PocketBaseClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun status(room: String): EconomyStatus =
        json.decodeFromJsonElement(EconomyStatus.serializer(), pb.get(path(room)))

    suspend fun claim(room: String, action: String, item: String, nonce: String): EconomyResult =
        json.decodeFromJsonElement(EconomyResult.serializer(), pb.post(path(room), buildJsonObject {
            put("action", action)
            if (item.isNotEmpty()) put("item", item)
            if (nonce.isNotEmpty()) put("nonce", nonce)
        }))

    private fun path(room: String): String {
        require(room.matches(Regex("[a-zA-Z0-9]+")))
        return "/api/lockemon/rooms/$room/economy"
    }
}
