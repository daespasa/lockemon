package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertEquals

class StatCalcTest {
    @Test fun natures() {
        assertEquals(Nature.FUERTE, natureOf(0))
        val firme = natureOf(3)
        assertEquals("Firme", firme.nameEs)
        assertEquals(1 to 4, firme.up to firme.down)
        assertEquals(null to null, Nature.DOCIL.up to Nature.DOCIL.down)
        assertEquals(Nature.RARA, natureOf(24 + 25L * 1000))
    }

    @Test fun gen3Formula() {
        // Garchomp de Bulbapedia (Firme, Nv. 78), con las fórmulas de Gen 3.
        assertEquals(Stats(289, 278, 193, 171, 135, 171),
            calcStats(Stats(108, 130, 95, 102, 80, 85), Stats(24, 12, 30, 5, 16, 23), Stats(74, 190, 91, 23, 48, 84), 78, Nature.FIRME))
    }

    @Test fun shedinjaAlwaysOneHp() {
        val s = calcStats(Stats(1, 90, 45, 40, 30, 30), Stats(31, 31, 31, 31, 31, 31), Stats(252, 0, 0, 0, 0, 0), 60, Nature.FUERTE, shedinja = true)
        assertEquals(1, s.hp)
    }
}
