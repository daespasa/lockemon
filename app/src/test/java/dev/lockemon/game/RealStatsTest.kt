package dev.lockemon.game

import dev.lockemon.gen3.*
import org.junit.Assert.assertEquals
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Con una partida real (LOCKEMON_TEST_SAVE), el cálculo de Gen 3 da lo mismo que guarda el juego en el equipo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RealStatsTest {
    @Test
    fun calculatedStatsMatchSavedPartyStats() {
        val path = System.getenv("LOCKEMON_TEST_SAVE")
        Assume.assumeTrue(path != null)
        val data = AssetGameData(RuntimeEnvironment.getApplication())
        val save = requireNotNull(SaveReader.read(File(path!!).readBytes(), GameVersion.EMERALD_ES) { data.species(it)!!.growthRate })
        for (mon in save.party.filter { !it.isEgg }) {
            val calc = calcStats(data.species(mon.species)!!.base!!, mon.ivs, mon.evs, mon.level!!, natureOf(mon.pid), mon.species == 303)
            assertEquals(mon.nickname, mon.stats, calc)
        }
    }
}
