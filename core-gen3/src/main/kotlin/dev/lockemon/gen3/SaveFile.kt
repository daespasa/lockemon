package dev.lockemon.gen3

/**
 * Contenedor de una SRAM de Pokémon Gen 3 (128 KiB, dos ranuras de 14 secciones).
 * mGBA 0.10+ puede añadir un pie de RTC (p. ej. 16 bytes, 0x20010): se ignora al leer y se conserva al escribir.
 * Verificado contra pret/pokeemerald `save.c` / `save.h`.
 */
class SaveFile private constructor(
    private val sram: ByteArray,
    private val profile: GameProfile,
    private val slotBase: Int,
    private val sectionPos: IntArray, // id de sección -> posición dentro de la ranura activa
    val saveIndex: Long,
    val block2: ByteArray,
    val block1: ByteArray,
    val storage: ByteArray,
) {
    /**
     * SRAM nueva: escribe en la ranura no activa con saveIndex + 1, rotando las secciones una
     * posición como el juego (`gLastWrittenSector++`). La ranura activa queda intacta (respaldo).
     * Los bytes de cada sección más allá de sus bytes útiles se conservan de la ranura origen.
     */
    fun withBlocks(
        block1: ByteArray = this.block1,
        block2: ByteArray = this.block2,
        storage: ByteArray = this.storage,
    ): ByteArray {
        require(block2.size == profile.sectionSize(0)) { "block2 size" }
        require(block1.size == this.block1.size) { "block1 size" }
        require(storage.size == this.storage.size) { "storage size" }
        val out = sram.copyOf()
        val newBase = if (slotBase == 0) SLOT_B else 0
        val shift = (sectionPos[0] + 1) % SECTIONS
        val newIndex = saveIndex + 1 // no se maneja el desbordamiento de 0xFFFFFFFF (irreal)
        for (id in 0 until SECTIONS) {
            val src = slotBase + sectionPos[id] * SECTION
            val dst = newBase + ((id + shift) % SECTIONS) * SECTION
            System.arraycopy(sram, src, out, dst, SECTION) // conserva cola y relleno
            val (from, offset) = when (id) {
                0 -> block2 to 0
                in 1..4 -> block1 to (id - 1) * DATA
                else -> storage to (id - 5) * DATA
            }
            System.arraycopy(from, offset, out, dst, profile.sectionSize(id))
            putU16(out, dst + 0xFF4, id)
            putU16(out, dst + 0xFF6, checksum(out, dst, profile.sectionSize(id)))
            putU32(out, dst + 0xFF8, SIGNATURE)
            putU32(out, dst + 0xFFC, newIndex)
        }
        return out
    }

    companion object {
        const val SRAM_SIZE = 0x20000
        private const val SLOT_B = 0xE000
        private const val SECTION = 0x1000
        private const val SECTIONS = 14
        private const val DATA = GameProfile.SECTION_DATA_SIZE
        private const val SIGNATURE = 0x08012025L

        internal fun checksum(b: ByteArray, off: Int, size: Int): Int {
            var sum = 0L
            for (i in 0 until size / 4) sum = (sum + u32(b, off + i * 4)) and 0xFFFFFFFFL
            return (((sum ushr 16) + (sum and 0xFFFF)) and 0xFFFF).toInt()
        }

        private fun u16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
        private fun u32(b: ByteArray, o: Int) = u16(b, o).toLong() or (u16(b, o + 2).toLong() shl 16)
        private fun putU16(b: ByteArray, o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
        private fun putU32(b: ByteArray, o: Int, v: Long) { putU16(b, o, (v and 0xFFFF).toInt()); putU16(b, o + 2, (v ushr 16).toInt()) }

        /** Posición de cada id si la ranura es válida (14 ids distintos, firma, checksum, mismo índice), si no null. */
        private fun scan(s: ByteArray, base: Int, profile: GameProfile): Pair<IntArray, Long>? {
            val pos = IntArray(SECTIONS) { -1 }
            var index = -1L
            for (p in 0 until SECTIONS) {
                val o = base + p * SECTION
                val id = u16(s, o + 0xFF4)
                if (id !in 0 until SECTIONS || pos[id] != -1) return null
                if (u32(s, o + 0xFF8) != SIGNATURE) return null
                if (u16(s, o + 0xFF6) != checksum(s, o, profile.sectionSize(id))) return null
                val c = u32(s, o + 0xFFC)
                if (index != -1L && c != index) return null
                index = c
                pos[id] = p
            }
            return pos to index
        }

        fun parseAny(sram: ByteArray): SaveFile? = listOf(GameVersion.EMERALD_ES, GameVersion.RUBY, GameVersion.FIRE_RED)
            .firstNotNullOfOrNull { parse(sram, it) }

        fun parse(sram: ByteArray, version: GameVersion = GameVersion.EMERALD_ES): SaveFile? {
            val profile = version.profile
            if (sram.size < SRAM_SIZE) return null
            val best = listOf(0, SLOT_B).mapNotNull { b -> scan(sram, b, profile)?.let { Triple(b, it.first, it.second) } }
                .maxByOrNull { it.third } ?: return null
            val (base, pos, index) = best
            fun sec(id: Int) = sram.copyOfRange(base + pos[id] * SECTION, base + pos[id] * SECTION + profile.sectionSize(id))
            fun join(ids: IntRange) = ids.map { sec(it) }.reduce { a, b -> a + b }
            return SaveFile(sram.copyOf(), profile, base, pos, index, sec(0), join(1..4), join(5..13))
        }
    }
}
