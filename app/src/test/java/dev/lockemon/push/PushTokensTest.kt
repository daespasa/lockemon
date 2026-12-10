package dev.lockemon.push

import dev.lockemon.data.PocketBaseClient
import dev.lockemon.data.Session
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PushTokensTest {
    @Test
    fun duplicateIsIdempotentAndUnregisterDeletesOnlyTheMatchingDevice() = runBlocking {
        var registered = false
        var deleted = false
        PocketBaseClient("https://lockemon.test", MockEngine { request ->
            when (request.method) {
                HttpMethod.Post -> if (registered) respond("{}", HttpStatusCode.BadRequest) else {
                    registered = true
                    respond("{}")
                }
                HttpMethod.Get -> {
                    assertEquals("token = 'device:123'", request.url.parameters["filter"])
                    respond("""{"items":[{"id":"abcdefghijklmno"}],"totalPages":1}""")
                }
                HttpMethod.Delete -> {
                    assertEquals("/api/collections/push_tokens/records/abcdefghijklmno", request.url.encodedPath)
                    deleted = true
                    respond("", HttpStatusCode.NoContent)
                }
                else -> error("Método inesperado")
            }
        }).use { pb ->
            pb.session = Session("fake", "user1")
            val tokens = PushTokens(pb)
            tokens.register("user1", "device:123")
            tokens.register("user1", "device:123")
            tokens.unregister("device:123")
            assertEquals(true, deleted)
        }
    }
}
