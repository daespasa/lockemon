package dev.lockemon.ui.gba

import dev.lockemon.data.GameOptions
import dev.lockemon.data.MusicChoice
import dev.lockemon.data.EffectGroup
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

    @Test fun automaticTracksFollowEachAreaAndFixedTracksStayPut() {
        val areas = MusicChoice.entries.filterNot { it == MusicChoice.AUTO }
        assertEquals(4, areas.map { menuTrack(MusicChoice.AUTO, it) }.toSet().size)
        for (fixed in areas) {
            for (area in areas) assertEquals(menuTrack(MusicChoice.AUTO, fixed), menuTrack(fixed, area))
        }
    }

    @Test fun concreteActionsUseDistinctSoundsAndGroups() {
        assertEquals(12, Cue.entries.map { it.resource }.toSet().size)
        assertEquals(EffectGroup.entries.toSet(), Cue.entries.map { it.group }.toSet())
        assertEquals(Cue.BATTLE, menuCue("fight-1"))
        assertEquals(Cue.ROOM, menuCue("room-42"))
        assertEquals(Cue.ENABLE, menuCue("comfort-large", false))
        assertEquals(Cue.DISABLE, menuCue("comfort-large", true))
        assertEquals(Cue.OAK, menuCue("oak-live"))
        assertEquals(Cue.REWARD, menuCue("menu-spin"))
    }

    @Test fun practiceDistinguishesMovementCatchRewardAndBack() {
        assertEquals(Cue.STEP, menuCue("demo-walk"))
        assertEquals(Cue.CATCH, menuCue("demo-catch"))
        assertEquals(Cue.REWARD, menuCue("demo-claim"))
        assertEquals(Cue.BACK, menuCue("demo-back"))
        assertEquals(Cue.SELECT, menuCue("home-trainer"))
    }
}
