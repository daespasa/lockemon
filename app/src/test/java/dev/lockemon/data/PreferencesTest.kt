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
    fun speedCycles() {
        assertEquals(listOf(2, 4, 1, 1), listOf(1, 2, 4, 3).map(::nextSpeed))
    }
}
