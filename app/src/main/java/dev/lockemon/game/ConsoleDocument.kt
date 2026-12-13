package dev.lockemon.game

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.Serializable

@Serializable
internal data class ConsoleDocument(
    val uri: String, val name: String, val platform: String, val kind: String, val generation: Int?,
    val galar: GalarEdition? = null,
) {
    fun matchesLink(checked: ConsoleDocument): Boolean {
        if (checked == this) return true
        // Older links lack the edition and generation for Galar packages.
        return platform == "Switch" && generation == null && galar == null && checked.generation == 8 &&
            checked.copy(generation = null, galar = null) == this
    }

    val extension get() = name.substringAfterLast('.').lowercase()
    val title get() = name.substringBeforeLast('.').substringBefore('[').trim().take(32)
}

// Inspect only public container metadata. Never allocate according to the payload size.
internal fun inspectConsole(uri: String, name: String, size: Long?, source: InputStream,
    allowNro: Boolean = false,
): ConsoleDocument {
    val ext = name.substringAfterLast('.').lowercase()
    val input = DataInputStream(source)
    fun read(count: Int) = ByteBuffer.wrap(ByteArray(count).also { input.readFully(it) }).order(ByteOrder.LITTLE_ENDIAN)
    fun ByteBuffer.magic(offset: Int, text: String) = text.indices.all { get(offset + it).toInt() == text[it].code }
    fun fits(length: Long) = require(length > 0 && (size == null || size >= length))
    var kind = "Imagen"
    var generation: Int? = null
    var galar: GalarEdition? = null
    fun title(id: Long) {
        kind = when (id ushr 32) {
            0x40000L -> "Juego"
            0x4000eL -> "Actualización"
            0x4008cL -> "DLC"
            else -> throw IllegalArgumentException("Tipo de título incompatible")
        }
        generation = when (id.toInt()) {
            0x164800, 0x175e00, 0x1b5000, 0x1b5100 -> 7
            0x55d00, 0x55e00, 0x11c400, 0x11c500 -> 6
            else -> null
        }
    }
    when (ext) {
        "nro" -> {
            require(allowNro)
            readNro(input, size)
            return ConsoleDocument(uri, name, "Switch", "Homebrew", null)
        }
        "cia" -> {
            val header = read(32)
            fun aligned(index: Int): Int {
                val n = header.getInt(index)
                require(n in 1..65536)
                return (n + 63) and -64
            }
            require(header.getInt(0) == 0x2020)
            val offset = aligned(0) + aligned(8) + aligned(12)
            val tmd = aligned(16)
            val length = header.getLong(24)
            require(length in 1..(16L shl 30))
            fits(offset + tmd + length)
            val bytes = read(offset - 32 + tmd).order(ByteOrder.BIG_ENDIAN)
            val start = offset - 32
            val signed = when (bytes.getInt(start)) {
                0x10000, 0x10003 -> 0x240
                0x10001, 0x10004 -> 0x140
                0x10002, 0x10005 -> 0x80
                else -> throw IllegalArgumentException("TMD incompatible")
            }
            require(header.getInt(16) >= signed + 0x54)
            title(bytes.getLong(start + signed + 0x4c))
        }
        "3ds", "cci", "cxi" -> {
            val h = read(512)
            val cartridge = ext != "cxi"
            require(h.magic(256, if (cartridge) "NCSD" else "NCCH"))
            val id = h.getLong(if (cartridge) 0x108 else 0x118)
            if (!cartridge || id ushr 32 == 0x40000L) title(id)
            fits(513)
        }
        "xci" -> {
            require(read(512).magic(256, "HEAD"))
            fits(513)
        }
        "nsp", "nsz" -> {
            kind = "Paquete"
            val h = read(16)
            val count = h.getInt(4)
            val names = h.getInt(8)
            require(h.magic(0, "PFS0") && count in 1..2048 && names in 1..131072)
            val table = read(count * 24 + names)
            val kinds = mutableSetOf<String>()
            val generations = mutableSetOf<Int>()
            val editions = mutableSetOf<GalarEdition?>()
            var content = false
            for (i in 0 until count) {
                val offset = table.getLong(i * 24)
                val length = table.getLong(i * 24 + 8)
                require(offset in 0..(128L shl 30) && length in 1..(128L shl 30))
                fits(16 + table.capacity() + offset + length)
                val index = table.getInt(i * 24 + 16)
                require(index in 0 until names)
                val start = count * 24 + index
                val end = (start until minOf(table.capacity(), start + 256)).firstOrNull { table[it].toInt() == 0 } ?: throw IllegalArgumentException("Índice truncado")
                val entry = String(table.array(), start, end - start, Charsets.US_ASCII).lowercase()
                if (entry.endsWith(".nca") || entry.endsWith(".ncz")) content = true
                // Only the directory entry name, never the ticket itself.
                if (entry.matches(Regex("[a-f0-9]{32}[.]tik"))) {
                    val id = entry.take(16)
                    kinds += when (id.takeLast(3)) {
                        "800" -> "Actualización"
                        "000" -> "Juego"
                        else -> "DLC"
                    }
                    val edition = GalarEdition.fromId(id)
                    editions += edition
                    when {
                        edition != null -> generations += 8
                        id.startsWith("0100a3d008c5c") || id.startsWith("01008f6008c5e") -> generations += 9
                    }
                }
            }
            require(content)
            generation = generations.singleOrNull()
            kind = kinds.singleOrNull() ?: "Paquete"
            if ("Juego" in kinds) galar = editions.singleOrNull()
        }
        else -> throw IllegalArgumentException("Extensión incompatible")
    }
    return ConsoleDocument(uri, name, if (ext !in setOf("nsp", "nsz", "xci")) "3DS" else "Switch", kind, generation, galar)
}
