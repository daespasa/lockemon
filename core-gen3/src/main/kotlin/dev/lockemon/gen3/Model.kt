package dev.lockemon.gen3

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Orden de la estructura Gen 3: PS, Ataque, Defensa, Velocidad, Ataque especial, Defensa especial. */
@Serializable
data class Stats(val hp: Int, val atk: Int, val def: Int, val spe: Int, val spa: Int, val spd: Int)

/**
 * Pokémon de Gen 3. [raw] son los bytes originales (80 o 100) con los 48 bytes de datos ya descifrados
 * y en orden canónico G-A-E-M; [PokemonCodec.encode] parte de ellos para conservar lo no modelado.
 * Vacío en un Pokémon nuevo.
 * [stats] (solo equipo): su `hp` refleja [maxHp] al decodificar y se ignora al codificar; [maxHp] es la única fuente de 0x58. No participa en equals/hashCode/toString.
 */
@Serializable
class Pokemon(
    val pid: Long, val otId: Long, val nickname: String, val otName: String,
    val species: Int /* índice interno Gen 3 */, val heldItem: Int, val experience: Long,
    val friendship: Int, val moves: List<Int>, val pp: List<Int>, val evs: Stats, val ivs: Stats,
    val isEgg: Boolean, val abilitySlot: Int, val metLocation: Int,
    val level: Int?, val currentHp: Int?, val maxHp: Int?, val stats: Stats?,   // null en Pokémon de caja
    @Transient val raw: ByteArray = ByteArray(0),
    val ppBonuses: Int? = null, // Dos bits por movimiento. Null en resúmenes antiguos.
    val metLevel: Int? = null, // Cero si eclosionó. Null en resúmenes antiguos.
    val abilityId: Int? = null, // ID explícito en NDS.
    val storedNature: Int? = null, // Gen 5 guarda el índice en el Pokémon.
    val showdownSpecies: String? = null,
) {
    init { require(moves.size == 4 && pp.size == 4) { "moves y pp deben tener 4 elementos (moves=${moves.size}, pp=${pp.size})" } }

    val nature: Int get() = storedNature ?: (pid % 25).toInt()

    fun copy(
        pid: Long = this.pid, otId: Long = this.otId, nickname: String = this.nickname, otName: String = this.otName,
        species: Int = this.species, heldItem: Int = this.heldItem, experience: Long = this.experience,
        friendship: Int = this.friendship, moves: List<Int> = this.moves, pp: List<Int> = this.pp,
        evs: Stats = this.evs, ivs: Stats = this.ivs, isEgg: Boolean = this.isEgg,
        abilitySlot: Int = this.abilitySlot, metLocation: Int = this.metLocation, level: Int? = this.level,
        currentHp: Int? = this.currentHp, maxHp: Int? = this.maxHp, stats: Stats? = this.stats,
        raw: ByteArray = this.raw,
        ppBonuses: Int? = this.ppBonuses, metLevel: Int? = this.metLevel, abilityId: Int? = this.abilityId,
        storedNature: Int? = this.storedNature, showdownSpecies: String? = this.showdownSpecies,
    ) = Pokemon(pid, otId, nickname, otName, species, heldItem, experience, friendship, moves, pp, evs, ivs,
        isEgg, abilitySlot, metLocation, level, currentHp, maxHp, stats, raw, ppBonuses, metLevel, abilityId, storedNature, showdownSpecies)

    private fun fields() = listOf(pid, otId, nickname, otName, species, heldItem, experience, friendship, moves, pp,
        evs, ivs, isEgg, abilitySlot, metLocation, level, currentHp, maxHp, stats, ppBonuses, metLevel, abilityId, storedNature, showdownSpecies)

    fun maxPp(slot: Int, basePp: Int): Int? =
        ppBonuses?.let { basePp + basePp * ((it shr (2 * slot)) and 3) / 5 }

    /** Los regalos obtenidos en rutas de Esmeralda almacenan el mismo origen que una captura. */
    fun isEmeraldRouteGift(): Boolean =
        (metLocation == 16 && species in 277..285) || // Iniciales de la Ruta 101, incluidas sus evoluciones.
            (metLocation == 34 && species == 385) // Castform en el Instituto Meteorológico de la Ruta 119.

    override fun equals(other: Any?) = other is Pokemon && fields() == other.fields()
    override fun hashCode() = fields().hashCode()
    override fun toString() = "Pokemon(${fields()})"
}

@Serializable
enum class GameVersion(val gameCode: String, internal val profile: GameProfile) {
    EMERALD_ES("BPES", GameProfile.EMERALD),
    EMERALD_EN("BPEE", GameProfile.EMERALD),
    EMERALD("BPE", GameProfile.EMERALD),
    RUBY("AXV", GameProfile.RUBY_SAPPHIRE),
    SAPPHIRE("AXP", GameProfile.RUBY_SAPPHIRE),
    FIRE_RED("BPR", GameProfile.FIRE_RED_LEAF_GREEN),
    LEAF_GREEN("BPG", GameProfile.FIRE_RED_LEAF_GREEN);

    companion object {
        fun fromGameCode(code: String): GameVersion? {
            if (code.length != 4 || code.last() !in "DEFIJS") return null
            return entries.firstOrNull { it.gameCode == code }
                ?: entries.firstOrNull { it.gameCode == code.take(3) }
        }
    }
}

@Serializable
data class BagSlot(val item: Int, val quantity: Int)

/**
 * Resumen de una partida. [boxes]: 14 × 30, `null` = hueco vacío o no descifrable. [bag]: "items","key","balls","tms","berries".
 * [daycare]: Pokémon dejados en la Guardería (0-2); siguen vivos aunque no estén en equipo ni cajas.
 */
@Serializable
data class SaveSummary(
    val version: GameVersion?, val trainerName: String, val trainerId: Int, val secretId: Int,
    val playSeconds: Long, val money: Long, val badges: Int, val pokedexOwned: Int,
    val mapGroup: Int, val mapNum: Int,
    val party: List<Pokemon>, val boxes: List<List<Pokemon?>>, val boxNames: List<String>,
    /** Entradas de equipo (dentro del tamaño guardado) y de caja con bytes no nulos que no descifran; no equivalen a "vacío". */
    val undecodable: Int,
    val bag: Map<String, List<BagSlot>>,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault val saveIndex: Long = 0,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault val daycare: List<Pokemon> = emptyList(),
    /** Ha vencido al Campeón (FLAG_SYS_GAME_CLEAR). Un resumen antiguo sin la clave cuenta como false. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault val hallOfFame: Boolean = false,
)
