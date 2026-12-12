package dev.lockemon.game

import com.dabomstew.pkrandom.romhandlers.Gen3RomHandler
import dev.lockemon.data.RoomRandomizer
import dev.lockemon.ui.sala.RandomPreset
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class ZxSettingsTest {
    @Test
    fun presetsRoundTripThroughTheDesktopFileFormat() {
        for (preset in RandomPreset.entries) {
            val encoded = preset.settings().toString()
            assert(Regex("^[A-Za-z0-9+/]{76,1024}={0,2}$").matches(encoded)) {
                "Base64 incompatible con rules.js para ${preset.name}: len=${encoded.length}"
            }
            val out = ByteArrayOutputStream()
            ZxSettings.write(encoded, out)
            assertEquals(encoded, ZxSettings.read(ByteArrayInputStream(out.toByteArray())).toString())
            assertFailsWith<IllegalArgumentException> {
                ZxSettings.read(ByteArrayInputStream(out.toByteArray() + 0))
            }
        }
    }

    @Test
    fun calibratedPresetsEnableQoLAndSafetyProtections() {
        val balanced = RandomPreset.ROUTES.settings()
        val full = RandomPreset.LEAGUE.settings()
        val chaos = RandomPreset.CHAOS.settings()

        listOf(balanced, full, chaos).forEach { s ->
            assert(s.isChangeImpossibleEvolutions)
            assert(s.isRemoveTimeBasedEvolutions)
            assert(s.isBlockWildLegendaries)
            assert(s.isTrainersBlockLegendaries)
            assert(s.isTrainersBlockEarlyWonderGuard)
            assert(s.isUseMinimumCatchRate)
            assert((s.currentMiscTweaks and com.dabomstew.pkrandom.MiscTweak.NATIONAL_DEX_AT_START.value) != 0)
            assert((s.currentMiscTweaks and com.dabomstew.pkrandom.MiscTweak.FASTEST_TEXT.value) != 0)
        }
        assertEquals(com.dabomstew.pkrandom.Settings.StartersMod.RANDOM_WITH_TWO_EVOLUTIONS, balanced.startersMod)
        assertEquals(com.dabomstew.pkrandom.Settings.TrainersMod.TYPE_THEMED_ELITE4_GYMS, full.trainersMod)
        assertFalse(full.isAllowWonderGuard)
        assert(full.isBanTrappingAbilities && full.isBanNegativeAbilities)
        assertFalse(chaos.isAllowWonderGuard)
        assert(chaos.isBanTrappingAbilities && chaos.isBanNegativeAbilities)
        assert(chaos.isBalanceShopPrices && chaos.isBanOPShopItems)
    }

    @Test
    fun personalSeedsAreStableAndDependOnBothRoomAndPlayer() {
        val settings = RandomPreset.ROUTES.settings().toString()
        val shared = RoomRandomizer(seed = 41, version = 2, settings = settings)
        val personal = shared.copy(seedMode = "personal")
        assertEquals(shared.seedFor("room:player-a"), shared.seedFor("room:player-b"))
        assertEquals(personal.seedFor("room:player-a"), personal.copy().seedFor("room:player-a"))
        assertNotEquals(personal.seedFor("room:player-a"), personal.seedFor("room:player-b"))
        assertNotEquals(personal.seedFor("room:player-a"), personal.seedFor("other:player-a"))
        assertNotEquals(shared.recipeHash(), personal.recipeHash())
    }

    @Test
    fun newRecipePinsTheInputWithoutChangingLegacySeeds() {
        val old = RoomRandomizer(41, version = 2, seedMode = "personal", settings = "test")
        assertEquals("c3d17ca1ced5ba1242766e877a3392cc866f947e", old.recipeHash())
        val first = old.copy(version = 3, sourceSha1 = "a".repeat(40))
        val second = first.copy(sourceSha1 = "b".repeat(40))
        assertNotEquals(first.recipeHash(), second.recipeHash())
        assertNotEquals(first.seedFor("room:u"), second.seedFor("room:u"))
        assertFailsWith<IllegalArgumentException> { first.copy(sourceSha1 = "../file").originalHash() }
    }

    @Test
    fun dsHandlersDistinguishGenerationsAndRejectUnknownRevisions() {
        val gen4 = com.dabomstew.pkrandom.romhandlers.Gen4RomHandler.Factory()
        val gen5 = com.dabomstew.pkrandom.romhandlers.Gen5RomHandler.Factory()
        val file = File.createTempFile("zx-header", ".nds")
        try {
            for ((code, rev) in listOf("CPUS" to 0, "IRBS" to 0, "CPUS" to 99, "ZZZZ" to 0)) {
                val header = ByteArray(512)
                code.encodeToByteArray().copyInto(header, 12)
                header[30] = rev.toByte()
                file.writeBytes(header)
                assertEquals(code == "CPUS" && rev == 0, gen4.isLoadable(file.path))
                assertEquals(code == "IRBS", gen5.isLoadable(file.path))
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun advancedPresetPatchesSpanishEmeraldReproducibly() {
        val path = System.getenv("LOCKEMON_TEST_ROM")
        assumeTrue("Añade LOCKEMON_TEST_ROM para probar BPES real", !path.isNullOrBlank())
        val original = File(requireNotNull(path))
        val encoded = RandomPreset.CHAOS.settings().toString()
        val files = List(3) { File.createTempFile("zx-test-", ".gba") }
        try {
            files.zip(listOf(25L, 25L, 1901L)).forEach { (file, seed) ->
                ZxSettings.patch(original, file, encoded, seed)
            }
            assertContentEquals(files[0].readBytes(), files[1].readBytes())
            assertFalse(files[0].readBytes().contentEquals(files[2].readBytes()))
            val starters = files.map {
                val rom = Gen3RomHandler.Factory().create(Random(0), null)
                check(rom.loadRom(it.absolutePath))
                rom.starters.map { starter -> starter.number }
            }
            assertEquals(starters[0], starters[1])
            assertNotEquals(starters[0], starters[2])
        } finally {
            files.forEach(File::delete)
        }
    }
}
