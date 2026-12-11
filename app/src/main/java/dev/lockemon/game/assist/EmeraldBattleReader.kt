package dev.lockemon.game.assist

import dev.lockemon.gen3.Stats

internal data class MapPosition(val group: Int, val number: Int)
internal data class BattleOpponent(val species: Int, val level: Int, val types: List<BattleType>, val currentHp: Int, val stats: Stats)
internal data class LiveGameInfo(val map: MapPosition?, val trainerBattle: Boolean, val opponents: List<BattleOpponent>)

/** mGBA 0.11 savestate and the retail BPEE symbols. Other releases are ignored. */
internal object EmeraldBattleReader {
    private const val ROM_SHA1 = "f3ae088181bf583e55daf962a92bb46f4f1d07b7"
    private const val IWRAM = 0x19000
    private const val EWRAM = 0x21000
    private const val BATTLE_FLAGS = EWRAM + 0x22fec
    private const val BATTLERS = EWRAM + 0x2406c
    private const val POSITIONS = EWRAM + 0x24076
    private const val MONS = EWRAM + 0x24084
    private const val ABSENT = EWRAM + 0x24210
    private const val OUTCOME = EWRAM + 0x2433a
    private const val IN_BATTLE = IWRAM + 0x26f9
    private const val SAVE_BLOCK_POINTER = IWRAM + 0x5d8c

    fun supports(sha1: String): Boolean = sha1.equals(ROM_SHA1, ignoreCase = true)

    fun read(sha1: String, data: ByteArray): LiveGameInfo? {
        if (!supports(sha1) || data.size < 0x61000 || data.u32(0) != 0x0100000b ||
            String(data, 0x1c, 4, Charsets.US_ASCII) != "BPEE") return null
        val saveOffset = data.u32(SAVE_BLOCK_POINTER) - 0x02000000
        val map = if (saveOffset in 0 until 0x3fffa) {
            val group = data.u8(EWRAM + saveOffset + 4)
            val number = data.u8(EWRAM + saveOffset + 5)
            if (group < 34 && number < 255) MapPosition(group, number) else null
        } else null
        val count = data.u8(BATTLERS)
        val active = data.u8(IN_BATTLE) and 2 != 0 && data.u8(OUTCOME) == 0 && count in 2..4
        if (!active) return LiveGameInfo(map, false, emptyList())
        val flags = data.u32(BATTLE_FLAGS)
        val trainer = flags and 8 != 0
        val absent = data.u8(ABSENT)
        val opponents = (0 until count).mapNotNull { slot ->
            val position = data.u8(POSITIONS + slot)
            if ((position != 1 && position != 3) || absent and (1 shl slot) != 0) return@mapNotNull null
            val offset = MONS + slot * 0x58
            val species = data.u16(offset)
            val level = data.u8(offset + 0x2a)
            val hp = data.u16(offset + 0x28)
            val maxHp = data.u16(offset + 0x2c)
            val first = BattleType.fromGen3Id(data.u8(offset + 0x21)) ?: return@mapNotNull null
            val second = BattleType.fromGen3Id(data.u8(offset + 0x22)) ?: return@mapNotNull null
            val stats = Stats(maxHp, data.u16(offset + 2), data.u16(offset + 4), data.u16(offset + 6),
                data.u16(offset + 8), data.u16(offset + 10))
            if ((species !in 1..251 && species !in 277..411) || level !in 1..100 || hp !in 1..maxHp ||
                listOf(stats.hp, stats.atk, stats.def, stats.spe, stats.spa, stats.spd).any { it !in 1..999 }) return@mapNotNull null
            BattleOpponent(species, level, listOf(first, second).distinct(), hp, stats)
        }
        return LiveGameInfo(map, trainer, opponents)
    }

    private fun ByteArray.u8(offset: Int) = this[offset].toInt() and 0xff
    private fun ByteArray.u16(offset: Int) = u8(offset) or (u8(offset + 1) shl 8)
    private fun ByteArray.u32(offset: Int) = u16(offset) or (u16(offset + 2) shl 16)
}
