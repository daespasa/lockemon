package dev.lockemon.gen3

/** Estructuras de 80 (caja) y 100 (equipo) bytes de Pokémon Gen 3. Verificado contra pret/pokeemerald. */
object PokemonCodec {
    private const val BOX_SIZE = 80
    private const val PARTY_SIZE = 100
    private const val DATA = 0x20
    private val ORDERS = ("GAEM GAME GEAM GEMA GMAE GMEA AGEM AGME AEGM AEMG AMGE AMEG EGAM EGMA EAGM EAMG " +
        "EMGA EMAG MGAE MGEA MAGE MAEG MEGA MEAG").split(" ")
    private const val CANON = "GAEM"

    private fun u8(b: ByteArray, o: Int) = b[o].toInt() and 0xFF
    private fun u16(b: ByteArray, o: Int) = u8(b, o) or (u8(b, o + 1) shl 8)
    private fun u32(b: ByteArray, o: Int) = u16(b, o).toLong() or (u16(b, o + 2).toLong() shl 16)
    private fun put16(b: ByteArray, o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
    private fun put32(b: ByteArray, o: Int, v: Long) { put16(b, o, v.toInt() and 0xFFFF); put16(b, o + 2, (v ushr 16).toInt() and 0xFFFF) }

    /** XOR de cada u32 de los 48 bytes de datos con pid xor otId (es su propia inversa). */
    private fun xor(b: ByteArray, pid: Long, otId: Long) {
        val key = (pid xor otId) and 0xFFFFFFFFL
        for (i in 0 until 12) put32(b, DATA + i * 4, u32(b, DATA + i * 4) xor key)
    }

    /** Reordena los 4 bloques entre el orden de [pid] y el canónico GAEM (si [toCanon]) o al revés. */
    private fun permute(b: ByteArray, pid: Long, toCanon: Boolean) {
        val order = ORDERS[(pid % 24).toInt()]
        val src = b.copyOfRange(DATA, DATA + 48)
        for (t in 0 until 4) {
            val type = CANON[t]
            val pos = order.indexOf(type)
            val (from, to) = if (toCanon) pos to t else t to pos
            src.copyInto(b, DATA + to * 12, from * 12, from * 12 + 12)
        }
    }

    private fun checksum(b: ByteArray): Int {
        var s = 0
        for (i in 0 until 24) s += u16(b, DATA + i * 2)
        return s and 0xFFFF
    }

    private fun stats(b: ByteArray, o: Int) = Stats(u8(b, o), u8(b, o + 1), u8(b, o + 2), u8(b, o + 3), u8(b, o + 4), u8(b, o + 5))

    fun decode(bytes: ByteArray, offset: Int, party: Boolean): Pokemon? {
        val size = if (party) PARTY_SIZE else BOX_SIZE
        if (offset < 0 || offset + size > bytes.size) return null
        val b = bytes.copyOfRange(offset, offset + size)
        val pid = u32(b, 0)
        val otId = u32(b, 4)
        xor(b, pid, otId)
        if (checksum(b) != u16(b, 0x1C)) return null
        permute(b, pid, toCanon = true)
        val g = DATA; val a = DATA + 12; val e = DATA + 24; val m = DATA + 36
        val species = u16(b, g)
        if (species == 0) return null
        val iv = u32(b, m + 4)
        fun ivBit(n: Int) = ((iv shr (5 * n)) and 31).toInt()
        return Pokemon(
            pid, otId, Gen3Charset.decode(b, 0x08, 10), Gen3Charset.decode(b, 0x14, 7),
            species, u16(b, g + 2), u32(b, g + 4), u8(b, g + 9),
            List(4) { u16(b, a + it * 2) }, List(4) { u8(b, a + 8 + it) },
            stats(b, e), Stats(ivBit(0), ivBit(1), ivBit(2), ivBit(3), ivBit(4), ivBit(5)),
            isEgg = (iv shr 30) and 1L == 1L, abilitySlot = ((iv shr 31) and 1L).toInt(), metLocation = u8(b, m + 1),
            level = if (party) u8(b, 0x54) else null,
            currentHp = if (party) u16(b, 0x56) else null,
            maxHp = if (party) u16(b, 0x58) else null,
            stats = if (party) Stats(u16(b, 0x58), u16(b, 0x5A), u16(b, 0x5C), u16(b, 0x5E), u16(b, 0x60), u16(b, 0x62)) else null,
            raw = b,
            ppBonuses = u8(b, g + 8),
            metLevel = u16(b, m + 2) and 0x7f,
        )
    }

    /**
     * [language] y [origins] solo se escriben en un Pokémon nuevo ([Pokemon.raw] vacío): idioma en 0x12 (7 español,
     * 1 japonés en huevos, como `CreateEgg`) y origen en M+2 (nivel de encuentro, juego, Poké Ball, género del entrenador).
     */
    fun encode(p: Pokemon, party: Boolean, language: Int = 7, origins: Int? = null): ByteArray {
        val size = if (party) PARTY_SIZE else BOX_SIZE
        val b = ByteArray(size)
        p.raw.copyInto(b, 0, 0, minOf(p.raw.size, size))
        val fresh = p.raw.isEmpty()
        val oldNick = Gen3Charset.decode(b, 0x08, 10)
        val oldOt = Gen3Charset.decode(b, 0x14, 7)
        put32(b, 0, p.pid); put32(b, 4, p.otId)
        if (fresh || oldNick != p.nickname) Gen3Charset.encode(p.nickname, 10).copyInto(b, 0x08)
        if (fresh || oldOt != p.otName) Gen3Charset.encode(p.otName, 7).copyInto(b, 0x14)
        // bits de BoxPokemon en 0x13: bit1 hasSpecies, bit2 isEgg
        b[0x13] = ((u8(b, 0x13) and 0x06.inv()) or (if (p.species != 0) 0x02 else 0) or (if (p.isEgg) 0x04 else 0)).toByte()
        val g = DATA; val a = DATA + 12; val e = DATA + 24; val m = DATA + 36
        put16(b, g, p.species); put16(b, g + 2, p.heldItem); put32(b, g + 4, p.experience); b[g + 9] = p.friendship.toByte()
        p.ppBonuses?.let { b[g + 8] = it.toByte() }
        for (i in 0 until 4) { put16(b, a + i * 2, p.moves[i]); b[a + 8 + i] = p.pp[i].toByte() }
        p.evs.let { listOf(it.hp, it.atk, it.def, it.spe, it.spa, it.spd) }.forEachIndexed { i, v -> b[e + i] = v.toByte() }
        b[m + 1] = p.metLocation.toByte()
        if (fresh) {
            b[0x12] = language.toByte()
            origins?.let { put16(b, m + 2, it) }
        }
        p.metLevel?.let { put16(b, m + 2, (u16(b, m + 2) and 0xff80) or (it and 0x7f)) }
        var iv = 0L
        p.ivs.let { listOf(it.hp, it.atk, it.def, it.spe, it.spa, it.spd) }.forEachIndexed { i, v -> iv = iv or ((v and 31).toLong() shl (5 * i)) }
        iv = iv or ((if (p.isEgg) 1L else 0L) shl 30) or ((p.abilitySlot and 1).toLong() shl 31)
        put32(b, m + 4, iv)
        if (party) {
            b[0x54] = (p.level ?: 0).toByte()
            put16(b, 0x56, p.currentHp ?: 0); put16(b, 0x58, p.maxHp ?: 0)
            p.stats?.let { s -> listOf(s.atk, s.def, s.spe, s.spa, s.spd).forEachIndexed { i, v -> put16(b, 0x5A + i * 2, v) } }
        }
        put16(b, 0x1C, checksum(b))
        permute(b, p.pid, toCanon = false)
        xor(b, p.pid, p.otId)
        return b
    }
}
