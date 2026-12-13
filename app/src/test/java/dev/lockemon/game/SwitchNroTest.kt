package dev.lockemon.game

import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*
import org.junit.Test

class SwitchNroTest {
    @Test fun demoIsSwitchHomebrewAndRequiresTheWholeImage() {
        val demo = switchDemo()
        assertFailsWith<IllegalArgumentException> {
            inspectConsole("test", "demo.NRO", demo.size.toLong(), demo.inputStream())
        }
        val document = inspectConsole("test", "demo.NRO", demo.size.toLong(), demo.inputStream(), allowNro = true)
        assertEquals("Homebrew", document.kind)
        assertEquals("Switch", document.platform)
        assertNull(document.galar)
        assertFailsWith<EOFException> { readNro(demo.inputStream(0, demo.size - 1), null) }
        assertFailsWith<IllegalArgumentException> { readNro((demo + 1.toByte()).inputStream(), null) }
        assertFailsWith<IllegalArgumentException> { readNro(demo.inputStream(), Long.MAX_VALUE) }
    }

    @Test fun rejectsOverlappingSegmentsAndUnboundedMemoryBeforeAllocation() {
        for ((offset, value) in listOf(16 to 0, 24 to Int.MAX_VALUE, 32 to 1, 36 to 0,
            40 to 0, 44 to -1, 48 to 16384, 52 to 4095, 56 to Int.MAX_VALUE)) {
            val image = switchDemo()
            ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN).putInt(offset, value)
            assertFailsWith<IllegalArgumentException>("offset $offset") { readNro(image.inputStream(), null) }
        }
    }

    @Test fun failureNeverLooksLikeGuestSuccess() {
        assertTrue(describeNro(byteArrayOf(0, 54)).endsWith("\n6"))
        for (error in 1..5) assertFalse(describeNro(byteArrayOf(error.toByte(), 54)).contains('6'))
        assertFalse(describeNro(byteArrayOf()).contains("Salida"))
    }
}
