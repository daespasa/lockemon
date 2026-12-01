package dev.lockemon.game

import dev.lockemon.gen3.SaveFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Una ranura con catorce secciones vacías. Todos los checksums valen cero.
internal fun sram(index: Int): ByteArray {
    val buffer = ByteBuffer.allocate(SaveFile.SRAM_SIZE).order(ByteOrder.LITTLE_ENDIAN)
    repeat(14) { section ->
        val footer = section * 0x1000 + 0xff4
        buffer.putShort(footer, section.toShort())
        buffer.putInt(footer + 4, 0x08012025)
        buffer.putInt(footer + 8, index)
    }
    return buffer.array()
}
