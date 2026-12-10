package dev.lockemon.gen3

/** Layouts used by the retail games, as described in pret's global.h, flags.h and save.c. */
internal enum class GameProfile(
    private val smallSize: Int,
    private val largeSize: Int,
    val keyOffset: Int?,
    val partyCount: Int,
    val party: Int,
    val money: Int,
    val flags: Int,
    val firstBadge: Int,
    val gameClear: Int,
    val daycare: List<Int>,
    val pockets: List<Pair<String, Pair<Int, Int>>>,
) {
    EMERALD(
        0xF2C, 0x3D88, 0xAC, 0x234, 0x238, 0x490, 0x1270, 0x867, 0x864,
        listOf(0x3030, 0x30BC),
        listOf("items" to (0x560 to 30), "key" to (0x5D8 to 30), "balls" to (0x650 to 16),
            "tms" to (0x690 to 64), "berries" to (0x790 to 46)),
    ),
    RUBY_SAPPHIRE(
        0x890, 0x3AC0, null, 0x234, 0x238, 0x490, 0x1220, 0x807, 0x804,
        listOf(0x2F9C, 0x2FEC),
        listOf("items" to (0x560 to 20), "key" to (0x5B0 to 20), "balls" to (0x600 to 16),
            "tms" to (0x640 to 64), "berries" to (0x740 to 46)),
    ),
    FIRE_RED_LEAF_GREEN(
        0xF24, 0x3D68, 0xF20, 0x34, 0x38, 0x290, 0xEE0, 0x820, 0x82C,
        listOf(0x2F80, 0x300C, 0x3C98),
        listOf("items" to (0x310 to 42), "key" to (0x3B8 to 30), "balls" to (0x430 to 13),
            "tms" to (0x464 to 58), "berries" to (0x54C to 43)),
    );

    fun sectionSize(id: Int): Int = when (id) {
        0 -> smallSize
        4 -> largeSize - 3 * SECTION_DATA_SIZE
        13 -> 2000
        else -> SECTION_DATA_SIZE
    }

    companion object {
        const val SECTION_DATA_SIZE = 3968
        const val BOXES_OFFSET = 4
    }
}
