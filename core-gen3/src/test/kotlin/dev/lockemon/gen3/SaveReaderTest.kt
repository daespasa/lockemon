package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SaveReaderTest {
    private fun put16(b: ByteArray, o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
    private fun put32(b: ByteArray, o: Int, v: Long) { put16(b, o, (v and 0xFFFF).toInt()); put16(b, o + 2, (v ushr 16).toInt()) }
    private val growth = { _: Int -> GrowthRate.MEDIUM_FAST }

    private fun mon(party: Boolean, species: Int = 277, exp: Long = 27000) = Pokemon(
        0x1234_5600L + 13, 0xABCD_1234L, "TREECKO", "ASH", species, 0, exp, 70, listOf(33, 0, 0, 0), listOf(35, 0, 0, 0),
        Stats(0, 0, 0, 0, 0, 0), Stats(1, 2, 3, 4, 5, 6), false, 0, 16,
        if (party) 30 else null, if (party) 60 else null, if (party) 65 else null, if (party) Stats(65, 40, 30, 35, 50, 33) else null,
    )

    private fun base(): Triple<ByteArray, ByteArray, ByteArray> {
        val b1 = ByteArray(15752); val b2 = ByteArray(3884); val st = ByteArray(33744)
        return Triple(b1, b2, st)
    }

    @Test fun readsTrainerBadgesMoneyAndBag() {
        val (b1, b2, st) = base()
        put32(b2, 0xAC, 0x12345678)
        Gen3Charset.encode("ESME", 7).copyInto(b2, 0)
        put16(b2, 0x0A, 1234); put16(b2, 0x0C, 4321)
        put16(b2, 0x0E, 2); b2[0x10] = 3; b2[0x11] = 4
        b2[0x28] = 0xFF.toByte(); b2[0x28 + 48] = 0xFF.toByte() // 8 + bit 384 y 385 válidos (387 en adelante fuera)
        for (n in 0x867..0x86A) b1[0x1270 + n / 8] = (b1[0x1270 + n / 8].toInt() or (1 shl (n % 8))).toByte()
        b1[0x04] = 1; b1[0x05] = 9
        put32(b1, 0x490, 3150L xor 0x12345678L)
        put16(b1, 0x560, 13); put16(b1, 0x562, 5 xor 0x5678)
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals("ESME", s.trainerName)
        assertEquals(1234, s.trainerId); assertEquals(4321, s.secretId)
        assertEquals(2 * 3600L + 3 * 60 + 4, s.playSeconds)
        assertEquals(4, s.badges)
        assertEquals(3150L, s.money)
        assertEquals(10, s.pokedexOwned) // 8 + 2 (bits 384 y 385), el resto de ese byte se ignora
        assertEquals(1 to 9, s.mapGroup to s.mapNum)
        assertEquals(BagSlot(13, 5), s.bag["items"]!![0])
        assertEquals(listOf(30, 30, 16, 64, 46), listOf("items", "key", "balls", "tms", "berries").map { s.bag[it]!!.size })
    }

    @Test fun readsPartyAndBoxes() {
        val (b1, b2, st) = base()
        put32(b1, 0x234, 2)
        PokemonCodec.encode(mon(true, 277), true).copyInto(b1, 0x238)
        PokemonCodec.encode(mon(true, 280), true).copyInto(b1, 0x238 + 100)
        PokemonCodec.encode(mon(false), false).copyInto(st, 0x0004 + (2 * 30 + 5) * 80)
        Gen3Charset.encode("CAJA 1", 8).copyInto(st, 0x8344)
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals(listOf(277, 280), s.party.map { it.species })
        assertEquals(14, s.boxes.size); assertEquals(30, s.boxes[0].size)
        assertEquals(30, s.boxes[2][5]!!.level)
        assertNull(s.boxes[2][4]); assertNull(s.boxes[0][0])
        assertEquals("CAJA 1", s.boxNames[0]); assertEquals(14, s.boxNames.size)
    }

    @Test fun readsDaycare() {
        val (b1, b2, st) = base()
        PokemonCodec.encode(mon(false, 280), false).copyInto(b1, 0x3030)          // DaycareMon[0].mon
        PokemonCodec.encode(mon(false, 277), false).copyInto(b1, 0x3030 + 0x8C)   // DaycareMon[1].mon (sizeof DaycareMon = 0x8C)
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals(listOf(280, 277), s.daycare.map { it.species })
        assertEquals(30, s.daycare[0].level)
        val empty = SaveReader.read(SaveBuilder.build(base().first, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals(emptyList<Pokemon>(), empty.daycare)
    }

    @Test fun partySizeIsClamped() {
        val (b1, b2, st) = base()
        put32(b1, 0x234, 7)
        for (i in 0 until 7) PokemonCodec.encode(mon(true, 277 + i), true).copyInto(b1, 0x238 + i * 100)
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals(6, s.party.size)
    }

    @Test fun undecodableEntriesAreCounted() {
        val (b1, b2, st) = base()
        put32(b1, 0x234, 2)
        val bad = PokemonCodec.encode(mon(true, 277), true).also { it[0x20] = (it[0x20] + 1).toByte() } // rompe el checksum
        bad.copyInto(b1, 0x238)
        PokemonCodec.encode(mon(true, 280), true).copyInto(b1, 0x238 + 100)
        ByteArray(80) { 0x5A }.copyInto(st, 0x0004 + 7 * 80)
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        assertEquals(1, s.party.size)
        assertEquals(280, s.party[0].species)
        assertNull(s.boxes[0][7])
        assertEquals(2, s.undecodable)
    }

    @Test fun emptySlotsAreNotUndecodable() {
        val (b1, b2, st) = base()
        assertEquals(0, SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!.undecodable)
    }

    @Test fun invalidSramIsNull() = assertNull(SaveReader.read(ByteArray(0x20000), GameVersion.EMERALD_ES, growth))

    @Test fun boxLevelFromExperience() {
        assertEquals(30, GrowthRate.MEDIUM_FAST.levelFor(27000))
        assertEquals(29, GrowthRate.MEDIUM_FAST.levelFor(26999))
        assertEquals(1, GrowthRate.MEDIUM_SLOW.levelFor(0))
        assertEquals(100, GrowthRate.SLOW.levelFor(Long.MAX_VALUE))
    }

    @Test fun growthCurvesMatchKnownTotals() {
        // Bulbapedia, experiencia total al nivel 100
        assertEquals(1_000_000L, GrowthRate.MEDIUM_FAST.expAt(100))
        assertEquals(800_000L, GrowthRate.FAST.expAt(100))
        assertEquals(1_059_860L, GrowthRate.MEDIUM_SLOW.expAt(100))
        assertEquals(1_250_000L, GrowthRate.SLOW.expAt(100))
        assertEquals(600_000L, GrowthRate.ERRATIC.expAt(100))
        assertEquals(1_640_000L, GrowthRate.FLUCTUATING.expAt(100))
        assertEquals(125_000L, GrowthRate.ERRATIC.expAt(50))
        assertEquals(257_834L, GrowthRate.ERRATIC.expAt(68))
        assertEquals(1_957L, GrowthRate.FLUCTUATING.expAt(15))
        assertEquals(1_059_860L, GrowthRate.MEDIUM_SLOW.expAt(100))
    }

    @Test fun readsHallOfFameFlag() {
        val (b1, b2, st) = base()
        b1[0x1270 + 0x864 / 8] = (1 shl (0x864 % 8)).toByte()
        assertEquals(true, SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!.hallOfFame)
    }

    @Test fun hallOfFameFalseByDefault() {
        val (b1, b2, st) = base()
        assertEquals(false, SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!.hallOfFame)
    }

    @Test fun oldSummaryJsonWithoutHallOfFameDecodes() {
        val (b1, b2, st) = base()
        val s = SaveReader.read(SaveBuilder.build(b1, b2, st), GameVersion.EMERALD_ES, growth)!!
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val old = kotlinx.serialization.json.JsonObject(json.encodeToJsonElement(SaveSummary.serializer(), s).let {
            (it as kotlinx.serialization.json.JsonObject) - "hallOfFame" })
        assertEquals(false, json.decodeFromJsonElement(SaveSummary.serializer(), old).hallOfFame)
    }
}
