package dev.lockemon.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dev.lockemon.ui.gba.FrameStyle
import dev.lockemon.ui.gba.TextSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ButtonSize { S, M, L }

/** Ajustes de OPCIONES. Sonido, botones y vibración los leerán el emulador y los efectos. */
data class GameOptions(
    val textSpeed: TextSpeed = TextSpeed.MID,
    val frame: FrameStyle = FrameStyle.EMERALD,
    val sound: Boolean = true,
    val buttons: ButtonSize = ButtonSize.M,
    val vibration: Boolean = true,
)

val Context.optionsDataStore: DataStore<Preferences> by preferencesDataStore("options")

class OptionsStore(private val store: DataStore<Preferences>) {
    private val speed = stringPreferencesKey("text_speed")
    private val frame = stringPreferencesKey("frame")
    private val sound = booleanPreferencesKey("sound")
    private val buttons = stringPreferencesKey("buttons")
    private val vibration = booleanPreferencesKey("vibration")

    val options: Flow<GameOptions> = store.data.map(::read)

    /** Lee, transforma y guarda de forma atómica: `update { it.copy(sound = false) }`. */
    suspend fun update(change: (GameOptions) -> GameOptions) {
        store.edit { p ->
            val o = change(read(p))
            p[speed] = o.textSpeed.name; p[frame] = o.frame.name; p[sound] = o.sound
            p[buttons] = o.buttons.name; p[vibration] = o.vibration
        }
    }

    private fun read(p: Preferences): GameOptions {
        val d = GameOptions()
        return GameOptions(
            enumValues<TextSpeed>().firstOrNull { it.name == p[speed] } ?: d.textSpeed,
            enumValues<FrameStyle>().firstOrNull { it.name == p[frame] } ?: d.frame,
            p[sound] ?: d.sound,
            enumValues<ButtonSize>().firstOrNull { it.name == p[buttons] } ?: d.buttons,
            p[vibration] ?: d.vibration,
        )
    }
}

val LocalGameOptions = androidx.compose.runtime.compositionLocalOf { GameOptions() }
