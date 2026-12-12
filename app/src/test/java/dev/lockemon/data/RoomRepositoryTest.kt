package dev.lockemon.data

import androidx.room.Room
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.SaveSummary
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class RoomRepositoryTest {
    private val roomId = "room00000000001"
    private val userId = "user00000000001"
    private val memberId = "member000000001"
    private val eventId = "event0000000001"
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val stream = ByteChannel(autoFlush = true)
    private val eventFetches = AtomicInteger()
    private val afterHandshakeRefresh = CompletableDeferred<Unit>()
    private val eventTopic = CompletableDeferred<String>()
    private val eventVisible = AtomicBoolean(false)
    private var backupBytes = ByteArray(0)
    private var createPath: String? = null
    private var createBody: String? = null
    private var joinBody: String? = null
    private var memberRecords = emptyList<String>()
    private var pendingRecords = emptyList<String>()
    private var pendingMissing = false
    private var snapshotRecords: (filter: String) -> List<String> = { emptyList() }
    private lateinit var db: LocalDb
    private lateinit var pb: PocketBaseClient
    private lateinit var repository: RoomRepository

    private val eventRecord
        get() = """{"id":"$eventId","collectionName":"events","room":"$roomId","member":"$memberId","kind":"joined","payload":{},"created":"2026-12-01 10:00:00.000Z"}"""

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LocalDb::class.java)
            .allowMainThreadQueries()
            .build()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/auth-with-password") ->
                    respond("""{"token":"test-token","record":{"id":"$userId","name":"Rojo","color":"#3E7A34"}}""", headers = jsonHeaders)
                path.startsWith("/api/lockemon/rooms/") && request.method == HttpMethod.Post -> {
                    createPath = path
                    createBody = request.body.toByteArray().decodeToString()
                    respond("""{"room":"$roomId","member":"$memberId"}""", headers = jsonHeaders)
                }
                path in setOf("/api/lockemon/join", "/api/lockemon/world/$roomId/join") -> {
                    assertEquals(HttpMethod.Post, request.method)
                    joinBody = request.body.toByteArray().decodeToString()
                    respond("""{"room":"$roomId","member":"$memberId"}""", headers = jsonHeaders)
                }
                path == "/api/lockemon/rooms/$roomId/backup" ->
                    respond(backupBytes, headers = headersOf("X-Lockemon-Save-Index", "1"))
                path == "/api/realtime" && request.method == HttpMethod.Get ->
                    respond(stream, headers = headersOf(HttpHeaders.ContentType, "text/event-stream"))
                path == "/api/realtime" && request.method == HttpMethod.Post -> {
                    val body = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                    assertEquals("client1", body.getValue("clientId").jsonPrimitive.content)
                    val topics = body.getValue("subscriptions").jsonArray.map { it.jsonPrimitive.content }
                    eventTopic.complete(topics.single { it.substringBefore('?') == "events/*" })
                    respond("", HttpStatusCode.NoContent)
                }
                path == "/api/collections/event_reactions/records" ->
                    respond("""{"message":"Missing collection"}""", HttpStatusCode.NotFound, jsonHeaders)
                pendingMissing && path == "/api/collections/pending_edits/records" ->
                    respond("""{"message":"Missing collection"}""", HttpStatusCode.NotFound, jsonHeaders)
                else -> {
                    assertEquals(HttpMethod.Get, request.method)
                    val records = when (path) {
                        "/api/collections/rooms/records" -> listOf(
                            """{"id":"$roomId","name":"Sala remota","game":"emerald-es","owner":"$userId","admins":["$userId"],"rom_sha1":"${"a".repeat(40)}","graveyard_box":14,"invite_code":"ABC123"}"""
                        )
                        "/api/collections/events/records" -> {
                            val items = if (eventVisible.get()) listOf(eventRecord) else emptyList()
                            if (eventFetches.incrementAndGet() == 2) afterHandshakeRefresh.complete(Unit)
                            items
                        }
                        "/api/collections/members/records" -> memberRecords
                        "/api/collections/snapshots/records" -> snapshotRecords(request.url.parameters["filter"].orEmpty())
                        "/api/collections/pending_edits/records" -> pendingRecords
                        else -> error("Petición inesperada: $path")
                    }
                    val page = """{"items":[${records.joinToString()}],"page":1,"perPage":100,"totalPages":1,"totalItems":${records.size}}"""
                    respond(page, headers = jsonHeaders)
                }
            }
        }
        pb = PocketBaseClient("https://lockemon.test", engine)
        pb.authWithPassword("rojo@example.test", "password")
        repository = RoomRepository(pb, db)
    }

    @After
    fun tearDown() {
        pb.close()
        db.close()
    }

    @Test
    fun roomEmitsCachedThenRemote() = runBlocking {
        val cached = RoomState(RoomDto(id = roomId, name = "Sala guardada"), emptyList(), emptyList())
        db.roomCache().put(CachedRoom(pb.endpoint, userId, roomId, Json.encodeToString(cached)))
        val states = withTimeout(60_000) { repository.room(roomId).take(2).toList() }
        assertEquals(listOf("Sala guardada", "Sala remota"), states.map { it.room.name })
    }

    @Test
    fun realtimeEventAppendsToEvents() = runBlocking {
        val states = withTimeoutOrNull(60_000) {
            val firstState = CompletableDeferred<Unit>()
            launch {
                firstState.await()
                stream.writeStringUtf8("event: PB_CONNECT\ndata: {\"clientId\":\"client1\"}\n\n")
                val topic = eventTopic.await()
                afterHandshakeRefresh.await()
                eventVisible.set(true)
                stream.writeStringUtf8("event: $topic\ndata: {\"action\":\"create\",\"record\":$eventRecord}\n\n")
            }
            repository.room(roomId).onEach { firstState.complete(Unit) }.take(2).toList()
        }
        checkNotNull(states) { "Sin actualización SSE: suscripción=${eventTopic.isCompleted}, lecturas=${eventFetches.get()}, evento publicado=${eventVisible.get()}" }
        assertEquals(emptyList<String>(), states.first().events.map { it.id })
        assertEquals(listOf(eventId), states.last().events.map { it.id })
    }

    @Test
    fun joinsAdvertisePlatformsAndZxSources() = runBlocking {
        assertEquals(roomId, repository.join("ABC123"))
        assertEquals(buildJsonObject {
            put("invite_code", "ABC123")
            put("gen3", true)
            put("nds", true)
            put("zxSources", true)
        }, Json.parseToJsonElement(checkNotNull(joinBody)))
        assertEquals(roomId, repository.joinPublic(roomId))
        assertEquals(buildJsonObject {
            put("gen3", true)
            put("nds", true)
            put("zxSources", true)
        }, Json.parseToJsonElement(checkNotNull(joinBody)))
    }

    @Test
    fun createsEnglishGen5RoomsOnNdsRoute() = runBlocking {
        val setup = RoomSetup("Teselia", RoomMode.PRIVATE, RoomEmblem.LEAF)
        for (game in listOf("IREO", "IRBO")) {
            assertEquals(Platform.NDS, RoomDto(roomId, setup.name, game = game).platform)
            assertEquals(roomId, repository.create(setup, "a".repeat(40), RulesChoice(RulesPreset.CLASICO), game))
            assertEquals("/api/lockemon/rooms/nds", createPath)
            assertEquals(game, Json.parseToJsonElement(checkNotNull(createBody)).jsonObject
                .getValue("game").jsonPrimitive.content)
        }
        assertEquals(roomId, repository.create(setup, "a".repeat(40), RulesChoice(RulesPreset.CLASICO), "BPEE"))
        assertEquals("/api/lockemon/rooms/gen3", createPath)
    }

    @Test
    fun backupUsesPlatformSizeBounds() = runBlocking {
        val ds = RoomDto(roomId, "HeartGold", game = "IPKS").platform
        val gba = RoomDto(roomId, "Esmeralda").platform

        backupBytes = ByteArray(262_144)
        assertArrayEquals(backupBytes, pb.backup(roomId, gba)?.bytes)
        assertTrue(runCatching { pb.backup(roomId, ds) }.exceptionOrNull() is IOException)
        backupBytes = ByteArray(524_288) { it.toByte() }
        assertArrayEquals(backupBytes, pb.backup(roomId, ds)?.bytes)
        assertTrue(runCatching { pb.backup(roomId, gba) }.exceptionOrNull() is IOException)
        backupBytes = ByteArray(1_048_576) { it.toByte() }
        assertArrayEquals(backupBytes, pb.backup(roomId, ds)?.bytes)
        backupBytes = ByteArray(1_048_577)
        assertTrue(runCatching { pb.backup(roomId, ds) }.exceptionOrNull() is IOException)
    }

    @Test
    fun undecodableCacheIsDroppedAndRemoteStillEmitted() = runBlocking {
        db.roomCache().put(CachedRoom(pb.endpoint, userId, roomId, """{"room":{"id":1}}"""))
        val first = withTimeout(60_000) { repository.room(roomId).take(1).toList() }
        assertEquals(listOf("Sala remota"), first.map { it.room.name })
        // La fila corrupta se sustituyó por el estado remoto válido.
        val row = checkNotNull(db.roomCache().get(pb.endpoint, userId, roomId))
        assertEquals("Sala remota", Json.decodeFromString(RoomState.serializer(), row.stateJson).room.name)
    }

    @Test
    fun malformedSummaryOnlyBlanksThatMember() = runBlocking {
        val good = SaveSummary(GameVersion.EMERALD_ES, "Rojo", 1, 2, 0, 0, 3, 0, 0, 0,
            emptyList(), emptyList(), emptyList(), 0, emptyMap(), 5)
        memberRecords = listOf(
            """{"id":"memberbad000001","user":"other0000000001","badges":1}""",
            """{"id":"$memberId","user":"$userId","badges":3}""",
        )
        snapshotRecords = { filter ->
            if ("memberbad000001" in filter) listOf("""{"summary":{"party":"roto"}}""")
            else listOf("""{"summary":${Json.encodeToString(SaveSummary.serializer(), good)}}""")
        }
        val state = withTimeout(60_000) { repository.room(roomId).take(1).toList() }.single()
        assertEquals(listOf(null, good), state.members.map { it.summary })
    }

    @Test
    fun membersCarryLivesEliminationAndHallOfFame() = runBlocking {
        memberRecords = listOf(
            """{"id":"memberbad000001","user":"other0000000001","badges":1,"lives":0,"eliminated":true}""",
            """{"id":"$memberId","user":"$userId","badges":8,"lives":2,"hall_of_fame":true}""",
        )
        val state = withTimeout(60_000) { repository.room(roomId).take(1).toList() }.single()
        assertEquals(listOf(0 to true, 2 to false), state.members.map { it.lives to it.eliminated })
        assertEquals(listOf(false, true), state.members.map { it.hallOfFame })
    }

    @Test
    fun pendingEditsCountedOnlyForMe() = runBlocking {
        memberRecords = listOf(
            """{"id":"memberbad000001","user":"other0000000001","badges":1}""",
            """{"id":"$memberId","user":"$userId","badges":3}""",
        )
        pendingRecords = listOf("""{"id":"e1"}""", """{"id":"e2"}""")
        val state = withTimeout(60_000) { repository.room(roomId).take(1).toList() }.single()
        assertEquals(listOf(0, 2), state.members.map { it.pendingEdits })
    }

    @Test
    fun roomOpensWhenServerHasNoPendingEdits() = runBlocking {
        memberRecords = listOf("""{"id":"$memberId","user":"$userId","badges":3}""")
        pendingMissing = true
        val state = withTimeout(60_000) { repository.room(roomId).take(1).toList() }.single()
        assertEquals(listOf(0), state.members.map { it.pendingEdits })
    }
}
