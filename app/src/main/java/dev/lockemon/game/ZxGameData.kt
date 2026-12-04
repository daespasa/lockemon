package dev.lockemon.game

import com.dabomstew.pkrandom.romhandlers.Gen3RomHandler
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.GrowthRate
import dev.lockemon.gen3.MoveInfo
import dev.lockemon.gen3.SpeciesInfo
import dev.lockemon.gen3.Stats
import java.io.File
import java.util.Random

/** Uses the player's generated tables when reading and editing their save. */
internal class ZxGameData private constructor(
    private val stock: GameData,
    private val species: Map<Int, SpeciesInfo>,
    private val moves: Map<Int, MoveInfo>,
    private val learnsets: Map<Int, List<Pair<Int, Int>>>,
) : GameData by stock {
    override fun species(internalId: Int) = species[internalId] ?: stock.species(internalId)
    override fun move(id: Int) = moves[id] ?: stock.move(id)
    override fun learnset(internalId: Int) = learnsets[internalId] ?: stock.learnset(internalId)

    companion object {
        fun read(file: File, stock: GameData): GameData {
            val rom = Gen3RomHandler.Factory().create(Random(0), null)
            check(rom.loadRom(file.absolutePath) && rom.getROMCode() == "BPES") {
                "No se pudieron leer los datos de la ROM randomizada."
            }
            val byNationalId = rom.pokemon.filterNotNull().associateBy { it.number }
            val species = stock.allSpecies().mapNotNull { info ->
                val mon = byNationalId[info.nationalId] ?: return@mapNotNull null
                info.internalId to info.copy(
                    types = listOfNotNull(mon.primaryType?.name, mon.secondaryType?.name).map { it.lowercase() },
                    growthRate = GrowthRate.valueOf(mon.growthCurve.name),
                    abilityIds = listOf(mon.ability1, mon.ability2).filter { it > 0 },
                    base = Stats(mon.hp, mon.attack, mon.defense, mon.speed, mon.spatk, mon.spdef),
                )
            }.toMap()
            val moves = rom.moves.filterNotNull().mapNotNull { move ->
                val info = stock.move(move.number) ?: return@mapNotNull null
                move.number to info.copy(
                    pp = move.pp, power = move.power, accuracy = move.hitratio.toInt(),
                    type = move.type?.name?.lowercase() ?: info.type,
                )
            }.toMap()
            val learnsets = rom.movesLearnt
            val byInternalId = species.mapValues { (_, info) ->
                learnsets[info.nationalId].orEmpty().map { it.level to it.move }
            }
            return ZxGameData(stock, species, moves, byInternalId)
        }
    }
}
