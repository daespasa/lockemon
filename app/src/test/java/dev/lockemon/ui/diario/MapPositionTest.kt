package dev.lockemon.ui.diario

import dev.lockemon.gen3.*
import dev.lockemon.ui.TestGameData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapPositionTest {
    private val data = object : GameData by TestGameData {
        override fun regionBox(mapGroup: Int, mapNum: Int) = if (mapGroup == 0) RegionBox(4, 10, 2, 1) else null
    }
    private fun save(group: Int) = SaveSummary(GameVersion.EMERALD_ES, "Dani", 3, 0, 0, 0, 0, 1, group, 0,
        emptyList(), emptyList(), emptyList(), 0, emptyMap(), 1)

    @Test
    fun centerOfSectionPlusPokenavOffset() {
        // Rejilla del juego desplazada (1, 2) teselas dentro de la imagen del PokéNav.
        assertEquals(6.0f to 12.5f, pinTile(save(0), data, null))
    }

    @Test
    fun unknownSectionKeepsLastPosition() {
        assertEquals(3f to 3f, pinTile(save(5), data, 3f to 3f))
        assertNull(pinTile(save(5), data, null))
    }

    @Test
    fun noSaveNoPin() {
        assertNull(pinTile(null, data, 3f to 3f))
    }
}
