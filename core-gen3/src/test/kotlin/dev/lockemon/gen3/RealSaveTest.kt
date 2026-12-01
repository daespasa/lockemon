package dev.lockemon.gen3

import org.junit.Assume
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class RealSaveTest {
    @Test fun readsRealSaveIfProvided() {
        val path = System.getenv("LOCKEMON_TEST_SAVE")
        Assume.assumeTrue(path != null)
        val s = SaveReader.read(File(path!!).readBytes(), GameVersion.EMERALD_ES) { GrowthRate.MEDIUM_FAST }
        assertTrue(s != null && s.party.isNotEmpty() && s.badges in 0..8)
    }
}
