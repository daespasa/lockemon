package dev.lockemon.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AuthRepository(private val pb: PocketBaseClient, context: Context) {
    private val appContext = context.applicationContext
    private val lock = Mutex()
    private val preferences by lazy {
        val masterKey = MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            appContext, "lockemon_sessions", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    suspend fun restore(): Session? = withContext(Dispatchers.IO) {
        lock.withLock {
            val token = preferences.getString("${pb.endpoint}/token", null)
            val userId = preferences.getString("${pb.endpoint}/user", null)
            pb.session = if (token != null && userId != null) Session(token, userId) else null
            pb.session
        }
    }

    suspend fun register(email: String, password: String, name: String) = pb.register(email, password, name)

    suspend fun login(email: String, password: String): Session = withContext(Dispatchers.IO) {
        lock.withLock {
            val previous = pb.session
            val session = pb.authWithPassword(email, password)
            try {
                if (!preferences.edit()
                        .putString("${pb.endpoint}/token", session.token)
                        .putString("${pb.endpoint}/user", session.userId)
                        .commit()) throw IOException("No se pudo guardar la sesión")
            } catch (e: Exception) {
                pb.session = previous
                throw e
            }
            session
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!preferences.edit()
                    .remove("${pb.endpoint}/token")
                    .remove("${pb.endpoint}/user")
                    .commit()) throw IOException("No se pudo cerrar la sesión")
            pb.session = null
        }
    }
}
