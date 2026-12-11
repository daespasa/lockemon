package dev.lockemon.game

import android.content.Context
import android.util.AtomicFile
import com.swordfish.libretrodroid.Variable
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.nds.Gen5Edition
import dev.lockemon.nds.NdsEdition
import java.io.File
import java.io.InputStream

internal fun ndsEdition(game: String): NdsEdition? {
    if (game == "boundless-b2") return Gen5Edition.BOUNDLESS_BLACK_2
    if (!game.matches(Regex("(ADA|APA|CPU|IPK|IPG|IRB|IRA|IRE|IRD)[DEFIJKOPS]"))) return null
    return when (game.take(3)) {
        "ADA" -> Gen4Edition.DIAMOND
        "APA" -> Gen4Edition.PEARL
        "CPU" -> Gen4Edition.PLATINUM
        "IPK" -> Gen4Edition.HEART_GOLD
        "IPG" -> Gen4Edition.SOUL_SILVER
        "IRB" -> Gen5Edition.BLACK
        "IRA" -> Gen5Edition.WHITE
        "IRE" -> Gen5Edition.BLACK_2
        "IRD" -> Gen5Edition.WHITE_2
        else -> null
    }
}

internal enum class NdsSystemFile(val filename: String, val sizes: Set<Int>) {
    ARM7("bios7.bin", setOf(16 * 1024)),
    ARM9("bios9.bin", setOf(4 * 1024)),
    FIRMWARE("firmware.bin", setOf(128 * 1024, 256 * 1024, 512 * 1024)),
}

internal class NdsSystem(val directory: File) {
    constructor(context: Context) : this(File(context.noBackupFilesDir, "nds-system"))

    fun installed(): Set<NdsSystemFile> = NdsSystemFile.entries.filterTo(mutableSetOf()) { type ->
        val file = File(directory, type.filename)
        file.isFile && type.sizes.any { file.length() == it.toLong() }
    }

    fun ready(): Boolean = installed().size == NdsSystemFile.entries.size

    fun install(type: NdsSystemFile, input: InputStream) {
        val bytes = input.use { it.readBounded(type.sizes.max()) }
        require(bytes.size in type.sizes) {
            val expected = type.sizes.sorted().joinToString(" / ") { "${it / 1024}" }
            "Tamaño incorrecto para ${type.filename}. Se esperaba $expected KiB."
        }
        val file = AtomicFile(File(directory, type.filename))
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (e: Throwable) {
            file.failWrite(output)
            throw e
        }
    }

    fun clear() {
        for (type in NdsSystemFile.entries) AtomicFile(File(directory, type.filename)).delete()
    }

    private fun InputStream.readBounded(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() <= max) {
            val count = read(buffer, 0, minOf(buffer.size, max + 1 - out.size()))
            if (count < 0) break
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}

internal fun ndsVariables(native: Boolean): Array<Variable> = arrayOf(
    Variable("melonds_console_mode", "ds"),
    Variable("melonds_boot_mode", "direct"),
    Variable("melonds_render_mode", "software"),
    Variable("melonds_screen_layout1", "top-bottom"),
    Variable("melonds_screen_gap", "0"),
    Variable("melonds_touch_mode", "touch"),
    Variable("melonds_mic_input", "silence"),
    Variable("melonds_network_mode", "disabled"),
    Variable("melonds_sysfile_mode", if (native) "native" else "builtin"),
    Variable("melonds_firmware_nds_path", "firmware.bin"),
)
