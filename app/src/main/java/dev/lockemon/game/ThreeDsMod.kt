package dev.lockemon.game

import com.dabomstew.pkrandom.FileFunctions
import com.dabomstew.pkrandom.Randomizer
import com.dabomstew.pkrandom.romhandlers.Gen6RomHandler
import com.dabomstew.pkrandom.romhandlers.Gen7RomHandler
import dev.lockemon.ui.sala.RandomPreset
import java.io.*
import java.security.MessageDigest
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal enum class ThreeDsBase(val size: Long, val sha: String, val titleId: String) {
    ALPHA(1901106176, "1eae80b1c1bafc3dd1d59527e5410eade0363c832b76b2290a8b9ffe28f4ef5a", "000400000011C500"),
    MOON(3706168256, "4f37d212f1bb4c9e145eec187ae0926ebcde8dfbb1cf8904944a5d02d60d9d0d", "00040000001B5100"),
}

internal object ThreeDsMod {
    fun prepare(input: InputStream, file: File, progress: (Long) -> Unit): ThreeDsBase {
        val digest = MessageDigest.getInstance("SHA-256")
        val limit = ThreeDsBase.entries.maxOf { it.size }
        var total = 0L
        val buf = ByteArray(256 * 1024)
        file.outputStream().use { out ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                require(n > 0 && total <= limit)
                digest.update(buf, 0, n)
                out.write(buf, 0, n)
                progress(total)
            }
        }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        return requireNotNull(ThreeDsBase.entries.find { it.size == total && it.sha == sha })
    }

    fun generate(game: ThreeDsBase, source: File, folder: File, seed: Int, preset: RandomPreset) {
        require(seed > 0 && source.length() == game.size)
        synchronized(ZxSettings) {
            val sink = object : OutputStream() {
                override fun write(b: Int) = Unit
                override fun write(b: ByteArray, off: Int, len: Int) = Unit
            }
            PrintStream(sink).use { log ->
                val rng = Random(seed.toLong())
                val rom = when (game) {
                    ThreeDsBase.ALPHA -> Gen6RomHandler(rng, log)
                    ThreeDsBase.MOON -> Gen7RomHandler(rng, log)
                }
                try {
                    check(rom.loadRom(source.absolutePath) && rom.isRomValid()) { "Invalid game" }
                    val settings = classicSettings(preset)
                    settings.setRomName(rom.getROMName())
                    settings.tweakForRom(rom)
                    settings.setCustomNames(FileFunctions.getCustomNames())
                    val bundle = ResourceBundle.getBundle("com.dabomstew.pkrandom.newgui.Bundle", Locale.ROOT)
                    Randomizer(settings, rom, bundle, true).randomize(folder.absolutePath, log, seed.toLong())
                } finally {
                    rom.dispose()
                }
            }
        }
    }

    fun pack(game: ThreeDsBase, folder: File, output: OutputStream) {
        val files = folder.walkTopDown().filter { it.isFile }.sortedBy { it.path }.toList()
        check(files.isNotEmpty())
        ZipOutputStream(output.buffered()).use { zip ->
            for (file in files) {
                val path = file.relativeTo(folder).invariantSeparatorsPath
                check(file.length() > 0 && path.startsWith(game.titleId + "/", ignoreCase = true))
                zip.putNextEntry(ZipEntry(game.titleId + "/" + path.substringAfter('/')).apply { time = 0 })
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
