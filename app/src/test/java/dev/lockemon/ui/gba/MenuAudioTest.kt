package dev.lockemon.ui.gba

import dev.lockemon.data.GameOptions
import kotlin.test.assertEquals
import org.junit.Test

class MenuAudioTest {
    @Test fun silentUntilReadyAndOutsideTheMenu() {
        val options = GameOptions()
        val silent = MenuChannels()
        assertEquals(silent, menuChannels(null, true, false))
        assertEquals(silent, menuChannels(options, false, false))
        assertEquals(silent, menuChannels(options, true, true))
        assertEquals(silent, menuChannels(options.copy(sound = false), true, false))
        assertEquals(MenuChannels(true, true), menuChannels(options, true, false))
    }

    @Test fun switchesAreIndependent() {
        assertEquals(MenuChannels(false, true), menuChannels(GameOptions(menuMusic = false), true, false))
        assertEquals(MenuChannels(true, false), menuChannels(GameOptions(menuEffects = false), true, false))
    }

    @Test fun practiceDistinguishesMovementCatchRewardAndBack() {
        assertEquals(Cue.STEP, menuCue("demo-walk"))
        assertEquals(Cue.CATCH, menuCue("demo-catch"))
        assertEquals(Cue.REWARD, menuCue("demo-claim"))
        assertEquals(Cue.BACK, menuCue("demo-back"))
        assertEquals(Cue.SELECT, menuCue("home-trainer"))
    }
}
