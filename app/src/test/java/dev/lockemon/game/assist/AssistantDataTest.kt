package dev.lockemon.game.assist

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class AssistantDataTest {
    @Test
    fun dualTypesCompoundDamageAndPreserveGenThreeThroughFiveImmunities() {
        assertEquals(16, TypeChart.quarters(BattleType.ICE, listOf(BattleType.DRAGON, BattleType.FLYING)))
        assertEquals(1, TypeChart.quarters(BattleType.BUG, listOf(BattleType.FIGHTING, BattleType.STEEL)))
        assertEquals(0, TypeChart.quarters(BattleType.ELECTRIC, listOf(BattleType.WATER, BattleType.GROUND)))
        assertEquals(2, TypeChart.quarters(BattleType.GHOST, listOf(BattleType.STEEL)))
        assertEquals(4, TypeChart.quarters(BattleType.ROCK, listOf(BattleType.FLYING, BattleType.STEEL)))
    }

    @Test
    fun readsWildBattleTrainerSwitchAndMapTransitionAndHidesStaleOpponent() {
        val (bytes, ram) = state()
        val sha1 = "f3ae088181bf583e55daf962a92bb46f4f1d07b7"
        val enemy = 0x21000 + 0x24084 + 0x58
        assertEquals(MapPosition(0, 16), EmeraldBattleReader.read(sha1, bytes)?.map)
        assertFalse(EmeraldBattleReader.read(sha1, bytes)!!.trainerBattle)
        assertEquals(25, EmeraldBattleReader.read(sha1, bytes)?.opponents?.single()?.species)
        ram.putInt(0x21000 + 0x22fec, 8)
        ram.putShort(enemy, 4)
        bytes[enemy + 0x21] = 10
        bytes[enemy + 0x22] = 10
        assertEquals(listOf(BattleType.FIRE), EmeraldBattleReader.read(sha1, bytes)?.opponents?.single()?.types)
        assertTrue(EmeraldBattleReader.read(sha1, bytes)!!.trainerBattle)
        bytes[0x19000 + 0x26f9] = 0
        bytes[0x21000 + 0x1005] = 17
        assertTrue(EmeraldBattleReader.read(sha1, bytes)!!.opponents.isEmpty())
        assertEquals(MapPosition(0, 17), EmeraldBattleReader.read(sha1, bytes)?.map)
        assertNull(EmeraldBattleReader.read("0".repeat(40), bytes))
        ram.putInt(0, 0x0100000a)
        assertNull(EmeraldBattleReader.read(sha1, bytes))
    }

    private fun state(): Pair<ByteArray, ByteBuffer> {
        val bytes = ByteArray(0x61000)
        val ram = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        ram.putInt(0, 0x0100000b)
        "BPEE".encodeToByteArray().copyInto(bytes, 0x1c)
        ram.putInt(0x19000 + 0x5d8c, 0x02001000)
        bytes[0x21000 + 0x1005] = 16
        bytes[0x19000 + 0x26f9] = 2
        bytes[0x21000 + 0x2406c] = 2
        bytes[0x21000 + 0x24077] = 1
        val mon = 0x21000 + 0x24084 + 0x58
        ram.putShort(mon, 25)
        for (i in 2..10 step 2) ram.putShort(mon + i, 16)
        bytes[mon + 0x21] = 13
        bytes[mon + 0x22] = 13
        bytes[mon + 0x2a] = 5
        ram.putShort(mon + 0x28, 12)
        ram.putShort(mon + 0x2c, 15)
        return bytes to ram
    }
}
