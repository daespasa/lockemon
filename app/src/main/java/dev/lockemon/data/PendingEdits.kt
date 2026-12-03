package dev.lockemon.data

import dev.lockemon.gen3.SaveEdit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Una edición pendiente de la partida (`pending_edits`) ya traducida a operación del editor. */
data class PendingEdit(val id: String, val edit: SaveEdit)

@Serializable
data class RewardRecord(val id: String, val op: JsonObject? = null, val source: String = "")

class PendingEditsRepository(private val pb: PocketBaseClient) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Pendientes del miembro en orden de llegada. Una operación que esta versión no conoce se deja para otra. */
    suspend fun pending(memberId: String): List<PendingEdit> {
        return records(memberId)
            .mapNotNull { r -> r.op?.let { op -> runCatching {
                PendingEdit(r.id, json.decodeFromJsonElement(SaveEdit.serializer(), op))
            }.getOrNull() } }
    }

    suspend fun records(memberId: String): List<RewardRecord> {
        require(memberId.matches(Regex("[a-zA-Z0-9]+"))) { "Identificador de PocketBase inválido" }
        return pb.list("pending_edits", "member = '$memberId' && status = 'pending'", RewardRecord.serializer(), sort = "created,id")
    }

    /** Solo el admin de la sala (si no, el servidor responde 403). */
    suspend fun send(roomId: String, memberId: String, edit: SaveEdit) {
        require(roomId.matches(Regex("[a-zA-Z0-9]+")) && memberId.matches(Regex("[a-zA-Z0-9]+"))) { "Identificador de PocketBase inválido" }
        pb.post("/api/lockemon/rooms/$roomId/edits", buildJsonObject {
            put("member", memberId)
            put("op", json.encodeToJsonElement(SaveEdit.serializer(), edit))
        })
    }

    suspend fun ack(id: String, applied: Boolean, reason: String? = null) {
        require(id.matches(Regex("[a-zA-Z0-9]+"))) { "Identificador de PocketBase inválido" }
        pb.post("/api/lockemon/edits/$id/ack", buildJsonObject {
            put("status", if (applied) "applied" else "failed")
            reason?.let { put("reason", it) }
        })
    }
}
