package dev.lockemon.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PocketBaseClientRegisterTest {
    private var status = HttpStatusCode.OK
    private var reply = "{}"
    private var sent = ""
    private val pb = PocketBaseClient("https://lockemon.test", MockEngine { request ->
        sent = (request.body as TextContent).text
        respond(reply, status, io.ktor.http.headersOf("Content-Type", "application/json"))
    })

    @Test
    fun registerSendsTermsVersion() = runBlocking {
        pb.register("a@b.c", "secreto123", "MAY", "girl")
        assertTrue(sent, sent.contains("\"terms_version\":\"2026-12-03\""))
        assertTrue(sent, sent.contains("\"terms_accepted_now\":true"))
    }

    @Test
    fun registerLimitCarriesServerMessage() = runBlocking {
        status = HttpStatusCode.TooManyRequests
        reply = """{"message":"Demasiadas cuentas nuevas desde esta conexión. Prueba mañana."}"""
        val e = runCatching { pb.register("a@b.c", "secreto123", "MAY", "girl") }.exceptionOrNull() as PocketBaseException
        assertEquals(429, e.status)
        assertEquals("Demasiadas cuentas nuevas desde esta conexión. Prueba mañana.", e.serverMessage)
    }
}
