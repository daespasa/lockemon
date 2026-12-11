package dev.lockemon.nds

import dev.lockemon.gen3.EditOutcome
import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.SaveEdit
import kotlin.random.Random

enum class Gen4Edition(override val game: Gen4Game, internal val origin: Int) : NdsEdition {
    DIAMOND(Gen4Game.DP, 10), PEARL(Gen4Game.DP, 11), PLATINUM(Gen4Game.PT, 12),
    HEART_GOLD(Gen4Game.HGSS, 7), SOUL_SILVER(Gen4Game.HGSS, 8),
}

object NdsSaveEditor {
    /** Applies each edit independently, writing a new save only when an edit succeeds. */
    fun apply(save: NdsSaveFile, edits: List<SaveEdit>, edition: Gen4Edition? = null): EditOutcome {
        require(edition == null || edition.game == save.game)
        val general = save.general()
        val storage = save.storage()
        val trainer = save.game.trainer
        val origin = edition ?: Gen4Edition.entries.firstOrNull {
            it.game == save.game && it.origin == general.u8(trainer + 0x1c)
        } ?: Gen4Edition.entries.first { it.game == save.game }

        val results = edits.map { edit ->
            when (edit) {
                is SaveEdit.GiveItem -> changeItem(save.game, general, edit.item, edit.qty, remove = false)
                is SaveEdit.RemoveItem -> changeItem(save.game, general, edit.item, edit.qty, remove = true)
                is SaveEdit.GivePokemon -> addPokemon(origin, general, storage, edit.species, edit.level, egg = false)
                is SaveEdit.GiveEgg -> addPokemon(origin, general, storage, edit.species, 1, egg = true)
            }
        }
        val sram = if (results.any { it == EditResult.Applied }) save.withBlocks(general, storage) else save.copyRaw()
        return EditOutcome(sram, results)
    }

    private fun changeItem(game: Gen4Game, bytes: ByteArray, item: Int, quantity: Int, remove: Boolean): EditResult {
        if (item !in 1..536 || quantity !in 1..999) return EditResult.Failed("invalid")
        val type = itemPocket(game, item) ?: return EditResult.Failed("unknown_item")
        val pocket = game.pockets().getValue(type)
        val slots = pocket.offset until pocket.offset + pocket.slots * 4 step 4
        val existing = slots.firstOrNull { bytes.u16(it) == item }
        val oldCount = existing?.let { bytes.u16(it + 2) } ?: 0

        if (remove) {
            if (existing == null || oldCount < quantity) return EditResult.Failed("not_enough")
            val remaining = oldCount - quantity
            if (remaining == 0) {
                bytes.put32(existing, 0)
                reorderPocket(bytes, slots, sortById = false)
            } else {
                bytes.put16(existing + 2, remaining)
            }
        } else {
            val limit = if (item in 420..427) 1 else pocket.maxStack
            val newCount = oldCount + quantity
            if (newCount > limit) return EditResult.Failed("bag_full")
            val slot = existing ?: slots.firstOrNull { bytes.u16(it) == 0 }
                ?: return EditResult.Failed("bag_full")
            bytes.put16(slot, item)
            bytes.put16(slot + 2, newCount)
            if (type == NdsPocket.MACHINES || type == NdsPocket.BERRIES) reorderPocket(bytes, slots, sortById = true)
        }
        return EditResult.Applied
    }

    private fun reorderPocket(bytes: ByteArray, slots: IntProgression, sortById: Boolean) {
        val entries = slots.filter { bytes.u16(it) != 0 && bytes.u16(it + 2) != 0 }.map { bytes.u32(it) }
        val ordered = if (sortById) entries.sortedBy { it and 0xffffL } else entries
        slots.forEachIndexed { index, offset -> bytes.put32(offset, ordered.getOrElse(index) { 0L }) }
    }

    private val johtoKeys = setOf(
        434, 435, 437, 444, 445, 446, 447, 450, 456, 464, 465, 466, 468, 469,
        470, 471, 472, 473, 474, 475, 476, 477, 478, 479, 480, 481, 482, 483, 484,
        501, 502, 503, 504, 532, 533, 534, 535, 536,
    )

