package dev.lockemon.game

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream
import kotlin.test.*
import org.junit.Test

class GalarModTest {
    // Synthetic five-gift archive generated independently with FlatBuffers 25.2.10.
    private val sample = ("0c00000000000600080004000600000004000000050000005c00000034000000" +
        "240000001400000004000000d0ffffff0000000530030000dcffffff00000005" +
        "2d030000e8ffffff0000000585000000f4ffffff000000053400000018000c00" +
        "000000000000000000000000000000000700080018000000000000052a030000")
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test fun changesOnlyThreeGiftsAndRoutesToTheChosenTitle() {
        val original = sample.copyOf()
        fun generate(seed: Int) = GalarMod.create(sample.inputStream(), seed)
        val mod = generate(47)
        assertEquals(3, mod.starters.distinct().size)
        assertEquals(mod.starters, generate(47).starters)
        assertNotEquals(mod.starters, generate(48).starters)
        for ((edition, id) in listOf(GalarEdition.SWORD to "0100ABF008968000", GalarEdition.SHIELD to "01008DB008C2C000")) {
            val out = ByteArrayOutputStream()
            mod.export(edition, out)
            ZipInputStream(out.toByteArray().inputStream()).use { zip ->
                assertEquals("$id/Lockemon/romfs/bin/script_event_data/add_poke.bin", zip.nextEntry.name)
                val bytes = zip.readBytes()
                val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                assertEquals(mod.starters, listOf(124, 64, 52).map { b.getInt(it) })
                b.putInt(124, 810).putInt(64, 813).putInt(52, 816)
                assertContentEquals(original, bytes)
                assertNull(zip.nextEntry)
            }
        }
        assertContentEquals(original, sample)
    }

    @Test fun refusesTruncationForgedOffsetsUnexpectedGiftsAndAliasedTables() {
        fun reject(data: ByteArray) {
            assertFailsWith<IllegalArgumentException> { GalarMod.create(data.inputStream(), 1) }
        }
        for (size in sample.indices) reject(sample.copyOf(size))
        for ((offset, value) in listOf(0 to Int.MAX_VALUE, 20 to Int.MAX_VALUE, 28 to 88, 44 to Int.MIN_VALUE,
            124 to 52, 64 to 0, 52 to 999)) {
            reject(ByteBuffer.wrap(sample.copyOf()).order(ByteOrder.LITTLE_ENDIAN).putInt(offset, value).array())
        }
        reject(sample.copyOf(262145))
        assertFailsWith<IllegalArgumentException> { GalarMod.create(sample.inputStream(), 0) }
    }
}
