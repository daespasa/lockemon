package dev.lockemon.game

import android.content.Context
import android.net.Uri
import dev.lockemon.data.RoomRandomizer
import dev.lockemon.data.Platform
import dev.lockemon.gen3.EmeraldRandomizer
import dev.lockemon.gen3.GameVersion
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ImportResult {
    data class Ok(val file: File, val gameCode: String) : ImportResult
    data class WrongRom(val sha1: String) : ImportResult
    data object NdsBiosRequired : ImportResult
    data object NotGba : ImportResult
}

class RomImporter internal constructor(
    private val context: Context,
    private val catalog: Map<String, String>?,
    private val ndsCatalog: Map<String, String>? = null,
) {
    constructor(context: Context) : this(context, null)
    private val retail by lazy { catalog ?: retailCatalog("gen3") }
    private val ndsRetail by lazy { ndsCatalog ?: retailCatalog("nds") }

    private fun retailCatalog(platform: String): Map<String, String> =
        context.assets.open("gamedata/$platform-retail.txt").bufferedReader().useLines { lines ->
            lines.map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.associate { line ->
                line.substringAfter(' ') to line.substringBefore(' ')
            }
        }

    suspend fun import(uri: Uri, expectedSha1: String?, legacyRoom: Boolean = false, platform: Platform? = null): ImportResult = withContext(Dispatchers.IO) {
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
                        if (total > (if (platform == Platform.GBA || legacyRoom) 32L else 512L) * 1024 * 1024) return@withContext ImportResult.NotGba
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (tmp.length() < 0xB0) return@withContext ImportResult.NotGba
            val ndsCode = if (legacyRoom || platform == Platform.GBA) null else RandomAccessFile(tmp, "r").use { rom ->
                if (rom.length() < 0x200) return@use null
                rom.seek(0x0c)
                val code = ByteArray(4).also(rom::readFully).toString(Charsets.US_ASCII)
                if (ndsEdition(code) == null) return@use null
                // Verify both ARM program ranges before treating a header as DS content.
                val valid = listOf(0x20L, 0x30L).all { header ->
                    rom.seek(header)
                    val offset = Integer.reverseBytes(rom.readInt()).toLong() and 0xffffffffL
                    rom.skipBytes(8)
                    val size = Integer.reverseBytes(rom.readInt()).toLong() and 0xffffffffL
                    offset >= 0x200 && size > 0 && size <= rom.length() - offset
                }
                code.takeIf { valid }
            }
            val code = ndsCode ?: RandomAccessFile(tmp, "r").use {
                it.seek(0xAC)
                ByteArray(4).also(it::readFully).toString(Charsets.US_ASCII)
            }
            if (!code.matches(Regex("[A-Z0-9]{4}"))) return@withContext ImportResult.NotGba
            val sha1 = digest.digest().joinToString("") { "%02x".format(it) }
            val sameRom = expectedSha1?.equals(sha1, ignoreCase = true) == true
            val existingBpEs = legacyRoom && sameRom && code == "BPES"
            if (expectedSha1 != null && !sameRom) return@withContext ImportResult.WrongRom(sha1)
            if (ndsCode != null) {
                val needsBios = RandomAccessFile(tmp, "r").use { it.hasEncryptedNdsSecureArea() }
                if (needsBios && !NdsSystem(context).ready()) return@withContext ImportResult.NdsBiosRequired
                if (!sameRom && ndsRetail[sha1] != code) return@withContext ImportResult.WrongRom(sha1)
            } else if (platform == Platform.NDS || tmp.length() > 32L * 1024 * 1024 ||
                (!existingBpEs && (GameVersion.fromGameCode(code) == null || retail[sha1] != code))) {
                return@withContext ImportResult.WrongRom(sha1)
            }
            val file = File(dir, "$sha1.${if (ndsCode == null) "gba" else "nds"}")
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            ImportResult.Ok(file, code)
        } finally {
            tmp.delete()
        }
    }
    private fun RandomAccessFile.hasEncryptedNdsSecureArea(): Boolean {
        seek(0x20)
        val arm9 = Integer.reverseBytes(readInt()).toLong() and 0xffffffffL
        if (arm9 !in 0x4000L..<0x8000L || length() - arm9 < 8) return false
        seek(arm9)
        val first = readInt()
        val second = readInt()
        // Raw decrypted ID and the pair written by the BIOS after decryption.
        return !((first == 0x656e6372 && second == 0x794f626a) ||
            (first == 0xffdeffe7.toInt() && second == first))
    }

    /** Writes a separate content-addressed ROM. Personal rooms pin the recipe instead of one output. */
    suspend fun randomize(
        base: File, options: RoomRandomizer, expected: String? = null, playerKey: String? = null,
    ): File = withContext(Dispatchers.IO) {
        require(base.length() == 0x1000000L && sha1(base.readBytes()) == EmeraldRandomizer.BASE_SHA1) {
            "Usa una ROM original de Esmeralda en español."
        }
        val tmp = File.createTempFile("random-", ".gba", base.parentFile)
        try {
            when (options.version) {
                1 -> {
                    val bytes = base.readBytes()
                    EmeraldRandomizer.patch(bytes, options.seed, options.wild, options.starters)
                    tmp.writeBytes(bytes)
                }
                2 -> {
                    val encoded = requireNotNull(options.settings)
                    ZxSettings.patch(base, tmp, encoded, options.seedFor(playerKey))
                }
                else -> throw IllegalArgumentException("Actualiza Lockemon para jugar esta sala randomizada.")
            }
            val hash = sha1(tmp.readBytes())
            require(expected == null || expected == hash) { "La ROM generada difiere de la ROM de la sala." }
            val file = File(base.parentFile, "$hash.gba")
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            file
        } finally {
            tmp.delete()
        }
    }

    suspend fun preparePersonalRecipe(base: File, options: RoomRandomizer): String = withContext(Dispatchers.IO) {
        require(options.personal)
        val trial = File.createTempFile("zx-check-", ".gba", base.parentFile)
        try {
            ZxSettings.patch(base, trial, requireNotNull(options.settings), options.seed.toLong())
            options.recipeHash()
        } finally {
            trial.delete()
        }
    }

    private fun sha1(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** Fixed across devices for the same room and player. Older APKs cannot open the recipe as a ROM. */
internal fun RoomRandomizer.recipeHash(): String =
    MessageDigest.getInstance("SHA-1").digest("lockemon-zx:$version:$seed:$seedMode:$settings".toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun RoomRandomizer.seedFor(playerKey: String?): Long {
    if (!personal) return seed.toLong()
    require(!playerKey.isNullOrBlank()) { "Falta identificar el jugador de esta sala." }
    val digest = MessageDigest.getInstance("SHA-256").digest("${recipeHash()}:$playerKey".toByteArray())
    return java.nio.ByteBuffer.wrap(digest).long
}