    private fun itemPocket(game: Gen4Game, item: Int): NdsPocket? = when {
        item in 1..16 && item != 5 -> NdsPocket.BALLS
        item in 492..500 && game == Gen4Game.HGSS -> NdsPocket.BALLS
        item in 17..54 -> NdsPocket.MEDICINE
        item in 55..67 -> NdsPocket.BATTLE
        item in 68..111 || item in 135..136 || item in 213..327 ||
            (item == 112 && game != Gen4Game.DP) -> NdsPocket.ITEMS
        item in 137..148 -> NdsPocket.MAIL
        item in 149..212 -> NdsPocket.BERRIES
        item in 328..427 -> NdsPocket.MACHINES
        game == Gen4Game.DP && item in 428..464 -> NdsPocket.KEY_ITEMS
        game == Gen4Game.PT && item in 428..467 -> NdsPocket.KEY_ITEMS
        game == Gen4Game.HGSS && item in johtoKeys -> NdsPocket.KEY_ITEMS
        else -> null
    }

    private fun addPokemon(
        edition: Gen4Edition, general: ByteArray, storage: ByteArray, species: Int, level: Int, egg: Boolean,
    ): EditResult {
        if (species !in 1..493 || level !in 1..100) return EditResult.Failed("invalid")
        val game = edition.game
        val info = NdsData.speciesOrNull(game, species) ?: return EditResult.Failed("unknown_species")
        val box = (0 until 17).firstOrNull { box ->
            (0 until 30).any { emptySlot(storage, game.boxSlot(box, it)) }
        } ?: return EditResult.Failed("boxes_full")
        val slot = (0 until 30).first { emptySlot(storage, game.boxSlot(box, it)) }
        val mon = makePokemon(edition, general, species, level, egg, info)
        NdsPokemonCodec.encrypt(mon).copyInto(storage, game.boxSlot(box, slot))
        if (game == Gen4Game.HGSS) {
            storage.put32(0x12004, 0x3ffff)
        }
        return EditResult.Applied
    }

    private fun emptySlot(storage: ByteArray, start: Int): Boolean =
        NdsPokemonCodec.isEmpty(storage.copyOfRange(start, start + NdsPokemonCodec.STORED_SIZE))

    private fun makePokemon(
        edition: Gen4Edition, general: ByteArray, species: Int, level: Int, egg: Boolean,
        info: SpeciesData,
    ): ByteArray {
        val game = edition.game
        val trainer = game.trainer
        val language = general.u8(trainer + 0x19).takeIf { it in 1..8 && it != 6 } ?: 2
        val pid = Random.nextInt().toLong() and 0xffffffffL
        val gender = when (info.genderRatio) {
            255 -> 2
            254 -> 1
            0 -> 0
            else -> if ((pid and 255) < info.genderRatio) 1 else 0
        }
        return ByteArray(NdsPokemonCodec.STORED_SIZE).apply {
            put32(0, pid)
            put16(8, species)
            put32(0xc, general.u32(trainer + 0x10))
            put32(0x10, NdsData.experience(level, info.growth))
            this[0x14] = (if (egg) info.hatchCycles else info.friendship).toByte()
            this[0x15] = (if (pid and 1L != 0L && info.ability2 != 0) info.ability2 else info.ability1).toByte()
            this[0x17] = language.toByte()
            val learned = info.moves.filter { (at, _) -> at in 1..level }
                .map { (_, move) -> move }.asReversed().distinct().take(4).asReversed()
            learned.forEachIndexed { index, move ->
                put16(0x28 + index * 2, move)
                this[0x30 + index] = NdsData.pp[move].toByte()
            }
            val ivs = Random.nextInt().toLong() and 0x3fffffff
            put32(0x38, ivs or if (egg) 0x40000000L else 0)
            this[0x40] = (gender shl 1).toByte()
            NdsCharset.encode(NdsData.name(if (egg) 0 else species, language), 22).copyInto(this, 0x48)
            this[0x5f] = edition.origin.toByte()
            general.copyInto(this, 0x68, trainer, trainer + 16)
            if (egg) {
                put16(0x7e, 2000)
                if (game != Gen4Game.DP) put16(0x44, 2000)
            } else {
                // Los regalos no consumen una ubicación de captura del Nuzlocke.
                put16(0x80, 3002)
                if (game != Gen4Game.DP) put16(0x46, 3002)
            }
            this[0x83] = 4
            this[0x84] = (((general.u8(trainer + 0x18) and 1) shl 7) or if (egg) 0 else level).toByte()
            if (game == Gen4Game.HGSS) this[0x86] = 4
        }
    }
}
