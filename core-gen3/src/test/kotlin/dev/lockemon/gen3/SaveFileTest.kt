package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SaveFileTest {
    private val b1 = SaveBuilder.block1()
    private val b2 = SaveBuilder.block2()
    private val st = SaveBuilder.storage()

    @Test fun roundTripBlocks() {
        val s = assertNotNull(SaveFile.parse(SaveBuilder.build(b1, b2, st)))
        assertContentEquals(b1, s.block1); assertContentEquals(b2, s.block2); assertContentEquals(st, s.storage)
    }

    @Test fun roundTripWithRotatedSections() {
        val s = assertNotNull(SaveFile.parse(SaveBuilder.build(b1, b2, st, rotation = 5)))
        assertContentEquals(b1, s.block1); assertContentEquals(b2, s.block2); assertContentEquals(st, s.storage)
    }

    @Test fun picksHigherSaveIndex() {
        val a = SaveBuilder.build(b1, b2, st, saveIndex = 5, slot = 0)
        val b = SaveBuilder.build(b1.copyOf().also { it[0] = 99 }, b2, st, saveIndex = 6, slot = 1, base = a)
        val s = assertNotNull(SaveFile.parse(b))
        assertEquals(6, s.saveIndex); assertEquals(99, s.block1[0].toInt())
    }

    @Test fun corruptSectionFallsBackToOtherSlot() {
        val a = SaveBuilder.build(b1, b2, st, saveIndex = 5, slot = 0)
        val b = SaveBuilder.build(b1, b2, st, saveIndex = 6, slot = 1, base = a)
        b[0xE000 + 2 * 0x1000 + 10] = (b[0xE000 + 2 * 0x1000 + 10] + 1).toByte() // sección con id 2
        assertEquals(5, assertNotNull(SaveFile.parse(b)).saveIndex)
    }

    @Test fun rtcFooterIsParsedAndPreserved() {
        val footer = ByteArray(16) { (0xA0 + it).toByte() }
        val sram = SaveBuilder.build(b1, b2, st, saveIndex = 3) + footer // mGBA añade 16 bytes de RTC (0x20010)
        val s = assertNotNull(SaveFile.parse(sram))
        assertContentEquals(b1, s.block1)
        val out = s.withBlocks()
        assertEquals(0x20010, out.size)
        assertContentEquals(footer, out.copyOfRange(0x20000, 0x20010))
        assertEquals(4, assertNotNull(SaveFile.parse(out)).saveIndex)
    }

    @Test fun tooShortSramIsRejected() = assertNull(SaveFile.parse(ByteArray(0x1FFFF)))

    @Test fun emptySaveReportsNoValidSlot() =
        assertNull(SaveFile.parse(ByteArray(0x20000) { 0xFF.toByte() }))

    @Test fun withBlocksWritesInactiveSlotAndBumpsIndex() {
        val orig = SaveBuilder.build(b1, b2, st, saveIndex = 7, slot = 0, rotation = 3)
        val s = assertNotNull(SaveFile.parse(orig))
        val nb1 = b1.copyOf().also { it[100] = 42 }
        val out = s.withBlocks(block1 = nb1)
        assertContentEquals(orig.copyOfRange(0, 0xE000), out.copyOfRange(0, 0xE000)) // respaldo intacto
        val n = assertNotNull(SaveFile.parse(out))
        assertEquals(8, n.saveIndex)
        assertContentEquals(nb1, n.block1); assertContentEquals(b2, n.block2); assertContentEquals(st, n.storage)
        // rotación desplazada una posición, como el juego: la sección 0 pasa de la posición 3 a la 4
        assertEquals(0, out[0xE000 + 4 * 0x1000 + 0xFF4].toInt())
        // y vuelve a la ranura A en el guardado siguiente
        assertEquals(9, assertNotNull(SaveFile.parse(n.withBlocks())).saveIndex)
    }

    @Test fun withBlocksPreservesBytesBeyondUsefulData() {
        val dirty = SaveBuilder.build(b1, b2, st, saveIndex = 1)
        dirty[3884 + 5] = 0x5A // cola de la sección 0 (posición 0), fuera de los bytes útiles
        val out = assertNotNull(SaveFile.parse(dirty)).withBlocks()
        assertEquals(0x5A, out[0xE000 + 1 * 0x1000 + 3884 + 5].toInt()) // sección 0 ahora en posición 1
    }

    // 3968 B de 0x01: 992 palabras x 0x01010101 = 0xE3E3E3E0 (mod 2^32); 0xE3E3 + 0xE3E0 = 0x1C7C3 -> 0xC7C3
    @Test fun checksumKnownAnswer3968() =
        assertEquals(0xC7C3, SaveFile.checksum(ByteArray(3968) { 1 }, 0, 3968))

    // 3884 B: 971 palabras x 0x01010101 = 0xCECECECB; 0xCECE + 0xCECB = 0x19D99 -> 0x9D99
    @Test fun checksumKnownAnswer3884() =
        assertEquals(0x9D99, SaveFile.checksum(ByteArray(3884) { 1 }, 0, 3884))
}
