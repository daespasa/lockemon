package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertEquals

class ShowdownExportTest {
    private val data = FakeGameData(
        species = mapOf(
            280 to SpeciesInfo(280, 256, "COMBUSKEN", "Combusken", listOf("fire"), GrowthRate.values().first(), listOf(66, 66)),
        ),
        items = mapOf(1 to ItemInfo(1, "Carbón", "Charcoal", "")),
        moves = mapOf(24 to MoveInfo(24, "", "Double Kick"), 52 to MoveInfo(52, "", "Ember"),
            64 to MoveInfo(64, "", "Peck"), 103 to MoveInfo(103, "", "Bulk Up")),
        abilities = mapOf(66 to AbilityInfo(66, "Mar Llamas", "Blaze")),
    )

    private fun mon(nick: String, item: Int = 1, egg: Boolean = false, moves: List<Int> = listOf(24, 52, 64, 103)) = Pokemon(
        pid = 14, otId = 0, nickname = nick, otName = "", species = 280, heldItem = item, experience = 0,
        friendship = 0, moves = moves, pp = listOf(0, 0, 0, 0),
        evs = Stats(0, 12, 0, 8, 0, 0), ivs = Stats(31, 31, 31, 31, 20, 31),
        isEgg = egg, abilitySlot = 0, metLocation = 0, level = 31, currentHp = null, maxHp = null, stats = null,
    )

    @Test fun exportsCombusken() {
        val expected = """
            Brasa (Combusken) @ Charcoal
            Ability: Blaze
            Level: 31
            EVs: 12 Atk / 8 Spe
            Naive Nature
            IVs: 20 SpA
            - Double Kick
            - Ember
            - Peck
            - Bulk Up
        """.trimIndent()
        assertEquals(expected, ShowdownExport.team(listOf(mon("Brasa")), data))
    }

    @Test fun omitsEggsItemSameNameAndUnknownMoves() {
        val out = ShowdownExport.team(listOf(mon("COMBUSKEN", item = 0, moves = listOf(24, 0, 999, 0)), mon("x", egg = true), mon("Brasa")), data)
        val blocks = out.split("\n\n")
        assertEquals(2, blocks.size)
        assertEquals("Combusken\nAbility: Blaze\nLevel: 31\nEVs: 12 Atk / 8 Spe\nNaive Nature\nIVs: 20 SpA\n- Double Kick", blocks[0])
    }
}
