package dev.lockemon.nds

import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.SaveEdit

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*

class NdsSaveTest {
    private fun fixture(game: Gen4Game): ByteArray {
        val (general, storage, length, excluded) = when (game) {
            Gen4Game.DP -> listOf(0xc100, 0xc100, 0x121e0, 20)
            Gen4Game.PT -> listOf(0xcf2c, 0xcf2c, 0x121e4, 20)
            Gen4Game.HGSS -> listOf(0xf628, 0xf700, 0x12310, 16)
        }
        val bytes = ByteArray(0x80000) { -1 }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun block(start: Int, size: Int, id: Short) {
            bytes.fill(0, start, start + size)
            if (excluded == 20) buffer.putInt(start + size - 20, 1)
            buffer.putInt(start + size - 16, 9)
            buffer.putInt(start + size - 12, size)
            buffer.putInt(start + size - 8, 0x20060623)
            buffer.putShort(start + size - 4, id)
        }
        block(0x40000, general, 0)
        block(0x40000 + storage, length, 1)
        val trainer = 0x40000 + if (game == Gen4Game.PT) 0x68 else 0x64
        buffer.putShort(trainer + 0x10, 123)
        buffer.putShort(trainer + 0x12, 456)
        buffer.putInt(trainer + 0x14, 500)
        bytes[trainer + 0x19] = 7
        bytes[trainer + 0x1a] = -1
        bytes[trainer + 0x1d] = 1
        bytes[trainer + 0x1f] = -1
        buffer.putShort(trainer + 0x22, 2)
        bytes[trainer + 0x24] = 3
        bytes[trainer + 0x25] = 4
        fun checksum(start: Int, size: Int) {
            var crc = 65535
            for (offset in start until start + size - excluded) {
                val x = ((crc ushr 8) xor (bytes[offset].toInt() and 255)).let { it xor (it ushr 4) }
                crc = ((crc shl 8) xor (x shl 12) xor (x shl 5) xor x) and 65535
            }
            buffer.putShort(start + size - 2, crc.toShort())
        }
        checksum(0x40000, general)
        checksum(0x40000 + storage, length)
        return bytes
    }

    @Test fun readsAndEditsAllFamilies() {
        for (game in Gen4Game.entries) {
            val original = fixture(game)
            val save = assertNotNull(NdsSaveFile.parse(original, game))
            val read = NdsSaveReader.read(save)
            assertEquals(123, read.trainerId)
            assertEquals(456, read.secretId)
            assertEquals(7384, read.playSeconds)
            assertEquals(500, read.money)
            assertEquals(if (game == Gen4Game.HGSS) 16 else 8, read.badges)
            assertTrue(read.hallOfFame)
            assertEquals(18, read.boxes.size)
            val changed = NdsSaveEditor.apply(save, listOf(
                SaveEdit.GiveItem(17, 3), SaveEdit.RemoveItem(17, 1),
                SaveEdit.GivePokemon(25, 12), SaveEdit.GiveEgg(133),
            )).sram
            assertContentEquals(original.copyOfRange(0x40000, 0x80000), changed.copyOfRange(0x40000, 0x80000))
            val reopened = assertNotNull(NdsSaveFile.parse(changed, game))
            val result = NdsSaveReader.read(reopened)
            assertEquals(10L, reopened.saveIndex)
            assertEquals(listOf(NdsItem(17, 2)), result.bag.getValue(NdsPocket.MEDICINE))
            val gift = assertNotNull(result.boxes[0][0])
            assertEquals(12, gift.level)
            assertEquals(3002, gift.metLocation)
            val pk4 = assertNotNull(NdsPokemonCodec.decrypt(reopened.storage().copyOfRange(game.firstBox, game.firstBox + 136)))
            assertEquals(3002, pk4.u16(0x80))
            assertEquals(if (game == Gen4Game.DP) 0 else 3002, pk4.u16(0x46))
            assertTrue(assertNotNull(result.boxes[0][1]).isEgg)
            assertTrue(result.boxes.last().all { it == null })
            changed[0] = (changed[0].toInt() xor 1).toByte()
            assertEquals(9L, assertNotNull(NdsSaveFile.parse(changed, game)).saveIndex)
            original[0x40000] = (original[0x40000].toInt() xor 1).toByte()
            assertNull(NdsSaveFile.parse(original, game))
        }
    }

