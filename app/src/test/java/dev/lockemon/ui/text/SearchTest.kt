package dev.lockemon.ui.text

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    @Test
    fun ignoresCaseAndAccentsButKeepsEnye() {
        assertTrue(matchesSearch("Poción", "pocion"))
        assertTrue(matchesSearch("Poción", "POCIÓN"))
        assertTrue(matchesSearch("Poción", "Pocion"))
        assertFalse(matchesSearch("Piña", "pina"))
        assertTrue(matchesSearch("Piña", "piñ"))
        assertTrue(matchesSearch("Poción", ""))
    }
}
