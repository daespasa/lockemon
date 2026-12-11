package dev.lockemon.game.assist

import dev.lockemon.game.assist.BattleType.NORMAL
import dev.lockemon.game.assist.BattleType.FIGHTING
import dev.lockemon.game.assist.BattleType.FLYING
import dev.lockemon.game.assist.BattleType.POISON
import dev.lockemon.game.assist.BattleType.GROUND
import dev.lockemon.game.assist.BattleType.ROCK
import dev.lockemon.game.assist.BattleType.BUG
import dev.lockemon.game.assist.BattleType.GHOST
import dev.lockemon.game.assist.BattleType.STEEL
import dev.lockemon.game.assist.BattleType.FIRE
import dev.lockemon.game.assist.BattleType.WATER
import dev.lockemon.game.assist.BattleType.GRASS
import dev.lockemon.game.assist.BattleType.ELECTRIC
import dev.lockemon.game.assist.BattleType.PSYCHIC
import dev.lockemon.game.assist.BattleType.ICE
import dev.lockemon.game.assist.BattleType.DRAGON
import dev.lockemon.game.assist.BattleType.DARK

internal enum class BattleType(val label: String) {
    NORMAL("Normal"), FIGHTING("Lucha"), FLYING("Volador"), POISON("Veneno"),
    GROUND("Tierra"), ROCK("Roca"), BUG("Bicho"), GHOST("Fantasma"), STEEL("Acero"),
    FIRE("Fuego"), WATER("Agua"), GRASS("Planta"), ELECTRIC("Eléctrico"), PSYCHIC("Psíquico"),
    ICE("Hielo"), DRAGON("Dragón"), DARK("Siniestro");

    companion object {
        fun fromGameName(name: String): BattleType? = entries.firstOrNull { it.name.equals(name, true) }
        fun fromGen3Id(id: Int): BattleType? = if (id == 9) null else entries.getOrNull(if (id > 9) id - 1 else id)
    }
}

/** Type rules shared by generations III, IV and V, represented in quarter units. */
internal object TypeChart {
    private data class Matchup(
        val strong: Set<BattleType> = emptySet(),
        val weak: Set<BattleType> = emptySet(),
        val immune: Set<BattleType> = emptySet(),
    )

    private val chart = mapOf(
        NORMAL to Matchup(weak = setOf(ROCK, STEEL), immune = setOf(GHOST)),
        FIGHTING to Matchup(setOf(NORMAL, ICE, ROCK, DARK, STEEL), setOf(POISON, FLYING, PSYCHIC, BUG), setOf(GHOST)),
        FLYING to Matchup(setOf(FIGHTING, BUG, GRASS), setOf(ROCK, STEEL, ELECTRIC)),
        POISON to Matchup(setOf(GRASS), setOf(POISON, GROUND, ROCK, GHOST), setOf(STEEL)),
        GROUND to Matchup(setOf(POISON, ROCK, STEEL, FIRE, ELECTRIC), setOf(BUG, GRASS), setOf(FLYING)),
        ROCK to Matchup(setOf(FLYING, BUG, FIRE, ICE), setOf(FIGHTING, GROUND, STEEL)),
        BUG to Matchup(setOf(GRASS, PSYCHIC, DARK), setOf(FIGHTING, FLYING, POISON, GHOST, STEEL, FIRE)),
        GHOST to Matchup(setOf(GHOST, PSYCHIC), setOf(DARK, STEEL), setOf(NORMAL)),
        STEEL to Matchup(setOf(ROCK, ICE), setOf(STEEL, FIRE, WATER, ELECTRIC)),
        FIRE to Matchup(setOf(BUG, STEEL, GRASS, ICE), setOf(ROCK, FIRE, WATER, DRAGON)),
        WATER to Matchup(setOf(GROUND, ROCK, FIRE), setOf(WATER, GRASS, DRAGON)),
        GRASS to Matchup(setOf(GROUND, ROCK, WATER), setOf(FLYING, POISON, BUG, STEEL, FIRE, GRASS, DRAGON)),
        ELECTRIC to Matchup(setOf(FLYING, WATER), setOf(GRASS, ELECTRIC, DRAGON), setOf(GROUND)),
        PSYCHIC to Matchup(setOf(FIGHTING, POISON), setOf(STEEL, PSYCHIC), setOf(DARK)),
        ICE to Matchup(setOf(FLYING, GROUND, GRASS, DRAGON), setOf(STEEL, FIRE, WATER, ICE)),
        DRAGON to Matchup(setOf(DRAGON), setOf(STEEL)),
        DARK to Matchup(setOf(GHOST, PSYCHIC), setOf(FIGHTING, STEEL, DARK)),
    )

    fun quarters(attack: BattleType, defenders: List<BattleType>): Int {
        val matchup = chart.getValue(attack)
        return defenders.distinct().fold(4) { value, type ->
            when (type) {
                in matchup.immune -> 0
                in matchup.strong -> value * 2
                in matchup.weak -> value / 2
                else -> value
            }
        }
    }

    fun label(value: Int): String = when (value) {
        0 -> "0×"
        1 -> "¼×"
        2 -> "½×"
        else -> "${value / 4}×"
    }
}