    @Test fun textRoundTripsInternationalAndKoreanGlyphs() {
        val text = "¡Ñandú?¿é가"
        assertEquals(text, NdsCharset.decode(NdsCharset.encode(text, 22)))
    }

    @Test fun verifiesExternalCryptoVectorsIncludingPartyTail() {
        val vectors = mapOf(
            3 to "5b3e18a5fb60e7d169e611d6b9886a2fed30a6b5df19359310004f46871cdaa7",
            19 to "d84fbbf4cacdb08305645b4e3bef194aa84eaa47d117a817d1b8f7133ffb1c3c",
            31 to "0f490472d8baf3f40da1fffaf1eddaa2f5daacf8d2aad9c13d8ec0f797765583",
        )
        for ((shuffle, expected) in vectors) {
            val raw = ByteArray(236) { (it * 41 + 7).toByte() }
            raw.put32(0, ((shuffle shl 13) or 3).toLong())
            raw.put32(4, 0)
            val encrypted = NdsPokemonCodec.encrypt(raw)
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(encrypted)
            assertEquals(expected, digest.joinToString("") { "%02x".format(it) })
            val decoded = assertNotNull(NdsPokemonCodec.decrypt(encrypted))
            assertContentEquals(raw.copyOfRange(8, raw.size), decoded.copyOfRange(8, decoded.size))
            encrypted[56] = (encrypted[56].toInt() xor 1).toByte()
            assertNull(NdsPokemonCodec.decrypt(encrypted))
        }
    }

    @Test fun readsPartyDaycareMapAndBoxNamesAndExportsShowdown() {
        val game = Gen4Game.HGSS
        val initial = assertNotNull(NdsSaveFile.parse(fixture(game), game))
        val populated = NdsSaveEditor.apply(initial, listOf(SaveEdit.GivePokemon(479, 28), SaveEdit.GiveEgg(133))).sram
        val save = assertNotNull(NdsSaveFile.parse(populated, game))
        val general = save.general()
        val storage = save.storage()
        general.put16(0x1234, 77)
        general[0x94] = 1
        val rotom = assertNotNull(NdsPokemonCodec.decrypt(storage.copyOfRange(0, 136)))
        val party = rotom.copyOf(236)
        party[0x40] = ((2 shl 3) or (2 shl 1)).toByte()
        party.put16(0x0a, 234)
        party.put16(0x46, 182)
        party.put16(0x28, 85)
        party[0x8c] = 28
        party.put16(0x8e, 22)
        NdsPokemonCodec.encrypt(party).copyInto(general, 0x98)
        storage.copyInto(general, 0x15fc, 136, 272)
        NdsCharset.encode("Cañón", 40).copyInto(storage, 0x12008)

        val summary = NdsSaveReader.read(assertNotNull(NdsSaveFile.parse(save.withBlocks(general, storage), game)))
        val mon = assertNotNull(summary.party.single())
        assertEquals(182, mon.metLocation)
        assertEquals(22, mon.currentHp)
        assertEquals(77, summary.location)
        assertEquals("Cañón", summary.boxNames.first())
        assertTrue(assertNotNull(summary.daycare[0]).isEgg)
        val export = ShowdownExport.team(summary.party + summary.daycare)
        assertTrue(export.startsWith("Rotom-Wash @ Leftovers"), export)
        assertContains(export, "Ability: Levitate")
        assertContains(export, "- Thunderbolt")
        assertFalse(export.contains("Eevee"))
    }

