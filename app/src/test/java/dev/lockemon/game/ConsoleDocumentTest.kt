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
