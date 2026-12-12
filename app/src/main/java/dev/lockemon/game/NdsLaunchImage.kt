package dev.lockemon.game

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class NdsMemoryLimit : IOException("Memoria insuficiente para el cartucho de DS")

/** The boot path can differ from the content-addressed file used by saves and rooms. */
internal class NdsLaunchImage(private val source: File) : Closeable {
    private var temporary: File? = null

    private companion object {
        val active = mutableSetOf<File>()
        val pattern = Regex("nds-boot--?[0-9]+[.]nds")
    }

    suspend fun prepare(cache: File, available: Long): File {
        check(temporary == null)
        // A killed process cannot execute close(). Never remove a concurrent session's copy.
        synchronized(active) {
            for (file in cache.listFiles().orEmpty()) {
                if (file !in active && pattern.matches(file.name) && file.isFile) Files.deleteIfExists(file.toPath())
            }
        }
        val length = source.length()
        val maximum = 512L * 1024 * 1024
        if (length !in 0x4000L..maximum) throw IOException("Tamaño de cartucho NDS inválido")
        val size = java.lang.Long.highestOneBit(length - 1) * 2
        // At boot the frontend and core together can retain three full copies.
        if (size == maximum && available < size * 3) throw NdsMemoryLimit()
        if (size == length) return source

        val image = synchronized(active) {
            File.createTempFile("nds-boot-", ".nds", cache).also { active.add(it); temporary = it }
        }
        val context = currentCoroutineContext()
        RandomAccessFile(image, "rw").use { output ->
            source.inputStream().use { input ->
                val buffer = ByteArray(128 * 1024)
                var remaining = length
                while (remaining > 0) {
                    context.ensureActive()
                    val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                    if (count <= 0) throw IOException("Lectura incompleta del cartucho NDS")
                    output.write(buffer, 0, count)
                    remaining -= count
                }
                if (input.read() != -1) throw IOException("El cartucho NDS cambió durante la carga")
            }
            // Android extends private files with zero-filled holes. Keep the original ZX output intact.
            output.setLength(size)
        }
        return image
    }

    override fun close() {
        synchronized(active) {
            val file = temporary ?: return
            active.remove(file)
            temporary = null
            Files.deleteIfExists(file.toPath())
        }
    }
}
