package dev.lockemon.game

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class ConsoleDocumentTest {
    @Test fun distinguishesCartridgesAndRejectsRenamedOrTruncatedFiles() {
        val image = ByteArray(513)
        "NCSD".toByteArray().copyInto(image, 256)
        fun inspect(ext: String, size: Long = 513) = inspectConsole("test", "Game.$ext", size, image.inputStream())
        assertEquals("3DS", inspect("3DS").platform)
        assertFailsWith<IllegalArgumentException> { inspect("xci") }
        assertFailsWith<IllegalArgumentException> { inspect("cci", 512) }
        "HEAD".toByteArray().copyInto(image, 256)
        assertEquals("Switch", inspect("xci").platform)
        assertNull(inspect("xci").galar)
    }

    @Test fun rejectsOversizedIndexesAndOutOfBoundsContent() {
        val buffer = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("PFS0".toByteArray()).putInt(Int.MAX_VALUE).putInt(24)
        fun inspect() = inspectConsole("test", "Game.nsp", 1024, buffer.array().inputStream())
        assertFailsWith<IllegalArgumentException> { inspect() }
        buffer.putInt(4, 1).putLong(24, 961).position(40)
        buffer.put("test.nca".toByteArray())
        assertFailsWith<IllegalArgumentException> { inspect() }
        buffer.putLong(24, 960)
        assertEquals("Paquete", inspect().kind)
        buffer.putInt(32, -1)
        assertFailsWith<IllegalArgumentException> { inspect() }
    }

    @Test fun identifies3dsGenerationsAndUpdatesFromTitleMetadata() {
        val bytes = ByteBuffer.allocate(10000).order(ByteOrder.LITTLE_ENDIAN)
        fun inspect(ext: String) = inspectConsole("test", "Game.$ext", 10000, bytes.array().inputStream())
        bytes.putInt(0, 0x2020).putInt(8, 41).putInt(12, 45).putInt(16, 512).putLong(24, 64)
        val tmd = 0x2040 + 128
        bytes.order(ByteOrder.BIG_ENDIAN).putInt(tmd, 0x10004).putLong(tmd + 0x18c, 0x4000e001b5100L)
        assertEquals("Actualización", inspect("cia").kind)
        assertEquals(7, inspect("cia").generation)
        bytes.order(ByteOrder.LITTLE_ENDIAN).putLong(0x118, 0x4000000055e00L)
        "NCCH".toByteArray().copyInto(bytes.array(), 256)
        assertEquals(6, inspect("cxi").generation)
        "NCSD".toByteArray().copyInto(bytes.array(), 256)
        bytes.putLong(0x108, 0x40000001b5100L)
        assertEquals(7, inspect("cci").generation)
    }

    @Test fun mixedPackagesRemainAvailableForTheDiaryRegardlessOfOrder() {
        val game = "0100abf008968000".padEnd(32, '0') + ".tik"
        val update = "0100abf008968800".padEnd(32, '0') + ".tik"
        for (files in listOf(listOf(game, update), listOf(update, game))) {
            val names = (files + "test.nca").joinToString("\u0000", postfix = "\u0000").toByteArray()
            val b = ByteBuffer.allocate(88 + names.size).order(ByteOrder.LITTLE_ENDIAN)
            b.put("PFS0".toByteArray()).putInt(3).putInt(names.size)
            for (i in 0..2) b.putLong(16 + i * 24, i.toLong()).putLong(24 + i * 24, 1).putInt(32 + i * 24, i * 37)
            names.copyInto(b.array(), 88)
            val item = inspectConsole("test", "Game.nsp", 512, b.array().inputStream())
            assertEquals("Paquete", item.kind)
            assertEquals(8, item.generation)
            assertEquals(GalarEdition.SWORD, item.galar)
            val old = item.copy(generation = null, galar = null)
            assertTrue(old.matchesLink(item))
            assertFalse(old.matchesLink(item.copy(uri = "other")))
            assertFalse(old.matchesLink(item.copy(kind = "DLC")))
            val shield = String(names).replace("0100abf008968", "01008db008c2c")
            shield.toByteArray().copyInto(b.array(), 88)
            val linked = inspectConsole("test", "Game.nsp", 512, b.array().inputStream())
            assertEquals(GalarEdition.SHIELD, linked.galar)
            assertFalse(item.matchesLink(linked))
        }
    }

    @Test fun classifiesLocalSamplesWithoutCopyingPayloads() {
        val dir = System.getenv("LOCKEMON_TEST_CONSOLES")
        assumeTrue(dir != null)
        val items = File(requireNotNull(dir)).listFiles().orEmpty().map { file ->
            file.inputStream().use { inspectConsole("test", file.name, file.length(), it) }
        }
        assertEquals(setOf("3DS", "Switch"), items.map { it.platform }.toSet())
        println(items.groupingBy { "${it.platform} ${it.generation} ${it.kind}" }.eachCount())
    }
}
