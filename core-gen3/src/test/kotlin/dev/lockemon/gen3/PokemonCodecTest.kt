package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PokemonCodecTest {
    // pid % 24 == 13 -> orden EGMA (no identidad)
    private val pid = 0x1234_5600L + 13 - (0x1234_5600L % 24) + 24 * 3
    private fun mon(party: Boolean, egg: Boolean = false) = Pokemon(
        pid, 0xABCD_1234L, "Ñandú", "ASH", 277, 13, 1250L, 70, listOf(33, 45, 0, 99), listOf(35, 40, 0, 5),
        Stats(0, 252, 4, 0, 252, 0), Stats(31, 30, 29, 1, 0, 17), egg, 1, 16,
        if (party) 22 else null, if (party) 60 else null, if (party) 65 else null,
        if (party) Stats(65, 40, 30, 35, 50, 33) else null,
        ppBonuses = 0, metLevel = 0,
    )

    @Test fun pidOrderIsNotIdentity() = assertEquals(13, (pid % 24).toInt())

    @Test fun roundTripParty() {
        val p = mon(true)
        val bytes = PokemonCodec.encode(p, true)
        assertEquals(100, bytes.size)
        assertEquals(p, PokemonCodec.decode(bytes, 0, true))
    }

    @Test fun roundTripBox() {
        val p = mon(false)
        val bytes = PokemonCodec.encode(p, false)
        assertEquals(80, bytes.size)
        assertEquals(p, PokemonCodec.decode(bytes, 0, false))
    }

    @Test fun decodesAtOffset() {
        val bytes = ByteArray(7) + PokemonCodec.encode(mon(true), true)
        assertEquals(mon(true), PokemonCodec.decode(bytes, 7, true))
    }

    @Test fun decodesHandBuiltBytes() {
        // Construido a mano, sin pasar por el codec: orden EGMA, clave pid xor otId.
        val b = ByteArray(80)
        fun w16(o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
        fun w32(o: Int, v: Long) { w16(o, (v and 0xFFFF).toInt()); w16(o + 2, (v ushr 16).toInt()) }
        w32(0, pid); w32(4, 0xABCD_1234L)
        val e = 0x20; val g = 0x2C; val m = 0x38; val a = 0x44   // EGMA
        w16(g, 277); w16(g + 2, 13); w32(g + 4, 1250); b[g + 9] = 70
        b[g + 8] = 0b11100100.toByte()       // Slots: 0, 1, 2 y 3 Más PP.
        w16(a, 33); w16(a + 8, 35)
        b[e] = 1; b[e + 1] = 2; b[e + 2] = 3; b[e + 3] = 4; b[e + 4] = 5; b[e + 5] = 6
        b[m + 1] = 16
        w16(m + 2, 22 or (3 shl 7) or (4 shl 11))
        w32(m + 4, 1L or (2L shl 5) or (3L shl 10) or (4L shl 15) or (5L shl 20) or (6L shl 25) or (1L shl 30) or (1L shl 31))
        var sum = 0
        for (i in 0 until 24) sum += (b[0x20 + 2 * i].toInt() and 0xFF) or ((b[0x21 + 2 * i].toInt() and 0xFF) shl 8)
        w16(0x1C, sum and 0xFFFF)
        val key = pid xor 0xABCD_1234L
        for (i in 0 until 12) { val o = 0x20 + 4 * i
            w32(o, (((b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)) xor key)) }
        val p = assertNotNull(PokemonCodec.decode(b, 0, false))
        assertEquals(277, p.species); assertEquals(13, p.heldItem); assertEquals(1250L, p.experience); assertEquals(70, p.friendship)
        assertEquals(33, p.moves[0]); assertEquals(35, p.pp[0]); assertEquals(16, p.metLocation)
        assertEquals(22, p.metLevel)
        assertEquals(listOf(35, 42, 49, 56), (0..3).map { p.maxPp(it, 35) })
        assertEquals(p, PokemonCodec.decode(PokemonCodec.encode(p, false), 0, false))
        assertEquals(Stats(1, 2, 3, 4, 5, 6), p.evs); assertEquals(Stats(1, 2, 3, 4, 5, 6), p.ivs)
        assertTrue(p.isEgg); assertEquals(1, p.abilitySlot)
    }

    @Test fun decodesHandBuiltPartyBlock() {
        val b = ByteArray(100)
        fun w16(o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
        // pid 0 y otId 0: clave 0 y orden GAEM, sin cifrado efectivo
        w16(0x20, 277)                       // especie
        w16(0x1C, 277)                       // checksum
        b[0x54] = 22; w16(0x56, 60); w16(0x58, 65)
        w16(0x5A, 40); w16(0x5C, 30); w16(0x5E, 35); w16(0x60, 50); w16(0x62, 33)
        val p = assertNotNull(PokemonCodec.decode(b, 0, true))
        assertEquals(22, p.level); assertEquals(60, p.currentHp); assertEquals(65, p.maxHp)
        assertEquals(Stats(65, 40, 30, 35, 50, 33), p.stats)
    }

    @Test fun hasSpeciesFlagFollowsSpecies() {
        assertEquals(0x02, PokemonCodec.encode(mon(false), false)[0x13].toInt() and 0x06)
        assertEquals(0, PokemonCodec.encode(mon(false).copy(species = 0), false)[0x13].toInt() and 0x06)
    }

    @Test fun wrongMoveCountThrows() {
        assertFailsWith<IllegalArgumentException> { mon(false).copy(moves = listOf(1, 2, 3)) }
    }

    @Test fun eggFlagDecoded() {
        assertTrue(PokemonCodec.decode(PokemonCodec.encode(mon(true, egg = true), true), 0, true)!!.isEgg)
        assertTrue(!PokemonCodec.decode(PokemonCodec.encode(mon(true), true), 0, true)!!.isEgg)
    }

    @Test fun badChecksumReturnsNull() {
        val bytes = PokemonCodec.encode(mon(false), false)
        bytes[0x30] = (bytes[0x30].toInt() xor 1).toByte()
        assertNull(PokemonCodec.decode(bytes, 0, false))
    }

    @Test fun speciesZeroReturnsNull() =
        assertNull(PokemonCodec.decode(PokemonCodec.encode(mon(false).copy(species = 0), false), 0, false))

    @Test fun emptySlotReturnsNull() = assertNull(PokemonCodec.decode(ByteArray(100), 0, true))

    @Test fun natureFromPid() {
        assertEquals(0, mon(false).copy(pid = 0x19).nature)
    }

    @Test fun unmodeledBytesSurviveRoundTrip() {
        val plain = PokemonCodec.decode(PokemonCodec.encode(mon(true), true), 0, true)!!
        val raw = plain.raw.copyOf()
        raw[0x20 + 36 + 10] = 0x5A         // cintas (Varios +10)
        raw[0x20 + 24 + 6] = 77            // stat de concurso (EVs +6)
        raw[0x1B] = 0x0F                   // marcas
        raw[0x12] = 7                      // idioma
        raw[0x50] = 0x08                   // estado
        raw[0x55] = 3                      // correo
        raw[0x0A] = 0x0A                   // código de apodo sin carácter asignado (decode lo omite)
        val edited = PokemonCodec.decode(PokemonCodec.encode(plain.copy(raw = raw, nickname = Gen3Charset.decode(raw, 0x08, 10)), true), 0, true)!!
        for (o in listOf(0x20 + 36 + 10, 0x20 + 24 + 6, 0x1B, 0x12, 0x50, 0x55, 0x0A)) assertEquals(raw[o], edited.raw[o], "byte $o")
        assertEquals(Gen3Charset.decode(raw, 0x08, 10), edited.nickname)
    }

    @Test fun modifyingLevelChangesOnlyModeledFields() {
        val p = PokemonCodec.decode(PokemonCodec.encode(mon(true), true), 0, true)!!
        val q = PokemonCodec.decode(PokemonCodec.encode(p.copy(level = 50), true), 0, true)!!
        assertEquals(p.copy(level = 50), q)
    }
}
