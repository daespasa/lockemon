package dev.lockemon.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.lockemon.ui.gba.FrameStyle
import dev.lockemon.ui.gba.TextSpeed
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals

class PreferencesTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun open(scope: CoroutineScope) =
        OptionsStore(PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("options.preferences_pb") })

    @Test
    fun comfortPersistsWithoutResettingOtherSettings() = runBlocking {
        val scope = CoroutineScope(Job())
        val store = open(scope)
        val expected = GameOptions(gameSound = false, musicChoice = MusicChoice.PLAZA,
            mutedEffects = setOf(EffectGroup.NAV, EffectGroup.GUIDE), menuMusic = false, menuEffects = false, plainText = true, largeText = true, contrast = true, reduceMotion = true, leftHanded = true, doubleAudio = true)
        store.update { expected }
        store.update { it.copy(sound = false) }
        assertEquals(expected.copy(sound = false), store.options.first())
        scope.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test
    fun optionsPersistAcrossRestart() = runBlocking {
        val first = CoroutineScope(Job())
        val store = open(first)
        assertEquals(GameOptions(), store.options.first())
        store.update { it.copy(textSpeed = TextSpeed.FAST, frame = FrameStyle.PAPER, sound = false, buttons = ButtonSize.L, vibration = false, speed = 4) }
        first.cancel()
        first.coroutineContext[Job]!!.join()

        val second = CoroutineScope(Job())
        assertEquals(GameOptions(TextSpeed.FAST, FrameStyle.PAPER, false, ButtonSize.L, false, 4), open(second).options.first())
        second.cancel()
    }

    @Test
    fun emulatorChoiceIsScopedByUserAndServerAndPersists() = runBlocking {
        val scope = CoroutineScope(Job())
        val store = open(scope)
        val server = "https://lockemon.test"
        store.setEmulator(server, "trainer-one", "dev.example.gba")
        assertEquals(null, store.emulator(server, "trainer-two").first())
        assertEquals(null, store.emulator("https://another.test", "trainer-one").first())
        scope.coroutineContext[Job]!!.cancelAndJoin()

        val restarted = CoroutineScope(Job())
        try {
            val reopened = open(restarted)
            assertEquals("dev.example.gba", reopened.emulator("$server/", "trainer-one").first())
            reopened.setEmulator(server, "trainer-one", null)
            assertEquals(null, reopened.emulator(server, "trainer-one").first())
        } finally {
            restarted.cancel()
        }
    }

    @Test
    fun assistantPreferencesAreOptInAndSurviveRestart() = runBlocking {
        val scope = CoroutineScope(Job())
        val initial = open(scope)
        assertEquals(false, initial.options.first().encounterSpoilers)
        initial.update { it.copy(battleAssist = true, battleValues = true, routeAssist = true, encounterSpoilers = true) }
        scope.coroutineContext[Job]!!.cancelAndJoin()
        val restarted = CoroutineScope(Job())
        try {
            assertEquals(GameOptions(battleAssist = true, battleValues = true, routeAssist = true, encounterSpoilers = true),
                open(restarted).options.first())
        } finally {
            restarted.cancel()
        }
    }

    @Test
    fun speedCycles() {
        assertEquals(listOf(2, 4, 1, 1), listOf(1, 2, 4, 3).map(::nextSpeed))
    }
}
