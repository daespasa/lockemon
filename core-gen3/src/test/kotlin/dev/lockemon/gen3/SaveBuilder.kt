package dev.lockemon.gen3

/** Construye SRAM de Esmeralda válidas para tests. `rotation` = posición de la sección 0 en la ranura. */
object SaveBuilder {
    private val emeraldSizes = intArrayOf(3884, 3968, 3968, 3968, 3848, 3968, 3968, 3968, 3968, 3968, 3968, 3968, 3968, 2000)

    fun block2() = ByteArray(3884) { (it * 7 + 1).toByte() }
    fun block1() = ByteArray(15752) { (it * 13 + 2).toByte() }
    fun storage() = ByteArray(33744) { (it * 31 + 3).toByte() }

    fun build(
        block1: ByteArray, block2: ByteArray, storage: ByteArray,
        saveIndex: Long = 1, slot: Int = 0, rotation: Int = 0, base: ByteArray = ByteArray(0x20000) { 0xFF.toByte() },
        sectionSizes: IntArray = emeraldSizes,
    ): ByteArray {
        val out = base.copyOf()
        for (id in 0 until 14) {
            val o = slot * 0xE000 + ((id + rotation) % 14) * 0x1000
            val (from, off) = when (id) { 0 -> block2 to 0; in 1..4 -> block1 to (id - 1) * 3968; else -> storage to (id - 5) * 3968 }
            System.arraycopy(from, off, out, o, sectionSizes[id])
            val ck = SaveFile.checksum(out, o, sectionSizes[id])
            intArrayOf(id, ck).forEachIndexed { i, v -> out[o + 0xFF4 + i * 2] = v.toByte(); out[o + 0xFF5 + i * 2] = (v shr 8).toByte() }
            val sig = 0x08012025L
            for (k in 0..3) { out[o + 0xFF8 + k] = (sig shr (8 * k)).toByte(); out[o + 0xFFC + k] = (saveIndex shr (8 * k)).toByte() }
        }
        return out
    }
}
