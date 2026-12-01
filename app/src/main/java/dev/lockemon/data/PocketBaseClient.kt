package dev.lockemon.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.*
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.readUTF8Line
import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.*

data class Session(val token: String, val userId: String) {
    override fun toString() = "Session(userId=$userId)"
}

data class RealtimeEvent(val topic: String, val action: String, val record: JsonObject)

class PocketBaseException(val status: Int) : IOException("PocketBase HTTP $status")

internal fun Throwable.isRetryablePocketBaseFailure(): Boolean = when (this) {
    is PocketBaseException -> status == 408 || status == 429 || status in 500..599
    is IOException -> true
    else -> false
}

/** Takes ownership of the supplied engine until [close]. */
class PocketBaseClient(baseUrl: String, private val engine: HttpClientEngine) : Closeable {
    internal val endpoint = baseUrl.trimEnd('/')
    private val http = HttpClient(engine) {
        followRedirects = false
        install(HttpTimeout)
    }
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    var session: Session? = null

    suspend fun authWithPassword(email: String, password: String): Session {
        val response = http.post("$endpoint/api/collections/users/auth-with-password") {
            jsonBody(buildJsonObject { put("identity", email); put("password", password) })
        }.objectBody()
        return Session(response.getValue("token").jsonPrimitive.content,
            response.getValue("record").jsonObject.getValue("id").jsonPrimitive.content)
            .also { session = it }
    }

    suspend fun register(email: String, password: String, name: String) {
        http.post("$endpoint/api/collections/users/records") {
            jsonBody(buildJsonObject {
                put("email", email)
                put("password", password)
                put("passwordConfirm", password)
                put("name", name)
            })
        }.objectBody()
    }

    suspend fun <T> list(
        collection: String, filter: String, serializer: KSerializer<T>,
        sort: String = "", expand: String = "", limit: Int? = null,
    ): List<T> {
        require(limit == null || limit >= 0)
        if (limit == 0) return emptyList()
        val records = mutableListOf<T>()
        val pageSize = minOf(limit ?: 100, 100)
        var page = 1
        do {
            val result = http.get("$endpoint/api/collections/$collection/records") {
                authenticate()
                parameter("page", page)
                parameter("perPage", pageSize)
                if (filter.isNotEmpty()) parameter("filter", filter)
                if (sort.isNotEmpty()) parameter("sort", sort)
                if (expand.isNotEmpty()) parameter("expand", expand)
            }.objectBody()
            for (record in result.getValue("items").jsonArray) {
                records += json.decodeFromJsonElement(serializer, record)
                if (records.size == limit) return records
            }
            val totalPages = result.getValue("totalPages").jsonPrimitive.int
            page++
        } while (page <= totalPages)
        return records
    }

    suspend fun create(
        collection: String, body: JsonObject, file: Pair<String, ByteArray>? = null,
    ): JsonObject {
        val path = "/api/collections/$collection/records"
        if (file == null) return post(path, body)
        return http.post(endpoint + path) {
            authenticate()
            setBody(MultiPartFormDataContent(formData {
                body.forEach { (key, value) ->
                    append(key, if (value is JsonPrimitive) value.content else value.toString())
                }
                append(file.first, file.second, Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Application.OctetStream.toString())
                    append(HttpHeaders.ContentDisposition, "filename=\"partida.sav\"")
                })
            }))
        }.objectBody()
    }

    suspend fun post(path: String, body: JsonObject): JsonObject =
        http.post(endpoint + path) {
            authenticate()
            jsonBody(body)
        }.objectBody()

    fun subscribe(topics: List<String>): Flow<RealtimeEvent> = flow {
        http.prepareGet("$endpoint/api/realtime") {
            accept(ContentType.Text.EventStream)
            timeout { socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS }
        }.execute { response ->
            response.checkStatus()
            val channel = response.bodyAsChannel()
            var topic = ""
            val data = StringBuilder()
            while (true) {
                val line = channel.readUTF8Line() ?: throw IOException("Conexión de sala cerrada")
                when {
                    line.startsWith("event:") -> topic = line.substringAfter(':').trimStart()
                    line.startsWith("data:") -> data.appendLine(line.substringAfter(':').removePrefix(" "))
                    line.isEmpty() -> {
                        if (data.isNotEmpty()) {
                            val payload = json.parseToJsonElement(data.toString()).jsonObject
                            if (topic == "PB_CONNECT") {
                                post("/api/realtime", buildJsonObject {
                                    put("clientId", payload.getValue("clientId"))
                                    put("subscriptions", JsonArray(topics.map { JsonPrimitive(it) }))
                                })
                                emit(RealtimeEvent(topic, "connect", JsonObject(emptyMap())))
                            } else if (payload.containsKey("record")) {
                                emit(RealtimeEvent(topic, payload.getValue("action").jsonPrimitive.content,
                                    payload.getValue("record").jsonObject))
                            }
                        }
                        topic = ""
                        data.clear()
                    }
                }
            }
        }
    }.retryWhen { failure, attempt ->
        if (!failure.isRetryablePocketBaseFailure()) return@retryWhen false
        delay(minOf(30_000L, 1_000L shl minOf(attempt, 5L).toInt()))
        true
    }

    private fun HttpRequestBuilder.authenticate() {
        session?.let { header(HttpHeaders.Authorization, it.token) }
    }

    private fun HttpRequestBuilder.jsonBody(body: JsonObject) {
        contentType(ContentType.Application.Json)
        setBody(body.toString())
    }

    private fun HttpResponse.checkStatus() {
        if (!status.isSuccess()) throw PocketBaseException(status.value)
    }

    private suspend fun HttpResponse.objectBody(): JsonObject {
        checkStatus()
        val text = bodyAsText()
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
    }

    override fun close() {
        http.close()
        engine.close()
    }
}
