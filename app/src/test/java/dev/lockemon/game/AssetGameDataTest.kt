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

    @Test
    fun editorDataForMovesEggsAndPockets() {
        val data = AssetGameData(RuntimeEnvironment.getApplication())
        assertEquals(listOf(1 to 10, 1 to 45), data.learnset(280).take(2))
        assertEquals(35, data.move(10)?.pp)
        assertEquals("items", data.item(68)?.pocket)
        assertEquals("tms", data.item(289)?.pocket)
        assertEquals(20, data.species(280)?.eggCycles)
        assertEquals((1..386).toList(), data.allSpecies().map { it.nationalId }.sorted())
        assertEquals(true, data.allItems().any { it.nameEs == "Poción" })
    }

    @Test
    fun gen4DataUsesNationalSpeciesAndGenerationSpecificItemsAndRoutes() {
        val context = RuntimeEnvironment.getApplication()
        val sinnoh = AssetGameData(context, dev.lockemon.nds.Gen4Game.DP)
        val johto = AssetGameData(context, dev.lockemon.nds.Gen4Game.HGSS)
        val platinum = AssetGameData(context, dev.lockemon.nds.Gen4Game.PT)
        assertEquals("Turtwig", sinnoh.species(387)?.nameEs)
        assertEquals(listOf("normal"), sinnoh.species(35)?.types)
        assertEquals("Poción", sinnoh.item(17)?.nameEs)
        assertEquals("Lugar lejano", sinnoh.metLocationName(3002))
        assertEquals("Ciudad Jubileo", sinnoh.locationName(0, 3))
        assertEquals("Ruta 1", johto.locationName(0, 9))
        assertEquals("Mundo Distorsión", platinum.locationName(0, 573))
        assertEquals("Ruta 201", sinnoh.routes().first().name)
        assertEquals("Ruta 1", johto.routes().first().name)
    }

    @Test
    fun gen5DataProvidesUnovaSpeciesAndItemsForNativeBattle() {
        val data = AssetGameData(RuntimeEnvironment.getApplication(), dev.lockemon.nds.Gen5Game.B2W2)
        assertEquals("Snivy", data.species(495)?.nameEn)
        assertEquals("Genesect", data.species(649)?.nameEn)
        assertEquals("Espejo Veraz", data.item(638)?.nameEs)
        assertEquals("Fusion Bolt", data.move(559)?.nameEn)
        assertEquals("Ruta 1", data.routes().first().name)
    }

    @Test
    fun regionBoxForLittleroot() {
        val data = AssetGameData(RuntimeEnvironment.getApplication())
        assertEquals(dev.lockemon.gen3.RegionBox(4, 11, 1, 1), data.regionBox(0, 9))
        assertEquals(dev.lockemon.gen3.RegionBox(0, 5, 1, 2), data.sectionBox("MAPSEC_RUSTBORO_CITY"))
    }

    @Test
    fun summaryData() {
        val data = AssetGameData(RuntimeEnvironment.getApplication())
        assertEquals(dev.lockemon.gen3.Stats(45, 60, 40, 45, 70, 50), data.species(280)?.base)
        val scratch = requireNotNull(data.move(10))
        assertEquals(40 to 100, scratch.power to scratch.accuracy)
        assertEquals("normal", scratch.type)
        assertEquals(true, scratch.desc.isNotBlank())
        assertEquals(true, data.ability(66)?.desc?.isNotBlank())
    }
}
