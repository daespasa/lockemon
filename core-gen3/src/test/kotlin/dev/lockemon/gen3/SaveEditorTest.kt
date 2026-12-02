package dev.lockemon.gen3

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaveEditorTest {
    private val torchic = SpeciesInfo(280, 255, "Torchic", "Torchic", listOf("fire"), GrowthRate.MEDIUM_SLOW, listOf(66), eggCycles = 20)
    private val data = FakeGameData(
        species = mapOf(280 to torchic),
        items = mapOf(13 to ItemInfo(13, "Poción", "Potion", "", "items"), 68 to ItemInfo(68, "Caramelo raro", "Rare Candy", "", "items")),
        moves = mapOf(10 to MoveInfo(10, "Arañazo", "Scratch", 35), 45 to MoveInfo(45, "Gruñido", "Growl", 40),
            52 to MoveInfo(52, "Ascuas", "Ember", 25), 116 to MoveInfo(116, "Foco Energía", "Focus Energy", 30)),
        learnsets = mapOf(280 to listOf(1 to 10, 1 to 45, 7 to 116, 10 to 52, 16 to 64)),
    )
    private val key = 0x12345678L
    private fun put16(b: ByteArray, o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
    private fun put32(b: ByteArray, o: Int, v: Long) { put16(b, o, (v and 0xFFFF).toInt()); put16(b, o + 2, (v ushr 16).toInt()) }

    private fun save(fillBoxes: Int = 0): ByteArray {
        val b1 = ByteArray(15752); val b2 = ByteArray(3884); val st = ByteArray(33744)
        Gen3Charset.encode("ESME", 7).copyInto(b2, 0)
        put16(b2, 0x0A, 1234); put16(b2, 0x0C, 4321); put32(b2, 0xAC, key)
        val filler = PokemonCodec.encode(Pokemon(99, 1, "X", "Y", 280, 0, 100, 70, listOf(10, 0, 0, 0), listOf(35, 0, 0, 0),
            Stats(0, 0, 0, 0, 0, 0), Stats(1, 1, 1, 1, 1, 1), false, 0, 0, null, null, null, null), party = false)
        for (slot in 0 until fillBoxes) filler.copyInto(st, 4 + slot * 80)
        return SaveBuilder.build(b1, b2, st)
    }
    private fun read(sram: ByteArray) = assertNotNull(SaveReader.read(sram, GameVersion.EMERALD_ES) { GrowthRate.MEDIUM_SLOW })

    @Test fun giveItemAddsToPocket() {
        val out = assertNotNull(SaveEditor.apply(save(), listOf(SaveEdit.GiveItem(13, 3)), data))
        assertEquals(listOf(EditResult.Applied), out.results)
        assertEquals(BagSlot(13, 3), read(out.sram).bag["items"]!![0])
    }

    @Test fun giveItemStacksExisting() {
        val first = SaveEditor.apply(save(), listOf(SaveEdit.GiveItem(68, 2)), data)!!.sram
        val out = SaveEditor.apply(first, listOf(SaveEdit.GiveItem(68, 5)), data)!!
        assertEquals(BagSlot(68, 7), read(out.sram).bag["items"]!![0])
        assertEquals(0, read(out.sram).bag["items"]!![1].item) // no abre otra ranura
    }

    @Test fun removeItemNotEnoughLeavesSaveUntouched() {
        val sram = SaveEditor.apply(save(), listOf(SaveEdit.GiveItem(13, 1)), data)!!.sram
        val out = SaveEditor.apply(sram, listOf(SaveEdit.RemoveItem(13, 2)), data)!!
        assertEquals(listOf<EditResult>(EditResult.Failed("not_enough")), out.results)
        assertContentEquals(sram, out.sram)
    }

    @Test fun removeItemEmptiesSlot() {
        val sram = SaveEditor.apply(save(), listOf(SaveEdit.GiveItem(13, 2)), data)!!.sram
        val out = SaveEditor.apply(sram, listOf(SaveEdit.RemoveItem(13, 2)), data)!!
        assertEquals(BagSlot(0, 0), read(out.sram).bag["items"]!![0])
    }

    @Test fun givePokemonGoesToFirstFreeBoxSlot() {
        val out = SaveEditor.apply(save(fillBoxes = 2), listOf(SaveEdit.GivePokemon(280, 10)), data, Random(1))!!
        assertEquals(listOf(EditResult.Applied), out.results)
        val mon = assertNotNull(read(out.sram).boxes[0][2])
        assertEquals(280, mon.species); assertEquals(10, mon.level); assertEquals(false, mon.isEgg)
        assertEquals(1234L + 4321L * 65536, mon.otId); assertEquals("ESME", mon.otName)
        assertEquals(listOf(10, 45, 116, 52), mon.moves); assertEquals(listOf(35, 40, 30, 25), mon.pp)
        assertEquals("TORCHIC", mon.nickname)
    }

    @Test fun givePokemonBoxesFullFails() {
        val sram = save(fillBoxes = 13 * 30)
        val out = SaveEditor.apply(sram, listOf(SaveEdit.GivePokemon(280, 5)), data)!!
        assertEquals(listOf<EditResult>(EditResult.Failed("boxes_full")), out.results)
        assertContentEquals(sram, out.sram)
    }

    @Test fun giveEggIsEgg() {
        val out = SaveEditor.apply(save(), listOf(SaveEdit.GiveEgg(280)), data, Random(2))!!
        val egg = assertNotNull(read(out.sram).boxes[0][0])
        assertTrue(egg.isEgg); assertEquals(20, egg.friendship); assertEquals(280, egg.species)
    }

    @Test fun unknownSpeciesAndItemFail() {
        val out = SaveEditor.apply(save(), listOf(SaveEdit.GivePokemon(999, 5), SaveEdit.GiveItem(500, 1)), data)!!
        assertEquals(listOf<EditResult>(EditResult.Failed("unknown_species"), EditResult.Failed("unknown_item")), out.results)
    }

    @Test fun newSaveHasHigherIndexAndOldSlotIntact() {
        val sram = save()
        val out = SaveEditor.apply(sram, listOf(SaveEdit.GiveItem(13, 1)), data)!!
        assertEquals(SaveFile.parse(sram)!!.saveIndex + 1, SaveFile.parse(out.sram)!!.saveIndex)
        assertContentEquals(sram.copyOfRange(0, 0xE000), out.sram.copyOfRange(0, 0xE000))
    }

    @Test fun unreadableSaveReturnsNull() {
        assertNull(SaveEditor.apply(ByteArray(0x20000) { 0xFF.toByte() }, listOf(SaveEdit.GiveItem(13, 1)), data))
    }

    @Test fun editsDecodeFromServerJson() {
        val json = kotlinx.serialization.json.Json
        assertEquals(SaveEdit.GiveItem(68, 2), json.decodeFromString(SaveEdit.serializer(), """{"op":"give_item","item":68,"qty":2}"""))
        assertEquals(SaveEdit.GiveEgg(280), json.decodeFromString(SaveEdit.serializer(), """{"op":"give_egg","species":280}"""))
    }

    @Test fun outOfRangeEditsFailWithoutWriting() {
        val sram = save()
        val out = SaveEditor.apply(sram, listOf(SaveEdit.GiveItem(13, 0), SaveEdit.RemoveItem(13, -5), SaveEdit.GiveItem(13, Int.MAX_VALUE),
            SaveEdit.GivePokemon(280, 0), SaveEdit.GivePokemon(280, 200), SaveEdit.GiveEgg(0)), data)!!
        assertEquals(List(6) { EditResult.Failed("invalid") }, out.results)
        assertContentEquals(sram, out.sram)
    }
}
