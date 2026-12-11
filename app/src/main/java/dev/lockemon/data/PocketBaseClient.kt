package dev.lockemon.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.*
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.jvm.javaio.copyTo
import io.ktor.utils.io.readUTF8Line
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.Closeable
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.*

/** Servidor por defecto. Un servidor local se elige en OPCIONES → SERVIDOR. */
const val PUBLIC_SERVER = "https://api.lockemon.es"

data class Session(val token: String, val userId: String) {
    override fun toString() = "Session(userId=$userId)"
}

internal class CloudSave(val saveIndex: Long, val bytes: ByteArray)

data class RealtimeEvent(val topic: String, val action: String, val record: JsonObject)

/** [serverMessage] es el `message` que devuelve PocketBase o los hooks, si hay cuerpo JSON. */
class PocketBaseException(val status: Int, val serverMessage: String? = null) : IOException("PocketBase HTTP $status")

internal fun Throwable.isRetryablePocketBaseFailure(): Boolean = when (this) {
    is PocketBaseException -> status == 408 || status == 429 || status in 500..599
    is IOException -> true
    else -> false
}

/** Espera exponencial 1 s..30 s; [reset] al confirmar una conexión/lectura correcta para no acumular fallos viejos. */
internal class Backoff(private val sleep: suspend (Long) -> Unit = { delay(it) }) {
    private var failures = 0

    fun reset() { failures = 0 }

    suspend fun wait() {
        sleep(minOf(30_000L, 1_000L shl minOf(failures, 5)))
        failures++
    }
}

internal fun <T> Flow<T>.retryWithBackoff(backoff: Backoff): Flow<T> = retryWhen { cause, _ ->
    if (!cause.isRetryablePocketBaseFailure()) return@retryWhen false
    backoff.wait()
    true
}

/**
 * PocketBase cierra la conexión SSE tras 5 min sin actividad; 6 min de lectura sin bytes implica
 * una conexión semiabierta (p. ej. cambio Wi-Fi/móvil), que se corta y se reconecta.
 */
private const val SSE_READ_TIMEOUT_MS = 6 * 60_000L

