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
    fun delayedNoticeMustMatchTheActiveAccountAndPreference() {
        val data = mapOf("room" to "room1", "recipient" to "user1", "title" to "Sala", "body" to "Captura")
        assertEquals(null, PushNotice.from(data, null, enabled = true))
        assertEquals(null, PushNotice.from(data, "user2", enabled = true))
        assertEquals(null, PushNotice.from(data, "user1", enabled = false))
        assertEquals("room1", PushNotice.from(data, "user1", enabled = true)?.room)
    }

    @Test
    fun expiredSessionInvalidatesFirebaseWithoutTryingToUsePocketBase() = runBlocking {
        var autoInit = true
        var invalidated = false
        val device = object : PushDevice {
            override val available = true
            override fun autoInit(enabled: Boolean) { autoInit = enabled }
            override suspend fun token(): String = error("No se debe crear un token nuevo")
            override suspend fun invalidate() { invalidated = true }
        }
        PocketBaseClient("https://lockemon.test", MockEngine { error("Sesión caducada") }).use { pb ->
            reconcilePushRegistration(pb, device, refresh = { throw dev.lockemon.data.SessionExpiredException() }) {
                error("No hay sesión para consultar ajustes")
            }
        }
        assertEquals(false, autoInit)
        assertEquals(true, invalidated)
    }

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
