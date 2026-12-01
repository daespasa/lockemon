package dev.lockemon.game

import dev.lockemon.gen3.GrowthRate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AssetGameDataTest {
    @Test
    fun speciesAndItemNamesInSpanish() {
        val data = AssetGameData(RuntimeEnvironment.getApplication())
        val combusken = requireNotNull(data.species(281))
        assertEquals(256, combusken.nationalId)
        assertEquals("Combusken", combusken.nameEs)
        assertEquals(GrowthRate.MEDIUM_SLOW, combusken.growthRate)
        assertEquals("Poción", data.item(13)?.nameEs)
    }
}
