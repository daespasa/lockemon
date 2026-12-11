package dev.lockemon.nds

enum class NdsPocket { ITEMS, KEY_ITEMS, MACHINES, MAIL, MEDICINE, BERRIES, BALLS, BATTLE }
data class NdsItem(val id: Int, val count: Int)

data class NdsSummary(
    val game: Gen4Game, val trainerName: String, val trainerId: Int, val secretId: Int,
    val playSeconds: Int, val money: Int, val location: Int, val badges: Int,
    val hallOfFame: Boolean, val saveIndex: Long, val party: List<NdsPokemon?>,
    val boxes: List<List<NdsPokemon?>>, val boxNames: List<String>,
    val bag: Map<NdsPocket, List<NdsItem>>, val daycare: List<NdsPokemon?>, val undecodable: Int,
)

internal data class PocketLayout(val offset: Int, val slots: Int, val maxStack: Int = 999)

internal fun Gen4Game.pockets(): Map<NdsPocket, PocketLayout> {
    val johto = this == Gen4Game.HGSS
    return mapOf(
        NdsPocket.ITEMS to PocketLayout(bag, if (this == Gen4Game.DP) 161 else 162),
        NdsPocket.KEY_ITEMS to PocketLayout(bag + 0x294, if (johto) 38 else if (this == Gen4Game.PT) 40 else 37, 1),
        NdsPocket.MACHINES to PocketLayout(bag + 0x35c, 100, 99),
        NdsPocket.MAIL to PocketLayout(bag + if (johto) 0x4f0 else 0x4ec, 12),
        NdsPocket.MEDICINE to PocketLayout(bag + if (johto) 0x520 else 0x51c, 38),
        NdsPocket.BERRIES to PocketLayout(bag + if (johto) 0x5c0 else 0x5bc, 64),
        NdsPocket.BALLS to PocketLayout(bag + if (johto) 0x6c0 else 0x6bc, if (johto) 24 else 15),
        NdsPocket.BATTLE to PocketLayout(bag + if (johto) 0x720 else 0x6f8, 13),
    )
}

object NdsSaveReader {
    fun read(save: NdsSaveFile): NdsSummary {
        val game = save.game
        val general = save.general()
        val storage = save.storage()
        val trainer = game.trainer
        var undecodable = 0

        fun readMon(bytes: ByteArray, offset: Int, size: Int): NdsPokemon? {
            val entry = bytes.copyOfRange(offset, offset + size)
            val mon = NdsPokemonCodec.decode(entry, game)
            if (mon == null && !NdsPokemonCodec.isEmpty(entry)) undecodable++
            return mon
        }
        val party = List(general.u8(game.party - 4).coerceAtMost(6)) { slot ->
            readMon(general, game.party + slot * NdsPokemonCodec.PARTY_SIZE, NdsPokemonCodec.PARTY_SIZE)
        }
        val boxes = List(18) { box ->
            List(30) { slot -> readMon(storage, game.boxSlot(box, slot), NdsPokemonCodec.STORED_SIZE) }
        }
        val daycare = List(2) { slot ->
            readMon(general, game.daycare + slot * NdsPokemonCodec.PARTY_SIZE, NdsPokemonCodec.STORED_SIZE)
        }
        val bag = game.pockets().mapValues { (_, pocket) ->
            (0 until pocket.slots).mapNotNull { slot ->
                val offset = pocket.offset + slot * 4
                val item = general.u16(offset)
                val count = general.u16(offset + 2)
                if (item != 0 && count != 0) NdsItem(item, count) else null
            }
        }
        val johto = general.u8(trainer + 0x1a).countOneBits()
        val kanto = if (game == Gen4Game.HGSS) general.u8(trainer + 0x1f).countOneBits() else 0
        return NdsSummary(
            game, NdsCharset.decode(general, trainer, 16), general.u16(trainer + 0x10), general.u16(trainer + 0x12),
            general.u16(trainer + 0x22) * 3600 + general.u8(trainer + 0x24) * 60 + general.u8(trainer + 0x25),
            general.u32(trainer + 0x14).toInt(), general.u16(game.map), johto + kanto,
            general.u8(trainer + 0x1d) and 1 != 0, save.saveIndex, party, boxes,
            List(18) { box -> NdsCharset.decode(storage, game.boxNames + box * 40, 40) },
            bag, daycare, undecodable,
        )
    }
}
