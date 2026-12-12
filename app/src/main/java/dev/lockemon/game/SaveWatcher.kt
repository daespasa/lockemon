package dev.lockemon.game

import dev.lockemon.gen3.SaveFile
import dev.lockemon.nds.NdsEdition
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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
    private val classic: Boolean = false,
) {
    private val lock = Mutex()
    private var previous: ByteArray? = null
    private var emitted: ByteArray? = seed?.let(::digest)

    private fun digest(bytes: ByteArray): ByteArray {
        val hash = MessageDigest.getInstance("SHA-1")
        // Ignore the changing RTC for stability, but return the complete latest snapshot.
        val size = if (classic && bytes.size in 32768..33280) 32768 else bytes.size
        hash.update(bytes, 0, size)
        return hash.digest()
    }

    suspend fun sample(trustSingle: Boolean = false): ByteArray? = withContext(Dispatchers.IO) {
        lock.withLock {
            val bytes = read()
            val hash = bytes?.let(::digest)
            val stable = hash != null && (trustSingle || hash.contentEquals(previous))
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

internal fun saveIndex(bytes: ByteArray, edition: NdsEdition?): Long? =
    if (edition == null) SaveFile.parseAny(bytes)?.saveIndex else edition.saveIndex(bytes)

/** Toda SRAM estable se escribe en local; solo una partida que el parser entiende pasa a [upload]. */
internal suspend fun persistSram(bytes: ByteArray, write: (ByteArray) -> Unit, upload: suspend (ByteArray) -> Unit, edition: NdsEdition? = null) {
    write(bytes)
    if (saveIndex(bytes, edition) != null) upload(bytes)
}

/**
 * Si la partida actual (`current`, leída con AtomicFile.readFully) se lee y la SRAM nueva no, la copia a
 * `<nombre>.sav.prev`. Una restauración explícita también conserva la versión legible local.
 */
internal fun keepReadableBackup(sav: File, current: ByteArray?, incoming: ByteArray, replacing: Boolean = false, edition: NdsEdition? = null) {
    if (current == null || (!replacing && saveIndex(incoming, edition) != null)) return
    if (saveIndex(current, edition) == null) return
    val prev = File(sav.path + ".prev").toPath()
    val tmp = File(sav.path + ".prev.tmp").toPath()
    Files.write(tmp, current)
    try {
        Files.move(tmp, prev, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (e: AtomicMoveNotSupportedException) {
        Files.move(tmp, prev, StandardCopyOption.REPLACE_EXISTING)
    }
}
