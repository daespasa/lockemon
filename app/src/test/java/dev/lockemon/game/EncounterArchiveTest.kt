package dev.lockemon.game

import com.dabomstew.pkrandom.ctr.EncounterArchive
import com.dabomstew.pkrandom.ctr.RomfsFile
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncounterArchiveTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun literalBlocksRoundTripAcrossFlagBoundaries() {
        val codec = cuecompressors.BLZCoder(null)
        for (size in listOf(0, 1, 7, 8, 9, 4097)) {
            val input = kotlin.random.Random(9).nextBytes(size)
            val encoded = codec.BLZ_EncodePub(input, false, false, "GARC")
            assertContentEquals(input, codec.BLZ_DecodePub(encoded, "GARC"), "size=$size")
        }
    }

    @Test fun compressedTablesCanShrinkAndUseArchivePadding() {
        val original = temp.newFile()
        val out = temp.newFile()
        val before = ByteArray(4096).also { kotlin.random.Random(9).nextBytes(it) }
        val encoded = cuecompressors.BLZCoder(null).BLZ_EncodePub(before, false, false, "GARC")
        val span = (encoded.size + 127) / 128 * 128
        val data = ByteBuffer.allocate(92 + span).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0, 0x47415243)
            putShort(10, 0x600)
            putInt(16, 92)
            putInt(20, capacity())
            putInt(32, 128)
            putInt(40, 16)
            putShort(46, -1)
            position(60)
            putInt(1).putInt(1).putInt(0).putInt(span).putInt(encoded.size)
            position(92)
            put(encoded)
        }.array()
        original.writeBytes(data)
        val after = ByteArray(160) { (it % 9).toByte() }
        RandomAccessFile(original, "r").use { file ->
            val archive = EncounterArchive(file, RomfsFile(null).apply { size = data.size })
            assertContentEquals(before, archive.getFile(0))
            archive.setFile(0, after)
            archive.write(out)
        }
        val h = ByteBuffer.wrap(out.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(out.length().toInt(), h.getInt(20))
        assertEquals(128, h.getInt(24))
        assertEquals(h.getInt(76), h.getInt(28))
        assertEquals(-1, h.get(h.capacity() - 1).toInt())
        RandomAccessFile(out, "r").use { file ->
            val archive = EncounterArchive(file, RomfsFile(null).apply { size = out.length().toInt() })
            assertContentEquals(after, archive.getFile(0))
        }
    }

    @Test fun expandingAnEncounterPreservesAdjacentDataAndRebuildsOffsets() {
        val original = temp.newFile()
        val out = temp.newFile()
        val data = ByteBuffer.allocate(120).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0, 0x47415243)
            putShort(10, 0x600)
            putInt(16, 112)
            putInt(20, 120)
            putInt(32, 4)
            putInt(40, 20)
            putInt(64, 2)
            position(68)
            putInt(1).putInt(0).putInt(4).putInt(4)
            putInt(1).putInt(4).putInt(8).putInt(4)
            position(112)
            put("abcdefgh".toByteArray())
        }.array()
        original.writeBytes(data)
        RandomAccessFile(original, "r").use { file ->
            val archive = EncounterArchive(file, RomfsFile(null).apply { size = data.size })
            archive.setFile(0, "longer".toByteArray())
            archive.write(out)
        }
        assertContentEquals(data, original.readBytes())
        assertEquals(124, out.length())
        RandomAccessFile(out, "r").use { file ->
            val archive = EncounterArchive(file, RomfsFile(null).apply { size = out.length().toInt() })
            assertEquals("longer", String(archive.getFile(0)))
            assertEquals("efgh", String(archive.getFile(1)))
        }
    }
}
