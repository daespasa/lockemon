package dev.lockemon.game

import dev.lockemon.gen3.SaveFile
import java.io.File
import java.security.MessageDigest
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SaveWatcher(
    private val read: suspend () -> ByteArray?,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val pollMs: Long = 2_000,
    /** SRAM already persisted (loaded at launch); an identical read is not a change. */
    seed: ByteArray? = null,
) {
    private val lock = Mutex()
    private var previous: ByteArray? = null
    private var emitted: ByteArray? = seed?.let { MessageDigest.getInstance("SHA-1").digest(it) }

    suspend fun sample(): ByteArray? = withContext(Dispatchers.IO) {
        lock.withLock {
            val bytes = read()
            val hash = bytes?.let { MessageDigest.getInstance("SHA-1").digest(it) }
            val stable = hash != null && hash.contentEquals(previous)
            previous = hash
            // Sin pasar por el parser: una SRAM que no se sabe leer (otro tamaño, pie de RTC...) también se guarda en local.
            if (stable && !hash.contentEquals(emitted)) {
                emitted = hash
                bytes
            } else null
        }
    }

    fun changes(): Flow<ByteArray> = flow {
        require(pollMs > 0)
        while (true) {
            val start = clock.markNow()
            sample()?.let { emit(it) }
            delay((pollMs - start.elapsedNow().inWholeMilliseconds).coerceAtLeast(1))
        }
    }
}

/** Toda SRAM estable se escribe en local; solo una partida que el parser entiende pasa a [upload]. */
internal suspend fun persistSram(bytes: ByteArray, write: (ByteArray) -> Unit, upload: suspend (ByteArray) -> Unit) {
    write(bytes)
    if (SaveFile.parse(bytes) != null) upload(bytes)
}

/** Si el `.sav` actual se lee y la SRAM nueva no, lo aparta como `<nombre>.sav.prev` (solo la última copia). */
internal fun keepReadableBackup(sav: File, incoming: ByteArray) {
    if (!sav.exists() || SaveFile.parse(incoming) != null || SaveFile.parse(sav.readBytes()) == null) return
    val bak = File(sav.path + ".prev")
    bak.delete()
    sav.renameTo(bak)
}
