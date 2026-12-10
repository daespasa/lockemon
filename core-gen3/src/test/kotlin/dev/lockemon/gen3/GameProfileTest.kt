package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class GameProfileTest {
    @Test
    fun loadsAndRewritesKantoSaveUsingItsOwnOffsets() {
        checkProfile(GameVersion.FIRE_RED, 0xF24, 0x3D68, 0xEE0, 0x820, 0x82C, 0x0290, 0xF20)
    }

    @Test
    fun loadsAndRewritesRubySaveWithoutEncryption() {
        checkProfile(GameVersion.RUBY, 0x890, 0x3AC0, 0x1220, 0x807, 0x804, 0x0490, null)
    }

    @Test
    fun identifiesGameCodeFamiliesAndRejectsAnUnknownTitle() {
        assertSame(GameVersion.EMERALD_ES, GameVersion.fromGameCode("BPES"))
        assertSame(GameVersion.EMERALD_EN, GameVersion.fromGameCode("BPEE"))
        assertSame(GameVersion.SAPPHIRE, GameVersion.fromGameCode("AXPS"))
        assertSame(GameVersion.LEAF_GREEN, GameVersion.fromGameCode("BPGJ"))
        assertNull(GameVersion.fromGameCode("AXPZ"))
        assertNull(GameVersion.fromGameCode("ABCD"))
    }

    private fun checkProfile(
        version: GameVersion, smallSize: Int, largeSize: Int, flags: Int,
        badge: Int, clear: Int, money: Int, keyOffset: Int?,
    ) {
        val sections = intArrayOf(smallSize, 3968, 3968, 3968, largeSize - 3968 * 3,
            3968, 3968, 3968, 3968, 3968, 3968, 3968, 3968, 2000)
        val large = ByteArray(largeSize)
        val small = ByteArray(smallSize)
        large[flags + badge / 8] = (1 shl (badge % 8)).toByte()
        large[flags + clear / 8] = (large[flags + clear / 8].toInt() or (1 shl (clear % 8))).toByte()
        small[0x28] = 2
        val key = if (keyOffset == null) 0 else 0x55
        if (keyOffset != null) small[keyOffset] = key.toByte()
        large[money] = (100 xor key).toByte()
        val sram = SaveBuilder.build(
            large, small, ByteArray(33744), rotation = 3, base = ByteArray(0x20000), sectionSizes = sections,
        )
        val view = assertNotNull(SaveReader.read(sram, version) { GrowthRate.MEDIUM_FAST })
        assertEquals(1, view.badges)
        assertEquals(true, view.hallOfFame)
        assertEquals(1, view.pokedexOwned)
        assertEquals(100L, view.money)
        assertNotNull(SaveFile.parse(sram, version))
        val data = FakeGameData(items = mapOf(13 to ItemInfo(13, "Poción", "Potion", "potion")))
        val edit = assertNotNull(SaveEditor.apply(sram, listOf(SaveEdit.GiveItem(13, 3)), data, version = version))
        assertEquals(listOf(EditResult.Applied), edit.results)
        val rewritten = assertNotNull(SaveReader.read(edit.sram, version) { GrowthRate.MEDIUM_FAST })
        assertEquals(2L, rewritten.saveIndex)
        assertEquals(BagSlot(13, 3), rewritten.bag.getValue("items").first())
    }
}
