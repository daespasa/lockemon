package dev.lockemon.game

import java.io.InputStream
import java.io.OutputStream
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal enum class GalarEdition(val title: String, val id: String) {
    SWORD("Espada", "0100ABF008968000"),
    SHIELD("Escudo", "01008DB008C2C000");

    companion object {
        fun fromId(id: String) = entries.find {
            val base = it.id.toLong(16)
            val value = id.toLongOrNull(16)
            value == base || value == base + 0x800 || value == base + 0x1001 || value == base + 0x1002
        }
    }
}

/** Original base-game species with a standard form and early level-up moves. */
internal class GalarMod private constructor(val starters: List<Int>, private val data: ByteArray) : SwitchMod {
    fun export(edition: GalarEdition, output: OutputStream) {
        ZipOutputStream(output.buffered()).use { zip ->
            val path = "${edition.id}/Lockemon/romfs/bin/script_event_data/add_poke.bin"
            zip.putNextEntry(ZipEntry(path).apply { time = 0 })
            zip.write(data)
            zip.closeEntry()
        }
    }

    companion object {
        private const val LIMIT = 256 * 1024
        private val pool = listOf(4, 10, 25, 37, 58, 66, 92, 95, 98, 111, 133, 163, 170, 172, 175,
            177, 194, 220, 246, 270, 273, 278, 280, 290, 309, 320, 328, 341, 343, 355,
            361, 406, 415, 420, 425, 434, 436, 447, 449, 451, 453, 459, 509, 517, 519, 524,
            527, 532, 535, 557, 559, 568, 572, 574, 577, 582, 588, 592, 595, 597, 607,
            610, 613, 616, 633, 659, 674, 677, 682, 684, 686, 688, 694, 701, 704,
            708, 712, 714, 736, 742, 749, 751, 755, 759, 761, 767, 782, 819, 821,
            824, 827, 829, 831, 833, 835, 837, 840, 843, 846, 848, 850, 854, 856, 859, 872, 878, 885)

        fun create(input: InputStream, seed: Int): GalarMod {
            require(seed > 0)
            val data = readSwitchTable(input, LIMIT)
            val table = SwitchArchive(data)
            val positions = table.starters()
            val options = pool.toMutableList()
            val random = Random(seed.toLong())
            val choices = positions.map { offset ->
                options.removeAt(random.nextInt(options.size)).also { table.buffer.putInt(offset, it) }
            }
            return GalarMod(choices, data)
        }
    }
}
