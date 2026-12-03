package dev.lockemon.data

import android.content.Context
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class AuthRepositoryTest {
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("auth-test", Context.MODE_PRIVATE)
    private var reply: () -> Pair<HttpStatusCode, String> = { HttpStatusCode.OK to "{}" }
    private val authHeaders = mutableListOf<String?>()
    private val pb = PocketBaseClient("https://lockemon.test", MockEngine { request ->
        assertEquals("/api/collections/users/auth-refresh", request.url.encodedPath)
        authHeaders += request.headers[HttpHeaders.Authorization]
        val (status, body) = reply()
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
    })
    private val auth = AuthRepository(pb) { prefs }

    private fun stored(token: String) =
        prefs.edit().putString("${pb.endpoint}/token", token).putString("${pb.endpoint}/user", "user1").commit()

    @After
    fun close() {
        pb.close()
        prefs.edit().clear().commit()
    }

    @Test
    fun restoreRefreshesAndStoresNewToken() = runBlocking {
        stored("old")
        reply = { HttpStatusCode.OK to """{"token":"new","record":{"id":"user1"}}""" }
        assertEquals(Session("new", "user1"), auth.restore())
        assertEquals(listOf<String?>("old"), authHeaders)
        assertEquals("new", prefs.getString("${pb.endpoint}/token", null))
        assertEquals("new", pb.session?.token)
    }

    @Test
    fun restoreExposesTermsVersion() = runBlocking {
        stored("old")
        assertNull(auth.termsVersion.value)
        reply = { HttpStatusCode.OK to """{"token":"new","record":{"id":"user1","terms_version":"2026-12-03"}}""" }
        auth.restore()
        assertEquals("2026-12-03", auth.termsVersion.value)
        // Un usuario del piloto no tiene ninguna.
        reply = { HttpStatusCode.OK to """{"token":"new","record":{"id":"user1"}}""" }
        auth.refresh()
        assertEquals("", auth.termsVersion.value)
    }

    @Test
    fun expiredSessionIsClearedAndReported() = runBlocking {
        stored("old")
        reply = { HttpStatusCode.Unauthorized to "{}" }
        val error = runCatching { auth.restore() }.exceptionOrNull()
        assertTrue(error is SessionExpiredException)
        assertEquals(SESSION_EXPIRED_MESSAGE, error!!.message)
        assertNull(pb.session)
        assertNull(prefs.getString("${pb.endpoint}/token", null))
    }

    @Test
    fun offlineKeepsStoredSession() = runBlocking {
        stored("old")
        reply = { throw IOException("Sin conexión") }
        assertEquals(Session("old", "user1"), auth.restore())
        assertEquals("old", prefs.getString("${pb.endpoint}/token", null))
    }

    @Test
    fun noStoredSessionSkipsNetwork() = runBlocking {
        assertNull(auth.restore())
        assertTrue(authHeaders.isEmpty())
    }

    @Test
    fun storedSessionDoesNotWaitForNetwork() = runBlocking {
        stored("old")
        assertEquals(Session("old", "user1"), auth.stored())
        assertTrue(authHeaders.isEmpty())
        assertEquals("old", pb.session?.token)
    }
}
