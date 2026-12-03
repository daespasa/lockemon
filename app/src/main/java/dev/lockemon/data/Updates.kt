package dev.lockemon.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/** Manifiesto de `GET /api/lockemon/app/latest`. */
@Serializable
data class Release(val versionCode: Int, val versionName: String, val sha256: String, val size: Long, val notes: String) : java.io.Serializable

fun Release.isNewerThan(installed: Int): Boolean = versionCode > installed

private const val LAST_CHECK = "updates/last_check"
private const val CHECK_EVERY_MS = 12 * 3_600_000L

/** Pregunta al servidor como mucho cada 12 h, salvo [check] con `force`. */
class UpdateChecker(
    private val pb: PocketBaseClient, private val prefs: SharedPreferences,
    private val clock: () -> Long, private val installedCode: Int,
) {
    private val lastCheckKey = if (pb.endpoint == PUBLIC_SERVER) LAST_CHECK else "$LAST_CHECK/${pb.endpoint}"

    /** Momento de la última comprobación con respuesta del servidor; 0 si nunca. */
    val lastCheck: Long get() = prefs.getLong(lastCheckKey, 0)

    /** La versión publicada si es más nueva que la instalada; `null` si no lo es o no toca comprobar. */
    suspend fun check(force: Boolean): Release? {
        val now = clock()
        if (!force && now - lastCheck in 0 until CHECK_EVERY_MS) return null
        val release = pb.latestRelease()
        prefs.edit().putLong(lastCheckKey, now).apply()
        return release?.takeIf { it.isNewerThan(installedCode) }
    }
}

/** `true` si el SHA-256 de [file] coincide; si no, borra el fichero para que nunca se instale. */
fun verifiedApk(file: File, expectedSha256: String): Boolean {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
    }
    val ok = digest.digest().joinToString("") { "%02x".format(it) }.equals(expectedSha256, ignoreCase = true)
    if (!ok) file.delete()
    return ok
}

fun installedVersion(context: Context): Pair<Int, String> {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return PackageInfoCompat.getLongVersionCode(info).toInt() to info.versionName.orEmpty()
}

/** Descarga en segundo plano el APK de [Release] a `cacheDir/updates/lockemon-<code>.apk` y comprueba el hash. */
class UpdateWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    companion object {
        private fun target(context: Context, versionCode: Int) = File(context.cacheDir, "updates/lockemon-$versionCode.apk")

        /** Espera a que acabe la descarga; el fichero verificado o `null` si falla. */
        suspend fun download(context: Context, endpoint: String, release: Release): File? {
            val work = OneTimeWorkRequestBuilder<UpdateWorker>()
                .setInputData(workDataOf("endpoint" to endpoint, "code" to release.versionCode, "sha256" to release.sha256))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            val manager = WorkManager.getInstance(context)
            manager.enqueueUniqueWork("update", ExistingWorkPolicy.REPLACE, work)
            val info = manager.getWorkInfoByIdFlow(work.id).first { it?.state?.isFinished == true }
            return target(context, release.versionCode).takeIf { info?.state == WorkInfo.State.SUCCEEDED && it.exists() }
        }
    }

    override suspend fun doWork(): Result {
        val endpoint = inputData.getString("endpoint") ?: return Result.failure()
        val code = inputData.getInt("code", 0)
        val sha256 = inputData.getString("sha256") ?: return Result.failure()
        val file = target(applicationContext, code)
        if (file.exists() && verifiedApk(file, sha256)) return Result.success()
        // Solo se guarda la última: las anteriores ya no sirven.
        file.parentFile!!.deleteRecursively()
        file.parentFile!!.mkdirs()
        PocketBaseClient(endpoint, OkHttp.create()).use { pb ->
            try {
                if (AuthRepository(pb, applicationContext).restore() == null) return Result.failure()
                pb.downloadApk(file)
            } catch (e: IOException) {
                return if (e.isRetryablePocketBaseFailure() && runAttemptCount < 3) Result.retry() else Result.failure()
            }
        }
        return if (verifiedApk(file, sha256)) Result.success() else Result.failure()
    }
}

/**
 * Instala [file] con una sesión de PackageInstaller. Sin permiso para instalar apps, abre el ajuste
 * del sistema para concederlo; el jugador vuelve y acepta otra vez. Lanza si el APK ya no está
 * (el sistema puede vaciar `cacheDir`) o el sistema rechaza la sesión, que se abandona.
 */
fun installApk(context: Context, file: File) {
    val pm = context.packageManager
    if (!pm.canRequestPackageInstalls()) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return
    }
    val installer = pm.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
    }
    val id = installer.createSession(params)
    installer.openSession(id).use { session ->
        try {
            session.openWrite("lockemon.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // Mutable: el sistema añade el estado de la instalación al Intent.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val result = PendingIntent.getBroadcast(context, id, Intent(context, InstallResultReceiver::class.java), flags)
            session.commit(result.intentSender)
        } catch (e: Exception) {
            session.abandon()
            throw e
        }
    }
}

/** Resultado de [installApk]: pide confirmación al jugador si el sistema la exige; avisa si falla. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> Toast.makeText(context, "No se ha podido instalar la actualización.", Toast.LENGTH_LONG).show()
        }
    }
}
