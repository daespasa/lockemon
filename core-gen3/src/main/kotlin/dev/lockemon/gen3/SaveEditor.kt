package dev.lockemon.gen3

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlin.random.Random

/** Operación sobre una partida, tal como la guarda el servidor en `pending_edits.op` (discriminador `op`). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("op")
sealed class SaveEdit {
    @Serializable @SerialName("give_item") data class GiveItem(val item: Int, val qty: Int) : SaveEdit()
    @Serializable @SerialName("remove_item") data class RemoveItem(val item: Int, val qty: Int) : SaveEdit()
    @Serializable @SerialName("give_pokemon") data class GivePokemon(val species: Int, val level: Int) : SaveEdit()
    @Serializable @SerialName("give_egg") data class GiveEgg(val species: Int) : SaveEdit()
}

sealed class EditResult {
    data object Applied : EditResult()
    /** Motivos: `invalid`, `bag_full`, `not_enough`, `boxes_full`, `unknown_item`, `unknown_species`. */
    data class Failed(val reason: String) : EditResult()
}

/** [sram] es la partida nueva, o la original intacta si no se aplicó ninguna operación. */
class EditOutcome(val sram: ByteArray, val results: List<EditResult>)

/**
 * Aplica operaciones a una partida de Esmeralda y escribe una partida nueva con [SaveFile.withBlocks]
 * (la ranura anterior queda como respaldo). Cada operación se aplica entera o no se aplica.
 * Los Pokémon nuevos van a la primera plaza libre de las cajas 1–13: el juego recalcula sus
 * estadísticas al sacarlos al equipo. Verificado contra pret/pokeemerald (`item.c`, `pokemon.c`, `daycare.c`).
 */
object SaveEditor {
    private const val LANGUAGE_SPANISH = 7
    private const val LANGUAGE_JAPANESE = 1 // los huevos, como CreateEgg; el juego lo corrige al eclosionar
    private const val LANGUAGE_ENGLISH = 2
    private const val POKE_BALL = 4
    private const val GIFT_BOXES = 13 // la 14 es la caja de muertos
    private const val BOX_MON = 80
    private const val EGG_LEVEL = 5

    private fun u8(b: ByteArray, o: Int) = b[o].toInt() and 0xFF
    private fun u16(b: ByteArray, o: Int) = u8(b, o) or (u8(b, o + 1) shl 8)
    private fun put16(b: ByteArray, o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }

    fun apply(
        sram: ByteArray,
        edits: List<SaveEdit>,
        data: GameData,
        random: Random = Random.Default,
        version: GameVersion = GameVersion.EMERALD_ES,
    ): EditOutcome? {
        val save = SaveFile.parse(sram, version) ?: return null
        val profile = version.profile
        val b1 = save.block1.copyOf()
        val st = save.storage.copyOf()
        val key16 = profile.keyOffset?.let { u16(save.block2, it) } ?: 0
        val trainer = Trainer(
            u16(save.block2, 0x0A).toLong() + u16(save.block2, 0x0C).toLong() * 65536,
            Gen3Charset.decode(save.block2, 0, 7), u8(save.block2, 0x08) and 1,
        )
        val results = edits.map { edit ->
            if (!valid(edit)) return@map EditResult.Failed("invalid")
            when (edit) {
                is SaveEdit.GiveItem -> changeItem(b1, profile, key16, data, edit.item, edit.qty)
                is SaveEdit.RemoveItem -> changeItem(b1, profile, key16, data, edit.item, -edit.qty)
                is SaveEdit.GivePokemon -> givePokemon(st, data, trainer, edit.species, edit.level, egg = false, random, version)
                is SaveEdit.GiveEgg -> givePokemon(st, data, trainer, edit.species, EGG_LEVEL, egg = true, random, version)
            }
        }
        if (results.none { it == EditResult.Applied }) return EditOutcome(sram, results)
        return EditOutcome(save.withBlocks(block1 = b1, storage = st), results)
    }

    /** Los mismos rangos que valida el servidor (`server/pb_hooks/lib/edits.js`): nada fuera de rango llega a la partida. */
    private fun valid(edit: SaveEdit) = when (edit) {
        is SaveEdit.GiveItem -> edit.item in 1..376 && edit.qty in 1..999
        is SaveEdit.RemoveItem -> edit.item in 1..376 && edit.qty in 1..999
        is SaveEdit.GivePokemon -> edit.species in 1..411 && edit.level in 1..100
        is SaveEdit.GiveEgg -> edit.species in 1..411
    }

