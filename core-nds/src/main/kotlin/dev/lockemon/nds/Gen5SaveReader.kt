package dev.lockemon.nds

object Gen5SaveReader {
    fun read(save: Gen5SaveFile): NdsSummary {
        val data = save.copyData()
        val game = save.game
        val progress = save.progress()
        val partySize = NdsPokemonCodec.GEN5_PARTY_SIZE
        var undecodable = 0

        fun readMon(offset: Int, size: Int): NdsPokemon? {
            val bytes = data.copyOfRange(offset, offset + size)
            val mon = NdsPokemonCodec.decode(bytes, game)
            if (mon == null && !NdsPokemonCodec.isEmpty(bytes)) undecodable++
            return mon
        }

        val party = List(data.u8(0x18e04).coerceAtMost(6)) { readMon(0x18e08 + it * partySize, partySize) }
        val boxes = List(24) { box ->
            List(30) { slot -> readMon(boxSlot5(box, slot), NdsPokemonCodec.STORED_SIZE) }
        }
        val daycare = List(2) { slot ->
            val start = game.daycare + slot * (partySize + 8)
            if (data.u32(start) == 1L) readMon(start + 4, partySize) else null
        }
        val bag = Gen5Data.pockets.mapValues { (_, pocket) ->
            (0 until pocket.slots).mapNotNull { slot ->
                val offset = pocket.offset + slot * 4
                val id = data.u16(offset)
                val count = data.u16(offset + 2)
                if (id > 0 && count > 0) NdsItem(id, count) else null
            }
        }
        val names = List(24) { box -> Gen5Charset.decode(data, 4 + 0x28 * box, 0x14) }
        return NdsSummary(
            game, Gen5Charset.decode(data, 0x19404, 16), progress.trainerId, progress.secretId,
            progress.playSeconds, data.u32(game.misc).toInt(), data.u16(0x19580), progress.badges,
            progress.hallOfFame, progress.saveIndex, party, boxes, names, bag, daycare, undecodable,
        )
    }
}

internal fun boxSlot5(box: Int, slot: Int): Int = 0x400 + 0x1000 * box + NdsPokemonCodec.STORED_SIZE * slot