/** Takes ownership of the supplied engine until [close]. */
class PocketBaseClient internal constructor(
    baseUrl: String,
    private val engine: HttpClientEngine,
    private val sleep: suspend (Long) -> Unit,
) : Closeable {
    constructor(baseUrl: String, engine: HttpClientEngine) : this(baseUrl, engine, { delay(it) })

    internal val endpoint = baseUrl.trimEnd('/')
    private val http = HttpClient(engine) {
        followRedirects = false
        install(HttpTimeout)
    }
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    var session: Session? = null

    /** `terms_version` del usuario en la última autenticación; vacío si aún no aceptó ninguna. */
    @Volatile
    var termsVersion: String? = null

    suspend fun authWithPassword(email: String, password: String): Session = withContext(Dispatchers.IO) {
        val response = http.post("$endpoint/api/collections/users/auth-with-password") {
            jsonBody(buildJsonObject { put("identity", email); put("password", password) })
        }.objectBody()
        Session(response.getValue("token").jsonPrimitive.content,
            response.getValue("record").jsonObject.getValue("id").jsonPrimitive.content)
            .also { session = it; termsVersion = response.termsOfRecord() }
    }

    suspend fun requestPasswordReset(email: String): Unit = withContext(Dispatchers.IO) {
        http.post("$endpoint/api/collections/users/request-password-reset") {
            timeout { requestTimeoutMillis = 15_000 }
            jsonBody(buildJsonObject { put("email", email) })
        }.checkStatus()
    }

    internal suspend fun backup(roomId: String, platform: Platform): CloudSave? = withContext(Dispatchers.IO) {
        require(roomId.matches(Regex("[a-z0-9]{1,15}")))
        http.prepareGet("$endpoint/api/lockemon/rooms/$roomId/backup") {
            authenticate()
            timeout { requestTimeoutMillis = 15_000 }
        }.execute { response ->
            if (response.status == HttpStatusCode.NotFound) return@execute null
            response.checkStatus()
            val index = response.headers["X-Lockemon-Save-Index"]?.toLongOrNull()
                ?.takeIf { it in 0..0xffffffffL } ?: throw IOException("El respaldo no tiene un índice válido")
            val output = ByteArrayOutputStream()
            response.bodyAsChannel().copyTo(output, platform.backupSizes.last.toLong() + 1)
            if (output.size() !in platform.backupSizes) throw IOException("El respaldo tiene un tamaño inválido")
            CloudSave(index, output.toByteArray())
        }
    }

    /** Renueva el token de [session] (PocketBase `auth-refresh`); 401 si ha caducado o se revocó. */
    suspend fun authRefresh(): Session = withContext(Dispatchers.IO) {
        val response = http.post("$endpoint/api/collections/users/auth-refresh") { authenticate() }.objectBody()
        Session(response.getValue("token").jsonPrimitive.content,
            response.getValue("record").jsonObject.getValue("id").jsonPrimitive.content)
            .also { session = it; termsVersion = response.termsOfRecord() }
    }

    /** Alta pública en users; [avatar] es "boy" o "girl" (4_users_avatar.js). */
    suspend fun register(email: String, password: String, name: String, avatar: String): Unit = withContext(Dispatchers.IO) {
        http.post("$endpoint/api/collections/users/records") {
            jsonBody(buildJsonObject {
                put("email", email)
                put("password", password)
                put("passwordConfirm", password)
                put("name", name)
                put("avatar", avatar)
                put("terms_version", Legal.TERMS_VERSION)
                put("terms_accepted_now", true)
            })
        }.objectBody()
        Unit
    }

    suspend fun <T> list(
        collection: String, filter: String, serializer: KSerializer<T>,
        sort: String = "", expand: String = "", limit: Int? = null,
    ): List<T> = withContext(Dispatchers.IO) {
        require(limit == null || limit >= 0)
        if (limit == 0) return@withContext emptyList()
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
                if (records.size == limit) return@withContext records
            }
            val totalPages = result.getValue("totalPages").jsonPrimitive.int
            page++
        } while (page <= totalPages)
        records
    }

    suspend fun create(
        collection: String, body: JsonObject, file: Pair<String, ByteArray>? = null,
    ): JsonObject = withContext(Dispatchers.IO) {
        val path = "/api/collections/$collection/records"
        if (file == null) return@withContext post(path, body)
        http.post(endpoint + path) {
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

    private fun JsonObject.termsOfRecord() =
        getValue("record").jsonObject["terms_version"]?.jsonPrimitive?.contentOrNull.orEmpty()

    /** Acepta las condiciones vigentes ([Legal.TERMS_VERSION]). */
    suspend fun acceptTerms() {
        post("/api/lockemon/account/terms", buildJsonObject { put("terms_version", Legal.TERMS_VERSION) })
    }

    /** Borra la cuenta; 400 si la contraseña no es la suya, 429 tras demasiados intentos. */
    suspend fun deleteAccount(password: String) {
        post("/api/lockemon/account/delete", buildJsonObject { put("password", password) })
    }

    /** Última versión publicada; `null` si el servidor aún no tiene ninguna (404). */
    suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
        val response = http.get("$endpoint/api/lockemon/app/latest")
        if (response.status == HttpStatusCode.NotFound) return@withContext null
        json.decodeFromJsonElement(Release.serializer(), response.objectBody())
    }

    /** Descarga el APK publicado (requiere sesión) a [target] sin cargarlo en memoria; si falla, lo borra. */
    suspend fun downloadApk(target: File): Unit = withContext(Dispatchers.IO) {
        try {
            http.prepareGet("$endpoint/api/lockemon/app/apk") {
                authenticate()
                timeout { requestTimeoutMillis = 10 * 60_000L }
            }.execute { response ->
                response.checkStatus()
                target.outputStream().use { response.bodyAsChannel().copyTo(it) }
            }
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
    }

    suspend fun post(path: String, body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        http.post(endpoint + path) {
            authenticate()
            jsonBody(body)
        }.objectBody()
    }

    suspend fun get(path: String): JsonObject = withContext(Dispatchers.IO) {
        http.get(endpoint + path) { authenticate() }.objectBody()
    }

    suspend fun patch(path: String, body: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        http.patch(endpoint + path) { authenticate(); jsonBody(body) }.objectBody()
    }

    internal suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        http.delete(endpoint + path) { authenticate() }.checkStatus()
    }

    fun subscribe(topics: List<String>): Flow<RealtimeEvent> = flow {
        val backoff = Backoff(sleep)
        emitAll(connect(topics, backoff).retryWithBackoff(backoff))
    }.flowOn(Dispatchers.IO)

    private fun connect(topics: List<String>, backoff: Backoff): Flow<RealtimeEvent> = flow {
        http.prepareGet("$endpoint/api/realtime") {
            accept(ContentType.Text.EventStream)
            timeout { socketTimeoutMillis = SSE_READ_TIMEOUT_MS }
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
                                backoff.reset()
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
        val text = bodyAsText()
        if (!status.isSuccess()) throw PocketBaseException(status.value, runCatching {
            json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull())
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
    }

    override fun close() {
        http.close()
        engine.close()
    }
}
