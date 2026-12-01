package dev.lockemon.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeStringUtf8
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class BackoffTest {
    @Test
    fun delaysDoubleUpToCapAndResetRestartsThem() = runBlocking {
        val slept = mutableListOf<Long>()
        val backoff = Backoff { slept += it }
        repeat(8) { backoff.wait() }
        backoff.reset()
        backoff.wait()
        assertEquals(listOf(1_000L, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000, 30_000, 1_000), slept)
    }

    @Test
    fun sseRetryDelayResetsAfterPbConnect() = runBlocking {
        val slept = mutableListOf<Long>()
        val calls = AtomicInteger()
        val hold = ByteChannel(autoFlush = true)
        val engine = MockEngine { request ->
            if (request.method.value == "POST") return@MockEngine respond("", HttpStatusCode.NoContent)
            val connect = "event: PB_CONNECT\ndata: {\"clientId\":\"c1\"}\n\n"
            val sse = headersOf(HttpHeaders.ContentType, "text/event-stream")
            when (calls.incrementAndGet()) {
                1, 2 -> respond("", HttpStatusCode.ServiceUnavailable)
                3 -> respond(connect, headers = sse) // se cierra tras conectar
                else -> respond(hold.also { it.writeStringUtf8(connect) }, headers = sse)
            }
        }
        PocketBaseClient("https://lockemon.test", engine) { slept += it }.use { client ->
            val events = withTimeout(60_000) { client.subscribe(listOf("rooms/x")).take(2).toList() }
            assertEquals(listOf("connect", "connect"), events.map { it.action })
        }
        assertEquals(listOf(1_000L, 2_000L, 1_000L), slept)
    }
}
