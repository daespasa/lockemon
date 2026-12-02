package dev.lockemon.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteLinkTest {
    @Test
    fun parsesOnlyLockemonInviteLinks() {
        assertEquals("ZX987Q", codeFromLink("https://lockemon.es/s/Zx987q/"))
        assertEquals("ZX987Q", codeFromLink("https://lockemon.es/s/ZX987Q"))
        assertNull(codeFromLink("https://lockemon.es/x/ZX987Q"))
        assertNull(codeFromLink("https://evil.es/s/ZX987Q"))
        assertNull(codeFromLink("https://lockemon.es/s/4B659"))
        assertNull(codeFromLink(null))
    }
}
