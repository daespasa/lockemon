package dev.lockemon.gen3

/** Reads the common trainer and Pokémon structures using the selected game's SRAM layout. */
object SaveReader {
    private fun u8(b: ByteArray, o: Int) = b[o].toInt() and 0xFF
    private fun u16(b: ByteArray, o: Int) = u8(b, o) or (u8(b, o + 1) shl 8)
    private fun u32(b: ByteArray, o: Int) = u16(b, o).toLong() or (u16(b, o + 2).toLong() shl 16)

    fun read(sram: ByteArray, version: GameVersion, growth: (species: Int) -> GrowthRate): SaveSummary? {
        val save = SaveFile.parse(sram, version) ?: return null
        val profile = version.profile
        val b1 = save.block1; val b2 = save.block2; val st = save.storage
        val key = profile.keyOffset?.let { u32(b2, it) } ?: 0L
        val flags = profile.firstBadge.let { f -> (0 until 8).count { i -> (u8(b1, profile.flags + (f + i) / 8) shr ((f + i) % 8)) and 1 == 1 } }
        val owned = (0 until 386).count { (u8(b2, 0x28 + it / 8) shr (it % 8)) and 1 == 1 }
        val partyCount = u8(b1, profile.partyCount).coerceAtMost(6)
        var undecodable = 0
        fun decode(b: ByteArray, off: Int, size: Int, isParty: Boolean): Pokemon? {
            val m = PokemonCodec.decode(b, off, isParty)
            if (m == null && (off until off + size).any { b[it] != 0.toByte() }) undecodable++
            return m
        }
        val party = (0 until partyCount).mapNotNull { decode(b1, profile.party + it * 100, 100, true) }
        fun boxMon(b: ByteArray, off: Int) = decode(b, off, 80, false)?.let { it.copy(level = growth(it.species).levelFor(it.experience)) }
        val daycare = profile.daycare.mapNotNull { boxMon(b1, it) }
        val boxes = List(14) { box ->
            List(30) { slot -> boxMon(st, GameProfile.BOXES_OFFSET + (box * 30 + slot) * 80) }
        }
        return SaveSummary(
            version, Gen3Charset.decode(b2, 0, 7), u16(b2, 0x0A), u16(b2, 0x0C),
            u16(b2, 0x0E) * 3600L + u8(b2, 0x0E + 2) * 60L + u8(b2, 0x0E + 3),
            u32(b1, profile.money) xor key, flags, owned, u8(b1, 0x04), u8(b1, 0x04 + 1),
            party, boxes, List(14) { Gen3Charset.decode(st, 0x8344 + it * 9, 8) }, undecodable,
            profile.pockets.associate { (name, p) ->
                name to List(p.second) { BagSlot(u16(b1, p.first + it * 4), u16(b1, p.first + it * 4 + 2) xor (key and 0xFFFF).toInt()) }
            },
            saveIndex = save.saveIndex,
            daycare = daycare,
            hallOfFame = (u8(b1, profile.flags + profile.gameClear / 8) shr (profile.gameClear % 8)) and 1 == 1,
        )
    }
}
