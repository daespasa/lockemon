package dev.lockemon.data

import android.util.AtomicFile
import androidx.room.withTransaction
import dev.lockemon.game.restoreCloudSave
import dev.lockemon.game.ndsEdition

import dev.lockemon.gen3.SaveSummary
import dev.lockemon.gen3.GameVersion
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
data class RoomDto(
    val id: String,
    val name: String,
    @SerialName("rom_sha1") val romSha1: String = "",
    @SerialName("invite_code") val inviteCode: String = "",
    val owner: String = "",
    val admins: List<String> = emptyList(),
    @SerialName("graveyard_box") val graveyardBox: Int = 14,
    val rules: Rules? = null,
    /** `playing` o `finished`; vacío en salas anteriores al reglamento (en curso). */
    val status: String = "",
    val result: RoomResult? = null,
    @SerialName("group_lives") val groupLives: Int? = null,
    val mode: String = "",
    val emblem: String = "",
    val game: String = "emerald-es",
)

val RoomDto.access: RoomMode get() = RoomMode.from(mode)

val RoomDto.platform: Platform get() = Platform.forGame(game)

val RoomDto.gameVersion: GameVersion get() = GameVersion.fromGameCode(game) ?: GameVersion.EMERALD_ES

val RoomDto.finished: Boolean get() = status == "finished"

@Serializable
data class EventDto(
    val id: String,
    val room: String,
    val member: String,
    val kind: String,
    val payload: JsonObject,
    val created: String,
)

@Serializable
data class MemberView(
    val memberId: String,
    val name: String,
    val color: String,
    val isMe: Boolean,
    val badges: Int,
    val summary: SaveSummary?,
    val deadPids: List<Long>,
    /** Vidas que le quedan con vidas por jugador; null si el reglamento no las usa. */
    val lives: Int? = null,
    val eliminated: Boolean = false,
    val hallOfFame: Boolean = false,
    /** Recompensas sin aplicar a mi partida (solo se cuentan las mías). */
    val pendingEdits: Int = 0,
    val catchHistory: CatchHistory? = null,
    val userId: String = "",
    val pokedollars: Int = 0,
)

@Serializable
data class CatchHistory(val trainer: Long, val locations: List<Int>)

@Serializable
enum class ReactionKind(val wire: String, val symbol: String, val label: String) {
    @SerialName("f") RESPECT("f", "F", "Respeto"),
    @SerialName("cheer") CHEER("cheer", "★", "Ánimo"),
    @SerialName("fire") FIRE("fire", "🔥", "Fuego"),
    @SerialName("wow") WOW("wow", "!", "Sorpresa"),
}

@Serializable
data class EventReaction(val event: String, val user: String, val kind: ReactionKind)

@Serializable
data class RoomState(
    val room: RoomDto, val members: List<MemberView>, val events: List<EventDto>,
    val roulette: List<RouletteSpin> = emptyList(),
    val pendingRewards: List<RewardRecord> = emptyList(),
    val reactions: List<EventReaction>? = null,
)

@Serializable
private data class UserProfile(val name: String, val color: String = "")

@Serializable
private data class ExpandedUser(val user: UserProfile? = null)

@Serializable
private data class MemberRecord(
    val id: String,
    val user: String,
    val badges: Int = 0,
    @SerialName("dead_pids") val deadPids: List<Long>? = null,
    @SerialName("caught_locations") val catchHistory: CatchHistory? = null,
    val pokedollars: Int? = null,
    val lives: Int? = null,
    val eliminated: Boolean = false,
    @SerialName("hall_of_fame") val hallOfFame: Boolean = false,
    val expand: ExpandedUser? = null,
)

/** El resumen se descifra aparte por miembro: uno ilegible no debe tumbar la sala entera. */
@Serializable
private data class SnapshotRecord(val summary: JsonElement? = null)

