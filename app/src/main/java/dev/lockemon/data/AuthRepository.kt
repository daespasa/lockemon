package dev.lockemon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** La sesión guardada ya no vale (401 al renovarla): se ha borrado y hay que volver a entrar. */
class SessionExpiredException : IOException(SESSION_EXPIRED_MESSAGE)

const val SESSION_EXPIRED_MESSAGE = "Tu sesión ha caducado. Vuelve a iniciar sesión"

class AuthRepository internal constructor(
    private val pb: PocketBaseClient,
    preferences: () -> SharedPreferences,
) {
    constructor(pb: PocketBaseClient, context: Context) : this(pb, {
        val appContext = context.applicationContext
        val masterKey = MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            appContext, "lockemon_sessions", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    })

    private val lock = Mutex()
    private val _termsVersion = MutableStateFlow<String?>(null)

    /** Condiciones aceptadas según el último login o renovación; `null` si aún no se sabe. */
    val termsVersion: StateFlow<String?> = _termsVersion
    private val preferences by lazy(preferences)

    /** Carga la sesión guardada y la renueva ([stored] y después [refresh]). */
    suspend fun restore(): Session? {
        stored()
        return refresh()
    }

    /** La sesión guardada, sin esperar a la red; deja [pb] autenticado con ella. */
    suspend fun stored(): Session? = withContext(Dispatchers.IO) {
        lock.withLock {
            val token = preferences.getString("${pb.endpoint}/token", null)
            val userId = preferences.getString("${pb.endpoint}/user", null)
            pb.session = if (token != null && userId != null) Session(token, userId) else null
            pb.session
        }
    }

    /**
     * Renueva la sesión de [pb]. Sin red se sigue con la actual; si el servidor responde 401 se
     * borra y se lanza [SessionExpiredException].
     */
    suspend fun refresh(): Session? = withContext(Dispatchers.IO) {
        lock.withLock {
            if (pb.session == null) return@withLock null
            try {
                save(pb.authRefresh())
                _termsVersion.value = pb.termsVersion
            } catch (e: PocketBaseException) {
                if (e.status != 401) return@withLock pb.session
                clear()
                throw SessionExpiredException()
            } catch (e: IOException) {
                // Sin conexión: el token guardado puede seguir valiendo.
            }
            pb.session
        }
    }

    private fun save(session: Session) {
        if (!preferences.edit()
                .putString("${pb.endpoint}/token", session.token)
                .putString("${pb.endpoint}/user", session.userId)
                .commit()) throw IOException("No se pudo guardar la sesión")
    }

    private fun clear() {
        if (!preferences.edit()
                .remove("${pb.endpoint}/token")
                .remove("${pb.endpoint}/user")
                .commit()) throw IOException("No se pudo cerrar la sesión")
        pb.session = null
    }

    suspend fun register(email: String, password: String, name: String, avatar: String) =
        pb.register(email, password, name, avatar)

    suspend fun login(email: String, password: String): Session = withContext(Dispatchers.IO) {
        lock.withLock {
            val previous = pb.session
            val session = pb.authWithPassword(email, password)
            try {
                save(session)
            } catch (e: Exception) {
                pb.session = previous
                throw e
            }
            _termsVersion.value = pb.termsVersion
            session
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) { lock.withLock { clear(); _termsVersion.value = null } }
}
