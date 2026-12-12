package dev.lockemon.game

import java.io.EOFException
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Read a single game without ever turning the ZIP entry name into a filesystem path. */
internal suspend fun copyGame(source: InputStream, output: OutputStream, limit: Long): Boolean {
    val context = currentCoroutineContext()
    fun copy(input: InputStream): Boolean {
        val buffer = ByteArray(128 * 1024)
        var total = 0L
        while (true) {
            context.ensureActive()
            val n = input.read(buffer)
            if (n < 0) return total > 0
            total += n
            if (n == 0 || total > limit) return false
            output.write(buffer, 0, n)
        }
    }

    val stream = source.buffered(64 * 1024)
    stream.mark(4)
    val zip = stream.read() == 0x50 && stream.read() == 0x4b && stream.read() == 3 && stream.read() == 4
    stream.reset()
    if (!zip) return copy(stream)
    return try {
        ZipInputStream(BoundedArchive(stream, limit + 1024 * 1024)).use { archive ->
            val entry = archive.nextEntry ?: return false
            if (entry.method != ZipEntry.STORED && entry.method != ZipEntry.DEFLATED) return false
            val name = entry.name
            if (entry.isDirectory || entry.size > limit || name.startsWith('/') ||
                '\\' in name || ".." in name.split('/') ||
                name.substringAfterLast('.', "").lowercase() !in setOf("gb", "gbc", "gba", "nds")) return false
            copy(archive) && archive.nextEntry == null
        }
    } catch (_: ZipException) {
        false
    } catch (_: EOFException) {
        false
    } catch (_: IllegalArgumentException) {
        // Invalid entry name encoding.
        false
    }
}

private class BoundedArchive(input: InputStream, private var left: Long) : FilterInputStream(input) {
    override fun read(): Int {
        if (left <= 0) throw ZipException("ZIP demasiado grande")
        left--
        return super.read()
    }

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        if (left <= 0) throw ZipException("ZIP demasiado grande")
        val n = super.read(bytes, offset, minOf(length.toLong(), left).toInt())
        if (n > 0) left -= n
        return n
    }
}
