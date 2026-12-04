package dev.lockemon.gen3

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections
import java.util.Random

/**
 * Changes encounter species and starters in a Spanish BPES revision 0 copy.
 * Offsets were verified against that revision. The caller verifies the base SHA-1.
 */
object EmeraldRandomizer {
    const val BASE_SHA1 = "fe1558a3dcb0360ab558969e09b690888b846dd9"
    const val VERSION = 1
    private const val ROM_SIZE = 0x1000000
    private const val GBA_BASE = 0x08000000
    private const val STARTERS = 0x5B49FC
    private const val TMHM_COMPATIBILITY = 0x324B54
    private const val ENCOUNTERS = 0x5563A4
    private const val MAP_COUNT = 124
    private val slotsByMethod = intArrayOf(12, 5, 5, 10)
    // Base forms with ordinary level-up moves that can fight from level 5.
    private val starterPool = listOf(1, 4, 7, 152, 155, 158, 277, 280, 283, 16, 29, 32, 60, 69, 92, 111)

    fun patch(bytes: ByteArray, seed: Int, wild: Boolean, starters: Boolean) {
        require(bytes.size == ROM_SIZE && seed > 0 && (wild || starters))
        val rom = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val starterOffsets = List(3) { STARTERS + it * 2 }
        require(starterOffsets.map { rom.word(it) } == listOf(277, 280, 283))
        if (wild) {
            val tables = slotsByMethod.indices.map { method -> encounterSlots(rom, method) }
            val replacements = tables.mapIndexed { method, offsets ->
                val species = offsets.map { rom.word(it) }.distinct().sorted()
                val random = Random(seed.toLong() xor (0x4C4F434BL + method))
                // Match field-move compatibility so every slot retains its progression utility.
                species.groupBy { (rom.word(TMHM_COMPATIBILITY + it * 8 + 6) shr 2) and 0xFF }
                    .values.flatMap { group ->
                        val shuffled = group.toMutableList()
                        Collections.shuffle(shuffled, random)
                        group.zip(shuffled)
                    }.toMap()
            }
            // Read shared tables before writing. A slot referenced twice gets one replacement.
            val changes = sortedMapOf<Int, Int>()
            tables.forEachIndexed { method, offsets ->
                offsets.forEach { offset -> changes.putIfAbsent(offset, replacements[method].getValue(rom.word(offset))) }
            }
            changes.forEach { (offset, species) -> rom.putShort(offset, species.toShort()) }
        }
        if (starters) {
            val pool = starterPool.toMutableList()
            Collections.shuffle(pool, Random(seed.toLong() xor 0x454D4552L))
            starterOffsets.forEachIndexed { index, offset -> rom.putShort(offset, pool[index].toShort()) }
        }
    }

    private fun encounterSlots(rom: ByteBuffer, method: Int): Set<Int> = buildSet {
        require(rom.word(ENCOUNTERS + MAP_COUNT * 20) == 0xFFFF)
        val count = slotsByMethod[method]
        repeat(MAP_COUNT) { index ->
            val header = ENCOUNTERS + index * 20
            val pointer = rom.getInt(header + 4 + method * 4)
            if (pointer != 0) {
                val info = pointer - GBA_BASE
                require(info in 0..ROM_SIZE - 8 && info % 4 == 0)
                val table = rom.getInt(info + 4) - GBA_BASE
                require(table in 0..ROM_SIZE - count * 4 && table % 4 == 0)
                repeat(count) { slot ->
                    val offset = table + slot * 4
                    val min = rom[offset].toInt() and 0xFF
                    val max = rom[offset + 1].toInt() and 0xFF
                    val species = rom.word(offset + 2)
                    require(min in 1..max && max <= 100 && (species in 1..251 || species in 277..411))
                    add(offset + 2)
                }
            }
        }
        require(isNotEmpty())
    }

    private fun ByteBuffer.word(offset: Int) = getShort(offset).toInt() and 0xFFFF
}
