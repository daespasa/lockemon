package dev.lockemon.game

import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Random

internal class PaldeaMod private constructor(val changes: Int, val fingerprint: String, val filename: String, private val data: ByteArray) : SwitchMod {
    fun export(output: OutputStream) = output.write(data)

    companion object {
        fun create(input: InputStream, seed: Int): PaldeaMod {
            require(seed > 0)
            val bytes = readSwitchTable(input, 4 * 1024 * 1024)
            val fingerprint = MessageDigest.getInstance("SHA-256").digest(bytes).take(8)
                .joinToString("") { "%02x".format(it) }
            val reader = SwitchArchive(bytes)
            val rng = Random(seed.toLong())
            var changes = 0
            for (positions in reader.wildGroups()) {
                val originals = positions.map { reader.buffer.getShort(it) }
                if (originals.distinct().size < 2) continue
                val shuffled = originals.toMutableList()
                java.util.Collections.shuffle(shuffled, rng)
                if (originals == shuffled) java.util.Collections.rotate(shuffled, 1)
                positions.forEachIndexed { index, offset ->
                    if (originals[index] != shuffled[index]) {
                        reader.buffer.putShort(offset, shuffled[index])
                        changes++
                    }
                }
            }
            require(changes > 0)
            return PaldeaMod(changes, fingerprint, "Paldea-Lockemon-$seed.bin", bytes)
        }
    }
}