    @Test fun requiresConsistentBlocksAndPreservesSplitSinnohBackup() {
        for (game in Gen4Game.entries) {
            val bytes = fixture(game)
            val offset = game.storageOffset
            bytes.copyInto(bytes, offset, 0x40000 + offset, 0x40000 + offset + game.storageSize)
            bytes.fill(-1, 0x40000 + offset, 0x40000 + offset + game.storageSize)
            if (game == Gen4Game.HGSS) {
                assertNull(NdsSaveFile.parse(bytes, game))
                continue
            }
            val split = assertNotNull(NdsSaveFile.parse(bytes, game))
            assertEquals(1, split.generalSlot)
            assertEquals(0, split.storageSlot)
            val edited = split.withBlocks(split.general(), split.storage())
            val latest = assertNotNull(NdsSaveFile.parse(edited, game))
            assertEquals(0, latest.generalSlot)
            assertEquals(1, latest.storageSlot)
            assertEquals(10L, latest.saveIndex)
            edited[0x40000 + offset] = (edited[0x40000 + offset].toInt() xor 1).toByte()
            assertEquals(9L, assertNotNull(NdsSaveFile.parse(edited, game)).saveIndex)
        }
    }

    @Test fun encryptedEmptySlotsAreWritableButCorruptSlotsArePreserved() {
        val game = Gen4Game.PT
        val initial = assertNotNull(NdsSaveFile.parse(fixture(game), game))
        val blank = NdsPokemonCodec.encrypt(ByteArray(136))
        assertTrue(blank.any { it != 0.toByte() })
        val damaged = blank.copyOf().apply { this[55] = (this[55].toInt() xor 1).toByte() }
        val storage = initial.storage()
        damaged.copyInto(storage, 4)
        blank.copyInto(storage, 4 + 136)
        val save = assertNotNull(NdsSaveFile.parse(initial.withBlocks(initial.general(), storage), game))
        assertEquals(1, NdsSaveReader.read(save).undecodable)
        val edited = assertNotNull(NdsSaveFile.parse(NdsSaveEditor.apply(save, listOf(SaveEdit.GivePokemon(25, 4))).sram, game))
        assertContentEquals(damaged, edited.storage().copyOfRange(4, 4 + 136))
        assertEquals(25, NdsSaveReader.read(edited).boxes[0][1]?.species)
    }

    @Test fun fullGiftBoxesNeverUseReservedBoxAndInvalidEditsLeaveSourceUntouched() {
        val game = Gen4Game.DP
        val initial = assertNotNull(NdsSaveFile.parse(fixture(game), game))
        val storage = initial.storage()
        for (box in 0 until 17) {
            for (slot in 0 until 30) storage[game.boxSlot(box, slot)] = 1
        }
        val crowded = assertNotNull(NdsSaveFile.parse(initial.withBlocks(initial.general(), storage), game))
        val outcome = NdsSaveEditor.apply(crowded, listOf(SaveEdit.GiveItem(17, 1), SaveEdit.GiveEgg(25)))
        assertEquals(listOf(EditResult.Applied, EditResult.Failed("boxes_full")), outcome.results)
        val summary = NdsSaveReader.read(assertNotNull(NdsSaveFile.parse(outcome.sram, game)))
        assertEquals(listOf(NdsItem(17, 1)), summary.bag.getValue(NdsPocket.MEDICINE))
        assertTrue(summary.boxes.last().all { it == null })
    }