class RoomRepository(private val pb: PocketBaseClient, private val db: LocalDb) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun create(setup: RoomSetup, romSha1: String, rules: RulesChoice, game: String = "emerald-es"): String {
        // Un servidor anterior solo conoce la ruta original y crearía una sala privada.
        val path = when {
            Platform.forGame(game) == Platform.NDS -> "/api/lockemon/rooms/nds"
            game != "emerald-es" -> "/api/lockemon/rooms/gen3"
            setup.mode == RoomMode.PRIVATE && setup.emblem == RoomEmblem.LEAF -> "/api/lockemon/rooms"
            else -> "/api/lockemon/rooms/create"
        }
        val result = pb.post(path, buildJsonObject {
            put("name", setup.name)
            put("mode", setup.mode.id)
            put("emblem", setup.emblem.id)
            put("rom_sha1", romSha1)
            if (game != "emerald-es") put("game", game)
            put("rules", rules.toJson())
        })
        return result.getValue("room").jsonPrimitive.content
    }

    suspend fun world(after: String? = null): WorldPage {
        val path = if (after == null) "/api/lockemon/world" else "/api/lockemon/world?after=${recordId(after)}"
        return json.decodeFromJsonElement(WorldPage.serializer(), pb.get(path))
    }

    suspend fun joinPublic(id: String): String =
        pb.post("/api/lockemon/world/${recordId(id)}/join", buildJsonObject { putJoinCapabilities() }).getValue("room").jsonPrimitive.content

    suspend fun changeIdentity(id: String, name: String, emblem: RoomEmblem) {
        pb.post("/api/lockemon/rooms/${recordId(id)}/identity", buildJsonObject {
            put("name", name)
            put("emblem", emblem.id)
        })
    }

    /** Solo el admin. El servidor aplica la nueva configuración a partir de ese momento. */
    suspend fun changeRules(roomId: String, rules: RulesChoice): Rules = json.decodeFromJsonElement(
        Rules.serializer(), pb.post("/api/lockemon/rooms/${recordId(roomId)}/rules", rules.toJson()).getValue("rules"),
    )

    /** Cierra el locke con la clasificación de ahora. Solo el admin. */
    suspend fun close(roomId: String) {
        pb.post("/api/lockemon/rooms/${recordId(roomId)}/close", buildJsonObject {})
    }

    suspend fun resetBaseline(roomId: String, memberId: String) {
        pb.post("/api/lockemon/rooms/${recordId(roomId)}/members/${recordId(memberId)}/reset-baseline", buildJsonObject {})
    }

    suspend fun setAdmin(roomId: String, memberId: String, admin: Boolean) {
        pb.post("/api/lockemon/rooms/${recordId(roomId)}/admins", buildJsonObject {
            put("member", recordId(memberId))
            put("admin", admin)
        })
    }

    suspend fun kick(roomId: String, memberId: String) {
        pb.post("/api/lockemon/rooms/${recordId(roomId)}/kick", buildJsonObject { put("member", recordId(memberId)) })
    }

    suspend fun leave(roomId: String, memberId: String) {
        val userId = requireNotNull(pb.session).userId
        db.refreshLock(pb.endpoint, userId, roomId).withLock {
            db.uploadLock(pb.endpoint, userId, memberId).withLock {
                pb.post("/api/lockemon/rooms/${recordId(roomId)}/leave", buildJsonObject {})
                db.withTransaction {
                    db.roomCache().remove(pb.endpoint, userId, roomId)
                    discardUploads(userId, memberId)
                }
            }
        }
    }

    internal suspend fun restore(room: RoomDto, memberId: String, file: AtomicFile) {
        val edition = ndsEdition(room.game)
        check(room.platform == Platform.GBA || edition != null) { "Este juego de Nintendo DS aún no admite restauración." }
        val userId = requireNotNull(pb.session).userId
        db.uploadLock(pb.endpoint, userId, memberId).withLock {
            val backup = pb.backup(recordId(room.id), room.platform) ?: error("No hay ningún guardado en la nube para esta sala.")
            check(pb.session?.userId == userId)
            withContext(Dispatchers.IO) { restoreCloudSave(file, backup, edition) }
            db.withTransaction { discardUploads(userId, memberId) }
        }
    }

    private suspend fun discardUploads(userId: String, memberId: String) {
        val queue = db.pendingSnapshots()
        queue.discard(pb.endpoint, userId, memberId)
        queue.clearConflict(pb.endpoint, userId, memberId)
    }

    suspend fun join(code: String): String {
        val result = pb.post("/api/lockemon/join", buildJsonObject {
            put("invite_code", code.trim().uppercase())
            putJoinCapabilities()
        })
        return result.getValue("room").jsonPrimitive.content
    }

    private fun JsonObjectBuilder.putJoinCapabilities() {
        put("gen3", true)
        put("nds", true)
        put("zxSources", true)
    }

    /** Última copia local de la sala (sin red); null si nunca se abrió o no se puede leer. */
    suspend fun setReaction(eventId: String, kind: ReactionKind, active: Boolean) {
        pb.post("/api/lockemon/events/${recordId(eventId)}/react", buildJsonObject {
            put("kind", kind.wire)
            put("active", active)
        })
    }

    suspend fun cached(roomId: String): RoomState? = withContext(Dispatchers.IO) {
        val userId = pb.session?.userId ?: return@withContext null
        db.roomCache().get(pb.endpoint, userId, roomId)?.let {
            runCatching { json.decodeFromString(RoomState.serializer(), it.stateJson) }.getOrNull()
        }
    }

    fun room(roomId: String): Flow<RoomState> = flow {
        val userId = requireNotNull(pb.session).userId
        val cache = db.roomCache()
        cache.get(pb.endpoint, userId, roomId)?.let { row ->
            // Una caché de una versión anterior de la app puede no deserializar: se descarta y se sigue con la red.
            runCatching { json.decodeFromString(RoomState.serializer(), row.stateJson) }
                .onSuccess { emit(it) }
                .onFailure { cache.remove(pb.endpoint, userId, roomId) }
        }

        // Cada conexión confirmada vuelve a consultar los cambios ocurridos durante la desconexión.
        val filter = "room = '${recordId(roomId)}'"
        val topics = listOf(
            "rooms/$roomId", roomTopic("members", filter), roomTopic("events", filter),
            roomTopic("snapshots", "member.$filter"), roomTopic("users", "members_via_user.room ?= '$roomId'"),
            roomTopic("pending_edits", filter), roomTopic("event_reactions", filter),
        )
        val backoff = Backoff()
        pb.subscribe(topics).map { Unit }.onStart { emit(Unit) }.conflate().map {
            db.refreshLock(pb.endpoint, userId, roomId).withLock {
                check(pb.session?.userId == userId)
                val state = fetch(roomId, userId)
                check(pb.session?.userId == userId)
                cache.put(CachedRoom(pb.endpoint, userId, roomId, json.encodeToString(RoomState.serializer(), state)))
                backoff.reset()
                state
            }
        }.retryWithBackoff(backoff).collect { emit(it) }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private suspend fun fetch(roomId: String, userId: String): RoomState {
        val roomFilter = "room = '${recordId(roomId)}'"
        val room = try {
            pb.list("rooms", "id = '$roomId'", RoomDto.serializer()).singleOrNull()
        } catch (e: PocketBaseException) {
            if (e.status in setOf(401, 403, 404)) db.roomCache().remove(pb.endpoint, userId, roomId)
            throw e
        }
        if (room == null) {
            db.roomCache().remove(pb.endpoint, userId, roomId)
            throw NoSuchElementException("La sala ya no está disponible")
        }
        val members = pb.list("members", roomFilter, MemberRecord.serializer(), sort = "id", expand = "user")
        val ownRecord = members.firstOrNull { it.user == userId }
        val pending = if (ownRecord == null) emptyList() else try {
            PendingEditsRepository(pb).records(ownRecord.id)
        } catch (_: java.io.IOException) { emptyList() }
        val views = members.map { member ->
            val summary = pb.list(
                "snapshots", "member = '${recordId(member.id)}'", SnapshotRecord.serializer(),
                sort = "-created,-id", limit = 1,
            ).firstOrNull()?.summary?.let { runCatching { json.decodeFromJsonElement(SaveSummary.serializer(), it) }.getOrNull() }
            val profile = member.expand?.user
            MemberView(member.id, profile?.name.orEmpty(), profile?.color.orEmpty(),
                member.user == userId, member.badges, summary, member.deadPids.orEmpty(),
                lives = member.lives, eliminated = member.eliminated, hallOfFame = member.hallOfFame,
                pendingEdits = if (member.user == userId) pending.size else 0,
                catchHistory = member.catchHistory, userId = member.user,
                pokedollars = member.pokedollars ?: 0)
        }
        val events = pb.list("events", roomFilter, EventDto.serializer(), sort = "-created,-id")
        val mine = ownRecord?.takeIf { it.pokedollars != null }
        val roulette = if (mine == null) emptyList() else pb.list("roulette_spins",
            "member = '${recordId(mine.id)}'", RouletteSpin.serializer(), sort = "badge")
        val reactions = try {
            pb.list("event_reactions", roomFilter, EventReaction.serializer(), sort = "id")
        } catch (e: PocketBaseException) {
            if (e.status != 404) throw e
            null // El Diario también puede abrir salas de servidores anteriores a m017.
        }
        return RoomState(if (room.graveyardBox == 0) room.copy(graveyardBox = 14) else room, views, events, roulette, pending, reactions)
    }

    private fun roomTopic(collection: String, filter: String): String {
        val options = buildJsonObject {
            put("query", buildJsonObject {
                put("filter", filter)
                put("fields", "id")
            })
        }
        return "$collection/*?options=" + URLEncoder.encode(options.toString(), "UTF-8")
    }

    private fun recordId(id: String): String {
        require(id.matches(Regex("[a-zA-Z0-9]+"))) { "Identificador de PocketBase inválido" }
        return id
    }
}
