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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val personalGeneration = Mutex()

internal fun cleanOldImports(dir: File, before: Long) {
    val temp = Regex("""(import--?[0-9]+[.]tmp|(random|zx-check|classic)--?[0-9]+[.](gb|gbc|gba|nds))""")
    val folder = Regex("zx--?[0-9]+")
    val shard = Regex("arm9[.]bin|NDS(File|Y9Entry)-[0-9]+")
    for (entry in dir.listFiles().orEmpty()) {
        if (entry.lastModified() >= before || Files.isSymbolicLink(entry.toPath())) continue
        if (entry.isFile && temp.matches(entry.name)) entry.delete()
        if (entry.isDirectory && folder.matches(entry.name)) {
            for (file in entry.listFiles().orEmpty()) {
                if (shard.matches(file.name) && file.isFile && file.lastModified() < before) file.delete()
            }
            entry.delete()
        }
    }
}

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
    private val boundlessHashes: Set<String> = setOf(
        // SHA-256 publicados por el autor para los resultados de su parche oficial.
        "0461a6c1d68633d9dbe8fc842134d6373cb6221999abfd9881f084dfb1c0d9fc", // 1.0.10
        "842e8504399baa7b73114fe6d5653d5235f4564ff76d8c04ce0439b61767cc6b", // 1.0.9
        "dccaf33cf2cc2585b2a0d097adc0a919725f3e3d8682f2622fe48d2c2b7ab711", // 1.0.8
        "e87e865701ff9380a9a8bcd995c28d79580b51d8e5050a38c5280b9c09da2a2b", // 1.0.6
        "8b97efdba76c707c024127e64f592efa21400c519dc68a172f8d890cf0227c1f", // 1.0.4
        "b27d2cc53f9be10ade6bd651837d7ded6a383be91cdb871a01628ef2fc884c83", // 1.0.1
        "82a410cd4b6701231f374a6b2b26ab6f1b0a9a7ecad570a9e6fef7cd980269b6", // 1.0

    ),
) {
    constructor(context: Context) : this(context, null)
    private val gbRetail by lazy { retailCatalog("gb") }
    private val retail by lazy { catalog ?: retailCatalog("gen3") }
    private val zxNds by lazy {
        ndsCatalog ?: retailCatalog("nds", skipEncrypted = true)
    }
    private val ndsRetail by lazy { ndsCatalog ?: retailCatalog("nds") }

    private fun retailCatalog(platform: String, skipEncrypted: Boolean = false): Map<String, String> =
        context.assets.open("gamedata/$platform-retail.txt").bufferedReader().useLines { lines ->
            lines.filterNot { skipEncrypted && it.contains("(encrypted)") }
                .map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.associate { line ->
                line.substringAfter(' ') to line.substringBefore(' ')
            }
        }

    suspend fun import(uri: Uri, expectedSha1: String?, legacyRoom: Boolean = false, platform: Platform? = null, local: Boolean = false): ImportResult = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "roms").also { it.mkdirs() }
        val processAge = android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()
        cleanOldImports(dir, System.currentTimeMillis() - maxOf(processAge, 86_400_000L))
        val tmp = File.createTempFile("import-", ".tmp", dir)
        try {
            val digest = MessageDigest.getInstance("SHA-1")
            val patchedDigest = if (platform != Platform.GBA && !legacyRoom) MessageDigest.getInstance("SHA-256") else null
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
                        patchedDigest?.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (tmp.length() < 0xB0) return@withContext ImportResult.NotGba
            val sha1 = digest.digest().joinToString("") { "%02x".format(it) }
            if (local && platform == null && !legacyRoom && expectedSha1 == null && tmp.length() <= 0x200000) {
                val type = gbRetail[sha1]
                if (type == "gb" || type == "gbc") {
                    val file = File(dir, "$sha1.$type")
                    Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                    return@withContext ImportResult.Ok(file, type)
                }
            }
            val approvedHack = patchedDigest?.digest()?.joinToString("") { "%02x".format(it) }
                ?.let(boundlessHashes::contains) == true
            val ndsCode = if (legacyRoom || platform == Platform.GBA) null else RandomAccessFile(tmp, "r").use { rom ->
                if (rom.length() < 0x200) return@use null
                rom.seek(0x0c)
                val code = ByteArray(4).also(rom::readFully).toString(Charsets.US_ASCII)
                if (!approvedHack && ndsEdition(code) == null) return@use null
                // Verify both ARM program ranges before treating a header as DS content.
                val valid = listOf(0x20L, 0x30L).all { header ->
                    rom.seek(header)
                    val offset = Integer.reverseBytes(rom.readInt()).toLong() and 0xffffffffL
                    rom.skipBytes(8)
                    val size = Integer.reverseBytes(rom.readInt()).toLong() and 0xffffffffL
                    offset >= 0x200 && size > 0 && size <= rom.length() - offset
                }
                if (valid) (if (approvedHack) "boundless-b2" else code) else null
            }
            val code = ndsCode ?: RandomAccessFile(tmp, "r").use {
                it.seek(0xAC)
                ByteArray(4).also(it::readFully).toString(Charsets.US_ASCII)
            }
            if (code != "boundless-b2" && !code.matches(Regex("[A-Z0-9]{4}"))) return@withContext ImportResult.NotGba
            val sameRom = expectedSha1?.equals(sha1, ignoreCase = true) == true
            val existingBpEs = legacyRoom && sameRom && code == "BPES"
            if (expectedSha1 != null && !sameRom) return@withContext ImportResult.WrongRom(sha1)
            if (ndsCode != null) {
                val needsBios = RandomAccessFile(tmp, "r").use { it.hasEncryptedNdsSecureArea() }
                if (needsBios && !NdsSystem(context).ready()) return@withContext ImportResult.NdsBiosRequired
                val legacyNds = sameRom && ndsEdition(code) is dev.lockemon.nds.Gen4Edition
                if (!approvedHack && !legacyNds && ndsRetail[sha1] != code) return@withContext ImportResult.WrongRom(sha1)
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
        val code = verifySource(base, options)
        val file = cachedPersonal(base, options, playerKey) {
            generate(base, options, playerKey, code, expected)
        }
        require(expected == null || expected == file.nameWithoutExtension) { "La ROM generada difiere de la ROM de la sala." }
        file
    }

    internal suspend fun cachedPersonal(
        base: File, options: RoomRandomizer, playerKey: String?, generate: () -> File,
    ): File {
        if (!options.personal || options.version !in 2..3) return generate()
        return personalGeneration.withLock {
            val prefs = context.getSharedPreferences("personal_zx_461", Context.MODE_PRIVATE)
            val key = "${options.recipeHash()}:${options.seedFor(playerKey)}:${base.extension}"
            val hash = prefs.getString(key, null)
            // verifySource has already checked the full base digest and length.
            if (options.version == 2 && hash == options.originalHash()) return@withLock base
            if (hash != null && hash != options.originalHash() && hash.matches(Regex("[a-f0-9]{40}"))) {
                val cached = File(base.parentFile, "$hash.${base.extension}")
                val max = (if (base.extension == "nds") 512L else 32L) * 1024 * 1024
                if (cached.isFile && cached.length() in 512L..max && sha1(cached) == hash) return@withLock cached
            }
            generate().also { prefs.edit().putString(key, it.nameWithoutExtension).apply() }
        }
    }

    private fun generate(base: File, options: RoomRandomizer, playerKey: String?, code: String, expected: String?): File {
        val tmp = File.createTempFile("random-", ".${base.extension}", base.parentFile)
        try {
            when (options.version) {
                1 -> {
                    val bytes = base.readBytes()
                    EmeraldRandomizer.patch(bytes, options.seed, options.wild, options.starters)
                    tmp.writeBytes(bytes)
                }
                2, 3 -> {
                    val encoded = requireNotNull(options.settings)
                    ZxSettings.patch(base, tmp, encoded, options.seedFor(playerKey), code)
                }
                else -> throw IllegalArgumentException("Actualiza Lockemon para jugar esta sala randomizada.")
            }
            val hash = sha1(tmp)
            if (hash == options.originalHash() && options.version == 2 && options.personal) return base
            require(hash != options.originalHash()) { "Elige al menos un cambio compatible con esta edición." }
            require(expected == null || expected == hash) { "La ROM generada difiere de la ROM de la sala." }
            val file = File(base.parentFile, "$hash.${base.extension}")
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return file
        } finally {
            tmp.delete()
        }
    }

    suspend fun preparePersonalRecipe(base: File, options: RoomRandomizer): String = withContext(Dispatchers.IO) {
        require(options.personal)
        val code = verifySource(base, options)
        val trial = File.createTempFile("zx-check-", ".${base.extension}", base.parentFile)
        try {
            ZxSettings.patch(base, trial, requireNotNull(options.settings), options.seed.toLong(), code)
            require(sha1(trial) != options.originalHash()) { "Elige al menos un cambio compatible con esta edición." }
            options.recipeHash()
        } finally {
            trial.delete()
        }
    }

    /** Local-only GB/GBC has no room protocol. Always start from a pinned, unmodified dump. */
    suspend fun randomizeClassic(base: File, seed: Int, settings: String): File = withContext(Dispatchers.IO) {
        require(seed > 0 && base.extension in setOf("gb", "gbc") && base.length() in 512L..0x200000L)
        val hash = sha1(base)
        require(gbRetail[hash] == base.extension) { "Elige un volcado original de GB o GBC." }
        val tmp = File.createTempFile("classic-", ".${base.extension}", base.parentFile)
        try {
            ZxSettings.patch(base, tmp, settings, seed.toLong(), base.extension)
            val outputHash = sha1(tmp)
            require(outputHash != hash) { "La configuración no cambia esta edición." }
            val output = File(base.parentFile, "$outputHash.${base.extension}")
            Files.move(tmp.toPath(), output.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            output
        } finally {
            tmp.delete()
        }
    }

    private fun verifySource(base: File, options: RoomRandomizer): String {
        val ds = base.extension == "nds"
        require(base.extension in setOf("gba", "nds") && base.length() in 512L..(if (ds) 512L else 32L) * 1024 * 1024)
        val hash = options.originalHash()
        require(sha1(base) == hash) { "La ROM original difiere de la elegida para esta sala." }
        if (options.version < 3) {
            require(!ds && base.length() == 0x1000000L)
            return "BPES"
        }
        return requireNotNull((if (ds) zxNds else retail)[hash]) {
            "El randomizador necesita un volcado original sin cifrar del catálogo."
        }
    }

    private fun sha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

internal fun RoomRandomizer.originalHash(): String = when (version) {
    1, 2 -> EmeraldRandomizer.BASE_SHA1
    3 -> requireNotNull(sourceSha1?.takeIf { it.matches(Regex("[0-9a-f]{40}")) }) { "Huella de origen incorrecta." }
    else -> throw IllegalArgumentException("Actualiza Lockemon para jugar esta sala randomizada.")
}

/** Fixed across devices for the same room and player. Older APKs cannot open the recipe as a ROM. */
internal fun RoomRandomizer.recipeHash(): String =
    MessageDigest.getInstance("SHA-1").digest(("lockemon-zx:$version:$seed:$seedMode:$settings" +
        if (version == 3) ":${originalHash()}" else "").toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun RoomRandomizer.seedFor(playerKey: String?): Long {
    if (!personal) return seed.toLong()
    require(!playerKey.isNullOrBlank()) { "Falta identificar el jugador de esta sala." }
    val digest = MessageDigest.getInstance("SHA-256").digest("${recipeHash()}:$playerKey".toByteArray())
    return java.nio.ByteBuffer.wrap(digest).long
}
