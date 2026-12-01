package dev.lockemon.game

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ImportResult {
    data class Ok(val file: File) : ImportResult
    data class WrongRom(val sha1: String) : ImportResult
    data object NotGba : ImportResult
}

class RomImporter(private val context: Context) {
    suspend fun import(uri: Uri, expectedSha1: String?): ImportResult = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "roms").also { it.mkdirs() }
        val tmp = File.createTempFile("import-", ".tmp", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-1")
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext ImportResult.NotGba
            DigestInputStream(stream, digest).use { input ->
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 32L * 1024 * 1024) return@withContext ImportResult.NotGba
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (tmp.length() < 0xB0) return@withContext ImportResult.NotGba
            val code = RandomAccessFile(tmp, "r").use {
                it.seek(0xAC)
                ByteArray(4).also(it::readFully).toString(Charsets.US_ASCII)
            }
            if (!code.matches(Regex("[A-Z0-9]{4}"))) return@withContext ImportResult.NotGba
            val sha1 = digest.digest().joinToString("") { "%02x".format(it) }
            if (code != "BPES" || (expectedSha1 != null && !sha1.equals(expectedSha1, ignoreCase = true))) return@withContext ImportResult.WrongRom(sha1)
            val file = File(dir, "$sha1.gba")
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            ImportResult.Ok(file)
        } finally {
            tmp.delete()
        }
    }
}
