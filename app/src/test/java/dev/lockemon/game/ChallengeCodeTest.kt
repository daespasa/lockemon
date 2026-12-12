package dev.lockemon.game

import kotlin.test.*
import org.junit.Test

class ChallengeCodeTest {
    @Test fun challengeCodesRoundTripAllProfilesWithoutFileIdentifiers() {
        for (profile in localPresets) {
            val code = ChallengeCode(profile, Int.MAX_VALUE)
            assertEquals(code, ChallengeCode.parse(code.encode().lowercase()))
        }
        for (bad in listOf("LK1-CHAOS-01", "LK1-CHAOS-+1", "LK1-CHAOS-١", "LK1-OFF-1", "LK1-ROUTES-0", "LK1-CHAOS-2147483648", "LK2-LEAGUE-1", "LK1-CHAOS-1-x")) {
            assertNull(ChallengeCode.parse(bad))
        }
    }
}