    private class Trainer(val otId: Long, val name: String, val gender: Int)

    private fun changeItem(b1: ByteArray, profile: GameProfile, key16: Int, data: GameData, item: Int, delta: Int): EditResult {
        val info = data.item(item) ?: return EditResult.Failed("unknown_item")
        val (offset, slots) = profile.pockets.first { it.first == info.pocket }.second
        val max = if (info.pocket == "berries") 999 else 99
        fun slot(i: Int) = offset + i * 4
        fun qty(i: Int) = u16(b1, slot(i) + 2) xor key16
        val at = (0 until slots).firstOrNull { u16(b1, slot(it)) == item }
        if (delta < 0) {
            if (at == null || qty(at) < -delta) return EditResult.Failed("not_enough")
            val left = qty(at) + delta
            put16(b1, slot(at), if (left == 0) 0 else item)
            put16(b1, slot(at) + 2, (if (left == 0) 0 else left) xor key16)
            return EditResult.Applied
        }
        val target = at ?: (0 until slots).firstOrNull { u16(b1, slot(it)) == 0 } ?: return EditResult.Failed("bag_full")
        val total = (if (at == null) 0 else qty(at)) + delta
        if (total > max) return EditResult.Failed("bag_full")
        put16(b1, slot(target), item)
        put16(b1, slot(target) + 2, total xor key16)
        return EditResult.Applied
    }

    private fun givePokemon(
        st: ByteArray, data: GameData, trainer: Trainer,
        species: Int, level: Int, egg: Boolean, random: Random, version: GameVersion,
    ): EditResult {
        val info = data.species(species) ?: return EditResult.Failed("unknown_species")
        val free = (0 until GIFT_BOXES * 30).firstOrNull { i ->
            val o = GameProfile.BOXES_OFFSET + i * BOX_MON
            (o until o + BOX_MON).all { st[it] == 0.toByte() }
        } ?: return EditResult.Failed("boxes_full")
        val moves = data.learnset(species).filter { it.first <= level }.map { it.second }.distinct().takeLast(4)
        val spanish = version == GameVersion.EMERALD_ES
        val nickname = if (egg) {
            if (spanish) "HUEVO" else "EGG"
        } else {
            (if (spanish) info.nameEs else info.nameEn).uppercase().take(10)
        }
        val originGame = when (version) {
            GameVersion.SAPPHIRE -> 1
            GameVersion.RUBY -> 2
            GameVersion.FIRE_RED -> 4
            GameVersion.LEAF_GREEN -> 5
            else -> 3
        }
        val mon = Pokemon(
            pid = random.nextLong(0, 0x1_0000_0000), otId = trainer.otId,
            nickname = nickname, otName = trainer.name,
            species = species, heldItem = 0, experience = info.growthRate.expAt(level).coerceAtLeast(0),
            friendship = if (egg) info.eggCycles else 70,
            moves = moves + List(4 - moves.size) { 0 }, pp = moves.map { data.move(it)?.pp ?: 0 } + List(4 - moves.size) { 0 },
            evs = Stats(0, 0, 0, 0, 0, 0),
            ivs = Stats(random.nextInt(32), random.nextInt(32), random.nextInt(32), random.nextInt(32), random.nextInt(32), random.nextInt(32)),
            isEgg = egg, abilitySlot = if (info.abilityIds.size > 1) random.nextInt(2) else 0, metLocation = 0,
            level = null, currentHp = null, maxHp = null, stats = null,
        )
        val metLevel = if (egg) 0 else level
        val origins = metLevel or (originGame shl 7) or (POKE_BALL shl 11) or (trainer.gender shl 15)
        val language = when {
            egg -> LANGUAGE_JAPANESE
            spanish -> LANGUAGE_SPANISH
            else -> LANGUAGE_ENGLISH
        }
        PokemonCodec.encode(mon, party = false, language, origins)
            .copyInto(st, GameProfile.BOXES_OFFSET + free * BOX_MON)
        return EditResult.Applied
    }
}
