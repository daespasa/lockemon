package dev.lockemon.push

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dev.lockemon.MainActivity
import dev.lockemon.R
import dev.lockemon.data.AuthRepository
import dev.lockemon.data.Legal
import dev.lockemon.data.OptionsStore
import dev.lockemon.data.PUBLIC_SERVER
import dev.lockemon.data.PocketBaseClient
import dev.lockemon.data.optionsDataStore
import io.ktor.client.engine.okhttp.OkHttp
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

internal const val PUSH_CHANNEL = "room_activity"
private val roomPattern = Regex("[a-z0-9]{1,15}")

internal fun createPushChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(PUSH_CHANNEL, "Actividad de la sala", NotificationManager.IMPORTANCE_DEFAULT),
    )
}

internal fun pushPermissionGranted(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal class FirebasePushDevice(private val context: Context) : PushDevice {
    override val available get() = FirebaseApp.getApps(context).any { it.name == FirebaseApp.DEFAULT_APP_NAME }
    override fun autoInit(enabled: Boolean) { FirebaseMessaging.getInstance().isAutoInitEnabled = enabled }
    override suspend fun token(): String? = FirebaseMessaging.getInstance().token.await()
    override suspend fun invalidate() { FirebaseMessaging.getInstance().deleteToken().await() }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        when {
            task.isCanceled -> continuation.cancel()
            task.isSuccessful -> continuation.resume(task.result)
            else -> continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase no respondió"))
        }
    }
}

class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val request = OneTimeWorkRequestBuilder<PushRegistrationWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(applicationContext).enqueueUniqueWork("push-registration", ExistingWorkPolicy.REPLACE, request)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val room = message.data[ROOM_EXTRA]?.takeIf(roomPattern::matches) ?: return
        val content = message.notification ?: return
        if (!pushPermissionGranted(this)) return
        val enabled = try {
            runBlocking {
                withTimeoutOrNull(1_000) { OptionsStore(applicationContext.optionsDataStore).options.first().notifications }
            }
        } catch (_: IOException) {
            android.util.Log.w("LockemonPush", "No se pudieron leer las preferencias de avisos")
            false
        }
        if (enabled != true) return
        val intent = Intent(this, MainActivity::class.java).putExtra(ROOM_EXTRA, room)
        val open = PendingIntent.getActivity(this, room.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        createPushChannel(this)
        val notification = Notification.Builder(this, PUSH_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(Notification.BigTextStyle().bigText(content.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(room, message.messageId.hashCode(), notification)
    }
}

class PushRegistrationWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        withTimeout(20_000) {
            pushRegistrationLock.withLock {
                val context = applicationContext
                val device = FirebasePushDevice(context)
                if (!device.available) return@withLock
                val endpoint = context.getSharedPreferences("connection", 0).getString("server", PUBLIC_SERVER) ?: PUBLIC_SERVER
                PocketBaseClient(endpoint, OkHttp.create()).use { pb ->
                    val auth = AuthRepository(pb, context)
                    if (auth.restore() != null && auth.termsVersion.value == Legal.TERMS_VERSION) {
                        val options = OptionsStore(context.optionsDataStore).options.first()
                        if (options.notifications && pushPermissionGranted(context)) syncPushDevice(pb, device, enabled = true)
                        else revokePushDevice(pb, device)
                    }
                }
            }
        }
        Result.success()
    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
        Result.retry()
    } catch (e: CancellationException) {
        throw e
    } catch (_: dev.lockemon.data.SessionExpiredException) {
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