    @Test fun mixedEditsAndFailedOnlyBatch() {
        val game = Gen4Game.DP
        val initial = assertNotNull(NdsSaveFile.parse(fixture(game), game))
        val general = initial.general()
        repeat(40) { slot ->
            general.put16(0x624 + 0x51c + slot * 4, 17)
            general.put16(0x624 + 0x51c + slot * 4 + 2, 1)
        }
        val original = initial.withBlocks(general, initial.storage())
        val save = assertNotNull(NdsSaveFile.parse(original, game))
        val failures = listOf(SaveEdit.RemoveItem(18, 1), SaveEdit.RemoveItem(17, 2), SaveEdit.GiveItem(112, 1),
            SaveEdit.GiveItem(18, 1), SaveEdit.GivePokemon(25, 101))
        val expected = listOf("not_enough", "not_enough", "unknown_item", "bag_full", "invalid").map { EditResult.Failed(it) }
        val mixed = NdsSaveEditor.apply(save, failures + SaveEdit.GiveItem(1, 1))
        assertEquals(expected + EditResult.Applied, mixed.results)
        val changed = assertNotNull(NdsSaveFile.parse(mixed.sram, game))
        assertEquals(save.saveIndex + 1, changed.saveIndex)
        assertEquals(listOf(NdsItem(1, 1)), NdsSaveReader.read(changed).bag.getValue(NdsPocket.BALLS))
        for (edits in listOf(failures, emptyList())) {
            val result = NdsSaveEditor.apply(save, edits)
            assertEquals(if (edits.isEmpty()) emptyList() else expected, result.results)
            assertContentEquals(original, result.sram)
            assertEquals(save.saveIndex, assertNotNull(NdsSaveFile.parse(result.sram, game)).saveIndex)
        }
    }

    @Test fun readsHighSlotsCompactsRemovalsAndSortsMachinesAndBerries() {
        for (game in Gen4Game.entries) {
            val save = assertNotNull(NdsSaveFile.parse(fixture(game), game))
            val general = save.general()
            val hgss = game == Gen4Game.HGSS
            val medicine = game.bag + if (hgss) 0x520 else 0x51c
            val battle = game.bag + if (hgss) 0x720 else 0x6f8
            val berries = game.bag + if (hgss) 0x5c0 else 0x5bc
            val machines = game.bag + 0x35c
            fun item(offset: Int, slot: Int, id: Int) {
                general.put16(offset + slot * 4, id)
                general.put16(offset + slot * 4 + 2, 1)
            }
            item(medicine, 37, 17)
            item(medicine, 38, 18)
            item(medicine, 39, 19)
            item(battle, 28, 55)
            item(battle, 29, 56)
            item(machines, if (hgss) 100 else 99, 330)
            item(berries, 63, 151)
            val original = assertNotNull(NdsSaveFile.parse(save.withBlocks(general, save.storage()), game))
            val bag = NdsSaveReader.read(original).bag
            assertEquals(listOf(17, 18, 19), bag.getValue(NdsPocket.MEDICINE).map(NdsItem::id))
            assertEquals(listOf(55, 56), bag.getValue(NdsPocket.BATTLE).map(NdsItem::id))
            assertEquals(listOf(330), bag.getValue(NdsPocket.MACHINES).map(NdsItem::id))
            val outcome = NdsSaveEditor.apply(original, listOf(
                SaveEdit.RemoveItem(19, 1), SaveEdit.RemoveItem(18, 1), SaveEdit.RemoveItem(56, 1),
                SaveEdit.GiveItem(328, 1), SaveEdit.GiveItem(149, 1),
            ))
            assertEquals(List(5) { EditResult.Applied }, outcome.results)
            val edited = assertNotNull(NdsSaveFile.parse(outcome.sram, game)).general()
            for ((offset, ids) in mapOf(medicine to listOf(17, 0), battle to listOf(55, 0),
                machines to listOf(328, 330, 0), berries to listOf(149, 151, 0))) {
                assertEquals(ids, ids.indices.map { edited.u16(offset + it * 4) })
            }
            assertEquals(0L, edited.u32(medicine + 39 * 4))
            assertEquals(0L, edited.u32(battle + 29 * 4))
        }
    }

    @Test fun realSaveOptIn() {
        val path = System.getenv("LOCKEMON_TEST_NDS_GEN4_SAVE")
        org.junit.Assume.assumeTrue(!path.isNullOrBlank())
        val file = java.io.File(checkNotNull(path))
        assertEquals(NdsSaveFile.SIZE.toLong(), file.length())
        val bytes = file.readBytes()
        assertTrue(Gen4Game.entries.any { NdsSaveFile.parse(bytes, it) != null })
    }
}
