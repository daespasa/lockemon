package dev.lockemon.game

import android.util.AtomicFile
import java.io.File
import java.io.IOException

private const val SRAM = 32768

internal fun ByteArray.validClassicSave(color: Boolean): Boolean {
    if (size !in SRAM..(SRAM + 512)) return false
    fun u(i: Int) = this[i].toInt() and 255
    fun party(i: Int): Boolean {
        val n = u(i)
        return n <= 6 && u(i + 1 + n) == 255 && (1..n).all { u(i + it) in 1..254 }
    }
    fun gen1(team: Int, checksum: Int) = party(team) &&
        ((0x2598 until checksum).sumOf { u(it) }.inv() and 255) == u(checksum)
    fun gen2(team: Int, last: Int, checksum: Int) = party(team) &&
        ((0x2009..last).sumOf { u(it) } and 65535) == u(checksum) + 256 * u(checksum + 1)
    return if (color) {
        gen2(0x288A, 0x2D68, 0x2D69) || gen2(0x2865, 0x2B82, 0x2D0D) ||
            gen2(0x283E, 0x2C8B, 0x2D0D) || gen2(0x281A, 0x2AE2, 0x2D0D)
    } else gen1(0x2F2C, 0x3523) || gen1(0x2ED5, 0x3594)
}

private fun AtomicFile.backup() = AtomicFile(File(baseFile.path + ".prev"))
private val AtomicFile.color get() = baseFile.name.endsWith(".gbc.sav")

internal fun readClassicSave(file: AtomicFile): ByteArray? {
    val candidates = listOf(file, file.backup()).filter { hasLocalSave(it.baseFile) }
    if (candidates.isEmpty()) return null
    var failure: IOException? = null
    for (candidate in candidates) {
        try {
            val data = candidate.readFully()
            if (data.validClassicSave(file.color)) return data
        } catch (e: IOException) {
            failure = e
        }
    }
    throw IOException("No hay una copia válida de la partida clásica", failure)
}

internal fun writeClassicSave(file: AtomicFile, bytes: ByteArray): Boolean {
    if (!bytes.validClassicSave(file.color)) return false
    if (hasLocalSave(file.baseFile)) {
        val old = file.readFully()
        // The RTC footer can change on each poll without an in-game save.
        if (old.size in SRAM..(SRAM + 512) && (0 until SRAM).all { old[it] == bytes[it] }) return false
        if (old.validClassicSave(file.color)) writeAtomic(file.backup(), old)
    }
    writeAtomic(file, bytes)
    return true
}
