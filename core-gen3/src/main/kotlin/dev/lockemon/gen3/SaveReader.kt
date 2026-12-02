package dev.lockemon.gen3

/**
 * Resumen de una partida de Esmeralda. Desplazamientos verificados contra pret/pokeemerald
 * (`global.h`, `flags.h`, `item.c`, `money.c`, `pokedex.c`).
 */
object SaveReader {
    /** Desplazamientos por versión; para añadir `EMERALD_EN` basta otra instancia (las de Esmeralda inglesa coinciden salvo verificación). */
    internal object Emerald {
        const val B2_NAME = 0x00; const val B2_TID = 0x0A; const val B2_SID = 0x0C; const val B2_TIME = 0x0E
        const val B2_DEX_OWNED = 0x28; const val B2_KEY = 0xAC
        const val B1_MAP = 0x04; const val B1_PARTY_COUNT = 0x234; const val B1_PARTY = 0x238; const val B1_MONEY = 0x490
        const val B1_DAYCARE = 0x3030; const val DAYCARE_MON_SIZE = 0x8C // struct DayCare: 2 × DaycareMon (BoxPokemon primero)
        const val B1_FLAGS = 0x1270; const val FLAG_BADGE1 = 0x867; const val FLAG_GAME_CLEAR = 0x864
        const val NATIONAL_DEX = 386
        const val ST_BOXES = 0x0004; const val ST_NAMES = 0x8344
        val POCKETS = listOf("items" to (0x560 to 30), "key" to (0x5D8 to 30), "balls" to (0x650 to 16), "tms" to (0x690 to 64), "berries" to (0x790 to 46))
    }

    private fun u8(b: ByteArray, o: Int) = b[o].toInt() and 0xFF
    private fun u16(b: ByteArray, o: Int) = u8(b, o) or (u8(b, o + 1) shl 8)
    private fun u32(b: ByteArray, o: Int) = u16(b, o).toLong() or (u16(b, o + 2).toLong() shl 16)

    fun read(sram: ByteArray, version: GameVersion, growth: (species: Int) -> GrowthRate): SaveSummary? {
        val save = SaveFile.parse(sram) ?: return null
        val e = Emerald // ponytail: solo EMERALD_ES; seleccionar por `version` al añadir otra
        val b1 = save.block1; val b2 = save.block2; val st = save.storage
        val key = u32(b2, e.B2_KEY)
        val flags = e.FLAG_BADGE1.let { f -> (0 until 8).count { i -> (u8(b1, e.B1_FLAGS + (f + i) / 8) shr ((f + i) % 8)) and 1 == 1 } }
        val owned = (0 until e.NATIONAL_DEX).count { (u8(b2, e.B2_DEX_OWNED + it / 8) shr (it % 8)) and 1 == 1 }
        val partyCount = u32(b1, e.B1_PARTY_COUNT).coerceIn(0, 6).toInt()
        var undecodable = 0
        fun decode(b: ByteArray, off: Int, size: Int, isParty: Boolean): Pokemon? {
            val m = PokemonCodec.decode(b, off, isParty)
            if (m == null && (off until off + size).any { b[it] != 0.toByte() }) undecodable++
            return m
        }
        val party = (0 until partyCount).mapNotNull { decode(b1, e.B1_PARTY + it * 100, 100, true) }
        fun boxMon(b: ByteArray, off: Int) = decode(b, off, 80, false)?.let { it.copy(level = growth(it.species).levelFor(it.experience)) }
        val daycare = (0 until 2).mapNotNull { boxMon(b1, e.B1_DAYCARE + it * e.DAYCARE_MON_SIZE) }
        val boxes = List(14) { box ->
            List(30) { slot -> boxMon(st, e.ST_BOXES + (box * 30 + slot) * 80) }
        }
        return SaveSummary(
            version, Gen3Charset.decode(b2, e.B2_NAME, 7), u16(b2, e.B2_TID), u16(b2, e.B2_SID),
            u16(b2, e.B2_TIME) * 3600L + u8(b2, e.B2_TIME + 2) * 60L + u8(b2, e.B2_TIME + 3),
            u32(b1, e.B1_MONEY) xor key, flags, owned, u8(b1, e.B1_MAP), u8(b1, e.B1_MAP + 1),
            party, boxes, List(14) { Gen3Charset.decode(st, e.ST_NAMES + it * 9, 8) }, undecodable,
            e.POCKETS.associate { (name, p) ->
                name to List(p.second) { BagSlot(u16(b1, p.first + it * 4), u16(b1, p.first + it * 4 + 2) xor (key and 0xFFFF).toInt()) }
            },
            saveIndex = save.saveIndex,
            daycare = daycare,
            hallOfFame = (u8(b1, e.B1_FLAGS + e.FLAG_GAME_CLEAR / 8) shr (e.FLAG_GAME_CLEAR % 8)) and 1 == 1,
        )
    }
}
