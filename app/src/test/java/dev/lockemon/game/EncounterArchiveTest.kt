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
