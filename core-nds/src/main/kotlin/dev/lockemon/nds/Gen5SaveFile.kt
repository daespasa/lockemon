package dev.lockemon.nds

internal data class Gen5Block(val offset: Int, val length: Int, val crc: Int, val mirror: Int)

enum class Gen5Game(internal val slotSize: Int, internal val misc: Int, internal val daycare: Int) : NdsGame {
    BW(0x24000, 0x21200, 0x20e00),
    B2W2(0x26000, 0x21100, 0x20d00);

    internal val blocks by lazy {
        dataLines("${name.lowercase()}-blocks.txt").map { line ->
            val (offset, length, crc, mirror) = line.split('\t').map { it.toInt(16) }
            Gen5Block(offset, length, crc, mirror)
        }
    }

    internal val counter: Int get() = blocks.last().let { it.offset + it.length }
}

data class Gen5Progress(
    val trainerId: Int, val secretId: Int, val playSeconds: Int,
    val saveIndex: Long, val badges: Int, val hallOfFame: Boolean,
)

/** One verified BW / B2W2 slot and the original SRAM, including the auxiliary data after both slots. */
class Gen5SaveFile private constructor(
    private val raw: ByteArray, val game: Gen5Game, private val active: Int, val saveIndex: Long,
) {
    internal fun copyRaw(): ByteArray = raw.copyOf()
    internal fun copyData(): ByteArray = raw.copyOfRange(active, active + game.slotSize)

    fun progress(): Gen5Progress = Gen5Progress(
        raw.u16(active + 0x19414), raw.u16(active + 0x19416),
        raw.u16(active + 0x19424) * 3600 + raw.u8(active + 0x19426) * 60 + raw.u8(active + 0x19427),
        saveIndex, raw.u8(active + game.misc + 4).countOneBits(),
        raw.u32(active + 0x1d93c) != 0L || raw.u32(active + 0x1d940) != 0L,
    )

    internal fun withData(data: ByteArray): ByteArray {
        require(data.size == game.slotSize)
        val alternate = game.slotSize - active
        return raw.copyOf().also { result ->
            data.copyInto(result, alternate)
            result.put32(alternate + game.counter, (saveIndex + 1) and 0xffffffffL)
            for ((offset, length, crc, mirror) in game.blocks) {
                val value = NdsSaveFile.crc16(result, alternate + offset, alternate + offset + length)
                result.put16(alternate + crc, value)
                result.put16(alternate + mirror, value)
            }
        }
    }

    companion object {
        private data class Slot(val start: Int, val index: Long)

        fun parse(bytes: ByteArray, game: Gen5Game): Gen5SaveFile? =
            readActive(bytes, game)?.let { Gen5SaveFile(bytes.copyOf(), game, it.start, it.index) }

        fun saveIndex(bytes: ByteArray, game: Gen5Game): Long? = readActive(bytes, game)?.index

        private fun readActive(bytes: ByteArray, game: Gen5Game): Slot? {
            if (bytes.size != NdsSaveFile.SIZE) return null
            fun read(base: Int): Slot? {
                for ((offset, length, crc, mirror) in game.blocks) {
                    val expected = bytes.u16(base + crc)
                    if (expected != bytes.u16(base + mirror) ||
                        expected != NdsSaveFile.crc16(bytes, base + offset, base + offset + length)) return null
                }
                return Slot(base, bytes.u32(base + game.counter))
            }
            val primary = read(0) ?: return read(game.slotSize)
            val backup = read(game.slotSize) ?: return primary
            return if ((backup.index - primary.index).toInt() > 0) backup else primary
        }
    }
}
