package dev.lockemon.game

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
internal class GalarMod private constructor(val starters: List<Int>, private val data: ByteArray) {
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
            708, 712, 714, 736, 742, 749, 751, 753, 755, 759, 761, 767, 782, 819, 821,
            824, 827, 829, 831, 833, 835, 837, 840, 843, 846, 848, 850, 854, 856, 859, 872, 878, 885)

        fun create(input: InputStream, seed: Int): GalarMod {
            require(seed > 0)
            val out = ByteArrayOutputStream()
            val block = ByteArray(4096)
            while (true) {
                val n = input.read(block)
                if (n == -1) break
                require(n > 0 && n <= LIMIT - out.size())
                out.write(block, 0, n)
            }
            val data = out.toByteArray()
            val table = GiftArchive(data)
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

// Read only the FlatBuffers subset used by EncounterGiftArchive. Every offset is
// bounded before arithmetic. Shared vtables are legal, overlapping objects are not.
private class GiftArchive(data: ByteArray) {
    val buffer: ByteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
    private val regions = mutableListOf<IntRange>()
    private val vtables = mutableSetOf<Int>()

    private fun claim(start: Int, size: Int) {
        require(start >= 0 && size > 0 && start <= buffer.limit() - size)
        val range = start until start + size
        require(regions.none { start <= it.last && it.first <= range.last })
        regions += range
    }

    private fun pointer(pos: Int): Int {
        require(pos % 4 == 0 && pos in 0..buffer.limit() - 4)
        val offset = buffer.getInt(pos)
        require(offset in 4..buffer.limit() - pos - 4 && offset % 4 == 0)
        return pos + offset
    }

    private fun fields(pos: Int, widths: List<Int>): List<Int> {
        val delta = buffer.getInt(pos)
        require(delta in (pos - buffer.limit() + 4)..pos)
        val vt = pos - delta
        val length = buffer.getShort(vt).toInt()
        val size = buffer.getShort(vt + 2).toInt()
        require(vt % 2 == 0 && length % 2 == 0 && length in 4..4 + widths.size * 2 && size >= 4)
        if (vtables.add(vt)) claim(vt, length)
        claim(pos, size)
        val used = mutableSetOf<Int>()
        return widths.mapIndexed { i, width ->
            val offset = if (4 + 2 * i < length) buffer.getShort(vt + 4 + 2 * i).toInt() else 0
            if (offset == 0) 0 else {
                require(offset in 4..size - width && (pos + offset) % width == 0)
                for (j in offset until offset + width) require(used.add(j))
                pos + offset
            }
        }
    }

    fun starters(): List<Int> {
        claim(0, 4)
        val root = fields(pointer(0), listOf(4)).single()
        require(root != 0)
        val vector = pointer(root)
        val count = buffer.getInt(vector)
        require(count in 5..512)
        claim(vector, 4 + count * 4)
        val widths = listOf(4,1,1,4,1,8,1,4,1,4,1,1,2,1,1,8,4,4,4,1,1,1,1,1,1,1,4,4)
        val gifts = List(count) { fields(pointer(vector + 4 + it * 4), widths) }
        return listOf(0 to 810, 3 to 813, 4 to 816).map { (index, species) ->
            val gift = gifts[index]
            require(gift[9] != 0 && buffer.getInt(gift[9]) == species)
            require(gift[1] == 0 || buffer.get(gift[1]).toInt() == 0)
            require(gift[8] != 0 && buffer.get(gift[8]).toInt() == 5)
            gift[9]
        }
    }
}
