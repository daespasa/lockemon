package dev.lockemon.push

import android.content.Intent
import dev.lockemon.data.PocketBaseClient
import dev.lockemon.data.PocketBaseException
import dev.lockemon.data.SessionExpiredException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val tokenPattern = Regex("[A-Za-z0-9_:-]{1,4096}")
private val recordId = Regex("[a-z0-9]{1,15}")
internal const val ROOM_EXTRA = "room"

object PendingPushRoom {
    internal val room = MutableStateFlow<String?>(null)

    internal fun accept(intent: Intent?) {
        val id = intent?.getStringExtra(ROOM_EXTRA)?.takeIf(recordId::matches) ?: return
        room.value = id
        intent.removeExtra(ROOM_EXTRA)
    }
}

private class PushTokenConflict(cause: PocketBaseException) : IOException("El token pertenece a otra sesión", cause)

class PushTokens(private val pb: PocketBaseClient) {
    @Serializable
    private data class TokenRecord(val id: String)

    private suspend fun records(token: String): List<TokenRecord> {
        require(tokenPattern.matches(token))
        return pb.list("push_tokens", "token = '$token'", TokenRecord.serializer())
    }

    suspend fun register(userId: String, token: String) {
        require(pb.session?.userId == userId && tokenPattern.matches(token))
        try {
            pb.create("push_tokens", buildJsonObject { put("user", userId); put("token", token) })
        } catch (e: PocketBaseException) {
            if (e.status != 400) throw e
            if (records(token).isEmpty()) throw PushTokenConflict(e)
        }
    }

    suspend fun unregister(token: String) {
        for ((id) in records(token)) {
            require(recordId.matches(id))
            try {
                pb.delete("/api/collections/push_tokens/records/$id")
            } catch (e: PocketBaseException) {
                if (e.status != 404) throw e
            }
        }
    }
}

interface PushDevice {
    val available: Boolean
    fun autoInit(enabled: Boolean)
    suspend fun token(): String?
    suspend fun invalidate()
    fun scheduleRefresh() = Unit
}

internal val pushRegistrationLock = Mutex()

internal suspend fun syncPushDevice(pb: PocketBaseClient, device: PushDevice, enabled: Boolean) {
    val userId = pb.session?.userId ?: return
    if (!device.available) return
    device.autoInit(enabled)
    val token = device.token() ?: return
    if (pb.session?.userId != userId) return
    val tokens = PushTokens(pb)
    if (!enabled) {
        tokens.unregister(token)
        return
    }
    try {
        tokens.register(userId, token)
    } catch (e: PushTokenConflict) {
        // Only this installation can obtain a fresh Firebase token. Keep the
        // old account's record private and let FCM expire the old token.
        if (pb.session?.userId != userId) return
        device.invalidate()
        val replacement = device.token()?.takeUnless { it == token } ?: throw e
        if (pb.session?.userId == userId) tokens.register(userId, replacement)
    }
}

internal suspend fun revokePushDevice(pb: PocketBaseClient, device: PushDevice) {
    if (!device.available) return
    try {
        withTimeout(5_000) { syncPushDevice(pb, device, enabled = false) }
    } catch (e: Exception) {
        if (e is CancellationException && e !is TimeoutCancellationException) throw e
        withTimeout(5_000) { device.invalidate() }
    }
}

internal data class PushNotice(val room: String, val title: String, val body: String) {
    companion object {
        fun from(data: Map<String, String>, userId: String?, enabled: Boolean): PushNotice? {
            if (!enabled || userId == null || data["recipient"] != userId) return null
            val room = data[ROOM_EXTRA]?.takeIf(recordId::matches) ?: return null
            val title = data["title"]?.takeIf { it.isNotBlank() && it.length <= 100 } ?: return null
            val body = data["body"]?.takeIf { it.isNotBlank() && it.length <= 300 } ?: return null
            return PushNotice(room, title, body)
        }
    }
}

internal suspend fun reconcilePushRegistration(
    pb: PocketBaseClient,
    device: PushDevice,
    refresh: suspend () -> Boolean,
    enabled: suspend () -> Boolean,
) {
    val signedIn = try { refresh() } catch (_: SessionExpiredException) { false }
    if (!signedIn) {
        device.autoInit(false)
        device.invalidate()
    } else if (enabled()) {
        syncPushDevice(pb, device, enabled = true)
    } else {
        revokePushDevice(pb, device)
    }
}
