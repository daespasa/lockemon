package dev.lockemon.gen3

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

class EmeraldRandomizerTest {
    @Test
    fun changesOnlySpeciesAndRejectsBrokenTables() {
        val bytes = ByteArray(0x1000000)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val headers = 0x5563A4
        buffer.putShort(headers + 124 * 20, -1)
        listOf(277, 280, 283).forEachIndexed { index, id -> buffer.putShort(0x5B49FC + index * 2, id.toShort()) }
        intArrayOf(12, 5, 5, 10).forEachIndexed { method, count ->
            val info = 0x1000 + method * 8
            val table = 0x1200 + method * 48
            buffer.putInt(headers + 4 + method * 4, 0x08000000 + info)
            buffer.putInt(info + 4, 0x08000000 + table)
            repeat(count) { slot ->
                val offset = table + slot * 4
                buffer.put(offset, 3)
                buffer.put(offset + 1, 5)
                buffer.putShort(offset + 2, (slot + 1).toShort())
            }
        }
        val original = bytes.copyOf()
        val second = bytes.copyOf()
        EmeraldRandomizer.patch(bytes, 22, wild = true, starters = true)
        EmeraldRandomizer.patch(second, 22, wild = true, starters = true)
        assertContentEquals(bytes, second)
        assertFalse(bytes.contentEquals(original))
        assertEquals(3, buffer[0x1200].toInt())
        assertEquals(5, buffer[0x1201].toInt())
        assertEquals((1..12).toSet(), (0 until 12).map { buffer.getShort(0x1202 + it * 4).toInt() }.toSet())
        original[0x1200] = 0
        assertFailsWith<IllegalArgumentException> { EmeraldRandomizer.patch(original, 22, wild = true, starters = false) }
    }

    @Test
    fun spanishBaseRomProducesReproducibleDifferentRooms() {
        val path = System.getenv("LOCKEMON_TEST_ROM")
        assumeTrue("Añade LOCKEMON_TEST_ROM para probar BPES real", !path.isNullOrBlank())
        val original = File(requireNotNull(path)).readBytes()
        assertEquals(EmeraldRandomizer.BASE_SHA1,
            MessageDigest.getInstance("SHA-1").digest(original).joinToString("") { "%02x".format(it) })
        fun make(seed: Int) = original.copyOf().also { EmeraldRandomizer.patch(it, seed, wild = true, starters = true) }
        val first = make(245)
        assertContentEquals(first, make(245))
        assertFalse(first.contentEquals(make(8245)))
        assertFalse(first.contentEquals(original))
        val wildOnly = original.copyOf().also { EmeraldRandomizer.patch(it, 245, wild = true, starters = false) }
        assertTrue(original.copyOfRange(0x5B49FC, 0x5B4A02).contentEquals(wildOnly.copyOfRange(0x5B49FC, 0x5B4A02)))
    }
}
