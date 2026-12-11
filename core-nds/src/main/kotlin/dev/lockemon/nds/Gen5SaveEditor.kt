package dev.lockemon.nds

import dev.lockemon.gen3.EditOutcome
import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.SaveEdit
import kotlin.random.Random

object Gen5SaveEditor {
    fun apply(save: Gen5SaveFile, edits: List<SaveEdit>, edition: Gen5Edition): EditOutcome {
        require(save.game == edition.game)
        val data = save.copyData()
        val results = edits.map { edit ->
            when (edit) {
                is SaveEdit.GiveItem -> changeItem(data, save.game, edit.item, edit.qty, false)
                is SaveEdit.RemoveItem -> changeItem(data, save.game, edit.item, edit.qty, true)
                is SaveEdit.GivePokemon -> addPokemon(data, edition, edit.species, edit.level, false)
                is SaveEdit.GiveEgg -> addPokemon(data, edition, edit.species, 1, true)
            }
        }
        return EditOutcome(if (EditResult.Applied in results) save.withData(data) else save.copyRaw(), results)
    }

    private fun changeItem(data: ByteArray, game: Gen5Game, item: Int, quantity: Int, remove: Boolean): EditResult {
        if (item !in 1..638 || quantity !in 1..999) return EditResult.Failed("invalid")
        val type = Gen5Data.pocketFor(game, item) ?: return EditResult.Failed("unknown_item")
        val pocket = Gen5Data.pockets.getValue(type)
        val slots = (0 until pocket.slots).map { pocket.offset + 4 * it }
        val existing = slots.firstOrNull { data.u16(it) == item }
        val previous = existing?.let { data.u16(it + 2) } ?: 0
        if (remove && previous < quantity) return EditResult.Failed("not_enough")
        val count = previous + if (remove) -quantity else quantity
        if (count > pocket.maxStack) return EditResult.Failed("bag_full")
        val offset = existing ?: slots.firstOrNull { data.u16(it) == 0 } ?: return EditResult.Failed("bag_full")
        data.put16(offset, if (count == 0) 0 else item)
        data.put16(offset + 2, count)
        val sorted = !remove && (type == NdsPocket.MACHINES || type == NdsPocket.BERRIES)
        if (count == 0 || sorted) {
            val entries = slots.map { data.u32(it) }.filter { it and 0xffffL != 0L }
                .let { values -> if (sorted) values.sortedBy { it and 0xffffL } else values }
            slots.forEachIndexed { index, slot -> data.put32(slot, entries.getOrElse(index) { 0L }) }
        }
        return EditResult.Applied
    }

    private fun addPokemon(data: ByteArray, edition: Gen5Edition, species: Int, level: Int, egg: Boolean): EditResult {
        if (species !in 1..649) return EditResult.Failed("unknown_species")
        if (level !in 1..100) return EditResult.Failed("invalid")
        val size = NdsPokemonCodec.STORED_SIZE
        for (box in 0 until 23) {
            for (slot in 0 until 30) {
                val offset = boxSlot5(box, slot)
                if (NdsPokemonCodec.isEmpty(data.copyOfRange(offset, offset + size))) {
                    makePokemon(data, edition, species, level, egg).copyInto(data, offset)
                    if (box >= data.u8(0x3dd).coerceAtLeast(8)) data[0x3dd] = (if (box < 16) 16 else 24).toByte()
                    return EditResult.Applied
                }
            }
        }
        return EditResult.Failed("boxes_full")
    }

    private fun makePokemon(data: ByteArray, edition: Gen5Edition, species: Int, level: Int, egg: Boolean): ByteArray {
        val info = Gen5Data.species(edition.game, species)
        val pid = Random.nextInt().toLong() and 0xffffffffL
        val language = data.u8(0x1941e).takeIf { it in 1..8 && it != 6 } ?: 2
        val gender = when (info.genderRatio) {
            255 -> 2
            254 -> 1
            0 -> 0
            else -> if ((pid and 255) < info.genderRatio) 1 else 0
        }
        val bytes = ByteArray(NdsPokemonCodec.STORED_SIZE)
        bytes.put32(0, pid)
        bytes.put16(8, species)
        bytes.put32(0xc, data.u32(0x19414))
        bytes.put32(0x10, NdsData.experience(level, info.growth))
        bytes[0x14] = (if (egg) info.hatchCycles else info.friendship).toByte()
        bytes[0x15] = (if (pid and 0x10000L != 0L && info.ability2 != 0) info.ability2 else info.ability1).toByte()
        bytes[0x17] = language.toByte()
        val learned = info.moves.filter { (at, _) -> at in 1..level }
            .map { (_, move) -> move }.asReversed().distinct().take(4).asReversed()
        learned.forEachIndexed { index, move ->
            bytes.put16(0x28 + index * 2, move)
            bytes[0x30 + index] = Gen5Data.pp[move].toByte()
        }
        bytes.put32(0x38, (Random.nextInt().toLong() and 0x3fffffff) or if (egg) 0x40000000L else 0)
        bytes[0x40] = (gender shl 1).toByte()
        bytes[0x41] = Random.nextInt(25).toByte()
        Gen5Charset.encode(Gen5Data.name(if (egg) 0 else species, language), 22).copyInto(bytes, 0x48)
        bytes[0x5f] = edition.origin.toByte()
        data.copyInto(bytes, 0x68, 0x19404, 0x19414)
        if (egg) bytes.put16(0x7e, 60002) else bytes.put16(0x80, 30002)
        bytes[0x83] = 4
        bytes[0x84] = (((data.u8(0x19421) and 1) shl 7) or if (egg) 0 else level).toByte()
        return NdsPokemonCodec.encrypt(bytes)
    }
}
