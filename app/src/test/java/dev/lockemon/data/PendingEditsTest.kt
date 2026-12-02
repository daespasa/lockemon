package dev.lockemon.data

import dev.lockemon.gen3.SaveEdit
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class PendingEditsTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private var ackBody: String? = null
    private var filter: String? = null

    private fun repository() = runBlocking {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/auth-with-password") ->
                    respond("""{"token":"t","record":{"id":"user00000000001"}}""", headers = json)
                path == "/api/collections/pending_edits/records" -> {
                    filter = request.url.parameters["filter"]
                    respond("""{"items":[
                        {"id":"e1","op":{"op":"give_item","item":68,"qty":2}},
                        {"id":"e2","op":{"op":"teleport"}},
                        {"id":"e3","op":{"op":"give_egg","species":280}}],"page":1,"perPage":100,"totalPages":1,"totalItems":3}""", headers = json)
                }
                path == "/api/lockemon/rooms/room00000000001/edits" -> {
                    ackBody = request.body.toByteArray().decodeToString()
                    respond("""{"id":"e9"}""", headers = json)
                }
                path == "/api/lockemon/edits/e1/ack" -> {
                    ackBody = request.body.toByteArray().decodeToString()
                    respond("""{"ok":true}""", headers = json)
                }
                else -> error("Petición inesperada: $path")
            }
        }
        val pb = PocketBaseClient("https://lockemon.test", engine)
        pb.authWithPassword("a@b.test", "password")
        PendingEditsRepository(pb)
    }

    @Test
    fun parsesOpsAndSkipsUnknown() = runBlocking {
        val edits = repository().pending("member000000001")
        assertEquals(listOf(PendingEdit("e1", SaveEdit.GiveItem(68, 2)), PendingEdit("e3", SaveEdit.GiveEgg(280))), edits)
        assertEquals("member = 'member000000001' && status = 'pending'", filter)
    }

    @Test
    fun ackPostsStatus() = runBlocking {
        repository().ack("e1", applied = false, reason = "boxes_full")
        assertEquals(buildJsonObject { put("status", "failed"); put("reason", "boxes_full") }, Json.parseToJsonElement(ackBody!!))
    }

    @Test
    fun sendEditPostsMemberAndOp() = runBlocking {
        repository().send("room00000000001", "member000000001", SaveEdit.GivePokemon(280, 12))
        assertEquals(Json.parseToJsonElement("""{"member":"member000000001","op":{"op":"give_pokemon","species":280,"level":12}}"""),
            Json.parseToJsonElement(ackBody!!))
    }
}
