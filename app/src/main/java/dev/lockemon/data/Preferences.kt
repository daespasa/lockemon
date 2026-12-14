package dev.lockemon.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dev.lockemon.ui.gba.FrameStyle
import dev.lockemon.ui.gba.TextSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class MusicChoice(val label: String) {
    AUTO("Según la pantalla"), HOME("Brisa de abril"), TRAIL("Sendero del sur"),
    PLAZA("Plaza del reloj"), ARENA("Última ronda"),
}

enum class EffectGroup(val label: String) {
    NAV("Navegación y pestañas"), SETTINGS("Cambios de ajustes"), GUIDE("Oak y tutorial"),
    ADVENTURE("Aventura y guardado"), SOCIAL("Salas y torneos"), PRIZES("Capturas y premios"),
}

enum class ButtonSize { S, M, L }

/** Ajustes de OPCIONES. Sonido, botones y vibración los leerán el emulador y los efectos. */
data class GameOptions(
    val textSpeed: TextSpeed = TextSpeed.MID,
    val frame: FrameStyle = FrameStyle.EMERALD,
    val sound: Boolean = true,
    val buttons: ButtonSize = ButtonSize.M,
    val vibration: Boolean = true,
    /** Velocidad de la emulación: 1, 2 o 4. */
    val speed: Int = 1,
    val notifications: Boolean = true,
    val battleAssist: Boolean = false,
    val battleValues: Boolean = false,
    val routeAssist: Boolean = false,
    val encounterSpoilers: Boolean = false,
    val consoles: Consoles = Consoles(),
    val doubleAudio: Boolean = false,
    val largeText: Boolean = false,
    val plainText: Boolean = false,
    val contrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val leftHanded: Boolean = false,
    val menuEffects: Boolean = true,
    val menuMusic: Boolean = true,
    val gameSound: Boolean = true,
    val musicChoice: MusicChoice = MusicChoice.AUTO,
    val mutedEffects: Set<EffectGroup> = emptySet(),
)

/** 1× → 2× → 4× → 1×. */
fun nextSpeed(current: Int): Int = when (current) { 1 -> 2; 2 -> 4; else -> 1 }

val Context.optionsDataStore: DataStore<Preferences> by preferencesDataStore("options")

class OptionsStore(private val store: DataStore<Preferences>) {
    private val speed = stringPreferencesKey("text_speed")
    private val frame = stringPreferencesKey("frame")
    private val sound = booleanPreferencesKey("sound")
    private val buttons = stringPreferencesKey("buttons")
    private val vibration = booleanPreferencesKey("vibration")
    private val notifications = booleanPreferencesKey("notifications")
    private val battleAssist = booleanPreferencesKey("battle_assist")
    private val battleValues = booleanPreferencesKey("battle_values")
    private val routeAssist = booleanPreferencesKey("route_assist")
    private val encounterSpoilers = booleanPreferencesKey("encounter_spoilers")
    private val consoles = stringPreferencesKey("console_designs_v1")
    private val largeText = booleanPreferencesKey("comfort_largeText")
    private val plainText = booleanPreferencesKey("comfort_plainText")
    private val contrast = booleanPreferencesKey("comfort_contrast")
    private val reduceMotion = booleanPreferencesKey("comfort_reduceMotion")
    private val leftHanded = booleanPreferencesKey("comfort_leftHanded")
    private val menuEffects = booleanPreferencesKey("audio_menu_effects")
    private val gameSound = booleanPreferencesKey("audio_game")
    private val musicChoice = stringPreferencesKey("audio_music_choice")
    private val mutedEffects = stringSetPreferencesKey("audio_muted_groups")
    private val menuMusic = booleanPreferencesKey("audio_menu_music")
    private val doubleAudio = booleanPreferencesKey("audio_2x")
    private val gameSpeed = intPreferencesKey("game_speed")

    val options: Flow<GameOptions> = store.data.map(::read)

    /** El emulador es una preferencia del usuario en este dispositivo y servidor. */
    fun emulator(endpoint: String, userId: String): Flow<String?> {
        val key = emulatorKey(endpoint, userId)
        return store.data.map { it[key] }.distinctUntilChanged()
    }

    suspend fun setEmulator(endpoint: String, userId: String, packageName: String?) {
        val key = emulatorKey(endpoint, userId)
        store.edit { if (packageName == null) it.remove(key) else it[key] = packageName }
    }

    private fun emulatorKey(endpoint: String, userId: String) =
        stringPreferencesKey("emulator/${endpoint.trimEnd('/')}/$userId")

    /** Lee, transforma y guarda de forma atómica: `update { it.copy(sound = false) }`. */
    suspend fun update(change: (GameOptions) -> GameOptions) {
        store.edit { p ->
            val previous = read(p)
            val o = change(previous)
            p[speed] = o.textSpeed.name; p[frame] = o.frame.name; p[sound] = o.sound
            p[buttons] = o.buttons.name; p[vibration] = o.vibration; p[gameSpeed] = o.speed
            if (previous.consoles != o.consoles) p[consoles] = o.consoles.encode()
            p[largeText] = o.largeText
            p[plainText] = o.plainText
            p[contrast] = o.contrast
            p[reduceMotion] = o.reduceMotion
            p[leftHanded] = o.leftHanded
            p[menuEffects] = o.menuEffects
            p[menuMusic] = o.menuMusic
            p[gameSound] = o.gameSound
            p[musicChoice] = o.musicChoice.name
            p[mutedEffects] = o.mutedEffects.map { it.name }.toSet()
            p[doubleAudio] = o.doubleAudio
            p[notifications] = o.notifications
            p[battleAssist] = o.battleAssist
            p[battleValues] = o.battleValues
            p[routeAssist] = o.routeAssist
            p[encounterSpoilers] = o.encounterSpoilers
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
            p[gameSpeed]?.takeIf { it in listOf(1, 2, 4) } ?: d.speed,
            p[notifications] ?: d.notifications,
            p[battleAssist] ?: d.battleAssist,
            p[battleValues] ?: d.battleValues,
            p[routeAssist] ?: d.routeAssist,
            p[encounterSpoilers] ?: d.encounterSpoilers,
            Consoles.read(p[consoles]),
            largeText = p[largeText] ?: false,
            plainText = p[plainText] ?: false,
            contrast = p[contrast] ?: false,
            reduceMotion = p[reduceMotion] ?: false,
            leftHanded = p[leftHanded] ?: false,
            menuEffects = p[menuEffects] ?: d.menuEffects,
            menuMusic = p[menuMusic] ?: d.menuMusic,
            gameSound = p[gameSound] ?: d.gameSound,
            musicChoice = MusicChoice.entries.find { it.name == p[musicChoice] } ?: d.musicChoice,
            mutedEffects = EffectGroup.entries.filter { it.name in p[mutedEffects].orEmpty() }.toSet(),
            doubleAudio = p[doubleAudio] ?: false,
        )
    }
}

val LocalGameOptions = androidx.compose.runtime.compositionLocalOf { GameOptions() }
