package dev.lockemon.nds

import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.SaveEdit
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertContentEquals

class Gen5SaveTest {
    @Test
    fun bothLayoutsVerifyBlocksAndKeepPreviousSlotOnEdit() {
        for (game in Gen5Game.entries) {
            val bytes = ByteArray(0x80000)
            fixture(bytes, game, 0, 0xffffffffL, 7)
            fixture(bytes, game, game.slotSize, 0, 255)
            val newest = assertNotNull(Gen5SaveFile.parse(bytes, game))
            assertEquals(0L, newest.saveIndex)
            assertEquals(8, newest.progress().badges)
            assertEquals(1234, newest.progress().trainerId)
            val edited = newest.withData(newest.copyData().apply { put32(game.misc, 123456L) })
            assertContentEquals(bytes.copyOfRange(game.slotSize, game.slotSize * 2),
                edited.copyOfRange(game.slotSize, game.slotSize * 2))
            val restored = assertNotNull(Gen5SaveFile.parse(edited, game))
            assertEquals(1L, restored.saveIndex)
            assertEquals(123456L, restored.copyData().u32(game.misc))
            bytes[game.slotSize + 0x18e08] = 9
            assertEquals(0xffffffffL, assertNotNull(Gen5SaveFile.parse(bytes, game)).saveIndex)
            bytes[0x19414] = 0
            assertNull(Gen5SaveFile.parse(bytes, game))
        }
    }

    @Test
    fun pk5EditRoundTripPreservesAllBoxesAndBagPocketIds() {
        for (edition in listOf(Gen5Edition.BLACK, Gen5Edition.BLACK_2, Gen5Edition.BOUNDLESS_BLACK_2)) {
            val bytes = ByteArray(0x80000)
            fixture(bytes, edition.game, 0, 7, 255)
            val result = assertNotNull(edition.apply(bytes, listOf(
                SaveEdit.RemoveItem(17, 1),
                SaveEdit.GivePokemon(495, 12),
                SaveEdit.GiveEgg(498),
                SaveEdit.GiveItem(50, 2),
            )))
            assertEquals(listOf(EditResult.Failed("not_enough"), EditResult.Applied, EditResult.Applied,
                EditResult.Applied), result.results)
            val summary = assertNotNull(edition.read(result.sram))
            assertEquals(24, summary.boxes.size)
            val mon = assertNotNull(summary.boxes.first()[0])
            assertEquals(495, mon.species)
            assertEquals(12, mon.level)
            assertEquals(30002, mon.metLocation)
            assertEquals(498, summary.boxes.first()[1]?.species)
            assertEquals(true, summary.boxes.first()[1]?.isEgg)
            assertEquals(listOf(NdsItem(50, 2)), summary.bag[NdsPocket.MEDICINE])
            assertEquals(8L, summary.saveIndex)
            val failed = assertNotNull(edition.apply(result.sram, listOf(SaveEdit.RemoveItem(50, 3))))
            assertContentEquals(result.sram, failed.sram)
        }
    }

    @Test
    fun editorReservesBox24EvenIfItIsTheOnlyEmptyBox() {
        val bytes = ByteArray(0x80000)
        val edition = Gen5Edition.BLACK_2
        val mon = ByteArray(NdsPokemonCodec.STORED_SIZE).apply { put16(8, 495) }
        val encrypted = NdsPokemonCodec.encrypt(mon)
        for (box in 0 until 23) for (slot in 0 until 30) encrypted.copyInto(bytes, boxSlot5(box, slot))
        fixture(bytes, edition.game, 0, 7, 0)
        val result = assertNotNull(edition.apply(bytes, listOf(SaveEdit.GivePokemon(495, 5))))
        assertEquals(listOf(EditResult.Failed("boxes_full")), result.results)
        assertContentEquals(bytes, result.sram)
    }

    @Test
    fun pk5PartyReadsStoredNatureAndHiddenAbility() {
        val raw = ByteArray(220)
        raw.put32(0, 7L)
        raw.put16(8, 495)
        raw[0x15] = 126.toByte()
        raw[0x41] = 13
        raw[0x42] = 1
        raw[0x8c] = 28
        raw.put16(0x8e, 61)
        Gen5Charset.encode("Niña", 22).copyInto(raw, 0x48)
        val mon = assertNotNull(NdsPokemonCodec.decode(NdsPokemonCodec.encrypt(raw), Gen5Game.B2W2))
        assertEquals(13, mon.nature)
        assertEquals(true, mon.hiddenAbility)
        assertEquals(126, mon.ability)
        assertEquals(28, mon.level)
        assertEquals(61, mon.currentHp)
        assertEquals("Niña", mon.nickname)
    }

    @Test
    fun readsOptionalBoundlessBlack2Save() {
        val path = System.getenv("LOCKEMON_TEST_NDS_B2_SAVE")
        assumeTrue("Set LOCKEMON_TEST_NDS_B2_SAVE to test a local user-provided save", !path.isNullOrBlank())
        val file = Path.of(requireNotNull(path))
        assertEquals(0x80000L, Files.size(file))
        val data = Files.readAllBytes(file)
        val summary = assertNotNull(Gen5Edition.BOUNDLESS_BLACK_2.read(data))
        assertEquals(24, summary.boxes.size)
        val edition = Gen5Edition.BOUNDLESS_BLACK_2
        val copy = assertNotNull(edition.apply(data, listOf(SaveEdit.GiveItem(17, 1))))
        if (copy.results == listOf(EditResult.Applied)) {
            assertEquals((summary.saveIndex + 1) and 0xffffffffL, edition.saveIndex(copy.sram))
        } else {
            assertContentEquals(data, copy.sram)
        }
    }

    private fun fixture(bytes: ByteArray, game: Gen5Game, base: Int, index: Long, badges: Int) {
        bytes.put16(base + 0x19414, 1234)
        bytes.put16(base + 0x19416, 4321)
        bytes[base + game.misc + 4] = badges.toByte()
        bytes.put32(base + game.counter, index)
        val table = game.blocks.last()
        bytes.put32(base + game.counter + 4, (table.crc + 2).toLong())
        for ((offset, length, crc, mirror) in game.blocks) {
            val value = NdsSaveFile.crc16(bytes, base + offset, base + offset + length)
            bytes.put16(base + crc, value)
            bytes.put16(base + mirror, value)
        }
    }
}
