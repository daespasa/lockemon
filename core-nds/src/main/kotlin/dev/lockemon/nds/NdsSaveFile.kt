package dev.lockemon.nds

sealed interface NdsGame

/** Offsets and block sizes of the three generation IV save layouts. */
enum class Gen4Game(
    internal val generalSize: Int, internal val storageOffset: Int, internal val storageSize: Int,
    internal val crcFooter: Int, internal val trainer: Int, internal val party: Int,
    internal val daycare: Int, internal val map: Int, internal val bag: Int,
    internal val firstBox: Int, internal val boxStride: Int, internal val boxNames: Int,
) : NdsGame {
    DP(0xc100, 0xc100, 0x121e0, 20, 0x64, 0x98, 0x141c, 0x1238, 0x624, 4, 0xff0, 0x11ee4),
    PT(0xcf2c, 0xcf2c, 0x121e4, 20, 0x68, 0xa0, 0x1654, 0x1280, 0x630, 4, 0xff0, 0x11ee4),
    HGSS(0xf628, 0xf700, 0x12310, 16, 0x64, 0x98, 0x15fc, 0x1234, 0x644, 0, 0x1000, 0x12008);

    internal fun boxSlot(box: Int, slot: Int): Int = firstBox + box * boxStride + slot * NdsPokemonCodec.STORED_SIZE
}

internal fun ByteArray.u8(offset: Int): Int = this[offset].toInt() and 0xff
internal fun ByteArray.u16(offset: Int): Int = u8(offset) or (u8(offset + 1) shl 8)
internal fun ByteArray.u32(offset: Int): Long = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)
internal fun ByteArray.put16(offset: Int, value: Int) {
    this[offset] = value.toByte()
    this[offset + 1] = (value ushr 8).toByte()
}
internal fun ByteArray.put32(offset: Int, value: Long) {
    put16(offset, value.toInt())
    put16(offset + 2, (value ushr 16).toInt())
}

class NdsSaveFile private constructor(
    private val raw: ByteArray,
    val game: Gen4Game,
    private val generalBlock: Block,
    private val storageBlock: Block,
) {
    val saveIndex: Long get() = generalBlock.minor
    val generalSlot: Int get() = generalBlock.start / PARTITION
    val storageSlot: Int get() = storageBlock.start / PARTITION

    internal fun copyRaw(): ByteArray = raw.copyOf()

    fun general(): ByteArray = raw.copyOfRange(generalBlock.start, generalBlock.start + game.generalSize)
    fun storage(): ByteArray = raw.copyOfRange(storageBlock.start, storageBlock.start + game.storageSize)

    /** Writes each block opposite its active copy, preserving both previous active blocks. */
    fun withBlocks(general: ByteArray, storage: ByteArray): ByteArray {
        require(general.size == game.generalSize && storage.size == game.storageSize)
        val result = raw.copyOf()
        fun write(block: Block, relative: Int, contents: ByteArray) {
            val alternate = if (block.start < PARTITION) relative + PARTITION else relative
            contents.copyInto(result, alternate, endIndex = contents.size - game.crcFooter)
            val end = alternate + contents.size
            val minor = (block.minor + 1) and 0xffffffffL
            if (game != Gen4Game.HGSS) result.put32(end - 20, (block.major + 1) and 0xffffffffL)
            result.put32(end - 16, minor)
            result.put32(end - 12, contents.size.toLong())
            result.put32(end - 8, raw.u32(block.start + contents.size - 8))
            result.put16(end - 4, raw.u16(block.start + contents.size - 4))
            result.put16(end - 2, crc16(result, alternate, end - game.crcFooter))
        }
        write(generalBlock, 0, general)
        write(storageBlock, game.storageOffset, storage)
        return result
    }

    private data class Block(val start: Int, val major: Long, val minor: Long)

    companion object {
        const val SIZE = 0x80000
        private const val PARTITION = 0x40000

        fun parse(bytes: ByteArray, game: Gen4Game): NdsSaveFile? {
            if (bytes.size != SIZE) return null
            fun read(start: Int, size: Int, id: Int): Block? {
                val end = start + size
                val magic = bytes.u32(end - 8)
                if (bytes.u32(end - 12) != size.toLong() || (magic != 0x20060623L && magic != 0x20070903L) ||
                    bytes.u16(end - 4) != id ||
                    crc16(bytes, start, end - game.crcFooter) != bytes.u16(end - 2)) return null
                return Block(start, if (game == Gen4Game.HGSS) 0 else bytes.u32(end - 20), bytes.u32(end - 16))
            }
            val generalBlocks = listOfNotNull(read(0, game.generalSize, 0), read(PARTITION, game.generalSize, 0))
            val storageBlocks = listOfNotNull(read(game.storageOffset, game.storageSize, 1),
                read(game.storageOffset + PARTITION, game.storageSize, 1))
            val pairs = generalBlocks.flatMap { general ->
                storageBlocks.filter { storage ->
                    if (game == Gen4Game.HGSS) {
                        general.start / PARTITION == storage.start / PARTITION && general.minor == storage.minor
                    } else general.major == storage.major
                }.map { storage -> general to storage }
            }
            val (general, storage) = pairs.maxWithOrNull { (a, aStorage), (b, bStorage) ->
                compareCounter(a.major, b.major).takeIf { it != 0 }
                    ?: compareCounter(a.minor, b.minor).takeIf { it != 0 }
                    ?: compareCounter(aStorage.minor, bStorage.minor)
            } ?: return null
            return NdsSaveFile(bytes.copyOf(), game, general, storage)
        }

        private fun compareCounter(a: Long, b: Long): Int = when {
            a == 0xffffffffL && b == 0L -> -1
            a == 0L && b == 0xffffffffL -> 1
            else -> a.compareTo(b)
        }

        internal fun crc16(bytes: ByteArray, start: Int, end: Int): Int {
            var crc = 0xffff
            for (offset in start until end) {
                var bits = (crc ushr 8) xor bytes.u8(offset)
                bits = bits xor (bits ushr 4)
                crc = ((crc shl 8) xor (bits shl 12) xor (bits shl 5) xor bits) and 0xffff
            }
            return crc
        }
    }
}
