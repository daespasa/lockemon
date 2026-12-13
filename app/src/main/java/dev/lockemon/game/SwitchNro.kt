package dev.lockemon.game

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal const val NRO_LIMIT = 192 * 1024

internal fun readNro(source: InputStream, size: Long?): ByteArray {
    val input = DataInputStream(source)
    val header = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN)
    input.readFully(header.array())
    require(header.getInt(16) == 0x304f524e) // NRO0
    val length = header.getInt(24)
    require(length in 4096..NRO_LIMIT && (size == null || size == length.toLong()))
    var end = 0
    for (offset in listOf(32, 40, 48)) {
        val bytes = header.getInt(offset + 4)
        require(header.getInt(offset) == end && bytes in 0..length - end && bytes % 4096 == 0)
        end += bytes
        require(end > 0)
    }
    require(end == length && header.getInt(56) in 0..NRO_LIMIT)
    return header.array().copyOf(length).also {
        input.readFully(it, 128, length - 128)
        require(input.read() == -1)
    }
}

// Standalone AArch64 NRO. Compute the digit 6 by summing 3+2+1, then print it via Horizon.
internal fun switchDemo(): ByteArray {
    val image = ByteBuffer.allocate(12288).order(ByteOrder.LITTLE_ENDIAN)
    image.putInt(0, 0x14000020) // b 0x80
    image.putInt(16, 0x304f524e)
    image.putInt(24, image.capacity())
    repeat(3) { image.putInt(32 + 8 * it, 4096 * it).putInt(36 + 8 * it, 4096) }
    image.position(128)
    image.putInt(0x1000fc00) // adr x0, 0x2000
    image.putInt(0x52800602) // mov w2, #'0'
    image.putInt(0x52800063) // mov w3, #3
    image.putInt(0x0b030042) // add w2, w2, w3
    image.putInt(0x71000463) // subs w3, w3, #1
    image.putInt(0x54ffffc1) // b.ne -8
    image.putInt(0x39000002) // strb w2, [x0]
    image.putInt(0x52800021) // mov w1, #1
    image.putInt(0xd40004e1.toInt()) // svcOutputDebugString
    image.putInt(0xd40000e1.toInt()) // svcExitProcess
    return image.array()
}

internal fun describeNro(result: ByteArray): String = when (result.firstOrNull()?.toInt()) {
    0 -> {
        val text = result.decodeToString(1).filter { it == '\n' || it in ' '..'~' }
        if (text.isBlank()) "Programa finalizado sin texto." else "Salida del programa\n$text"
    }
    1 -> "Instrucción o acceso a memoria inválido."
    2 -> "Este programa requiere servicios de Switch aún no disponibles."
    3 -> "El programa superó el límite de texto."
    4 -> "Se alcanzó el límite de ejecución."
    else -> "No se pudo ejecutar el NRO."
}
