package dev.lockemon.ui.gba

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import dev.lockemon.R
import dev.lockemon.data.GameOptions
import dev.lockemon.data.MusicChoice
import dev.lockemon.data.EffectGroup
import java.io.IOException

internal val LocalMenuAudio = staticCompositionLocalOf<MenuAudio?> { null }

internal enum class Cue(val resource: Int, val group: EffectGroup) {
    SELECT(R.raw.menu_select, EffectGroup.NAV), BACK(R.raw.menu_back, EffectGroup.NAV),
    TAB(R.raw.menu_tab, EffectGroup.NAV), ENABLE(R.raw.menu_enable, EffectGroup.SETTINGS),
    DISABLE(R.raw.menu_disable, EffectGroup.SETTINGS), OAK(R.raw.menu_oak, EffectGroup.GUIDE),
    STEP(R.raw.menu_step, EffectGroup.ADVENTURE), SAVE(R.raw.menu_save, EffectGroup.ADVENTURE),
    ROOM(R.raw.menu_room, EffectGroup.SOCIAL), BATTLE(R.raw.menu_battle, EffectGroup.SOCIAL),
    CATCH(R.raw.menu_catch, EffectGroup.PRIZES), REWARD(R.raw.menu_reward, EffectGroup.PRIZES),
}

internal fun menuCue(tag: String, checked: Boolean? = null) = when {
    checked != null -> if (checked) Cue.DISABLE else Cue.ENABLE
    tag == "demo-catch" -> Cue.CATCH
    tag == "demo-claim" || tag == "demo-summary" || tag.contains("spin") ||
        tag == "scratch" || tag.startsWith("shop-") || tag.contains("roulette") || tag.startsWith("claim") || tag.startsWith("reward") -> Cue.REWARD
    tag.endsWith("-back") || tag.endsWith("-exit") || tag == "oak-prev" || tag == "cancel" -> Cue.BACK
    tag.startsWith("oak-") || tag.startsWith("help-") -> Cue.OAK
    tag.contains("save") || tag.startsWith("favorite-") -> Cue.SAVE
    tag.startsWith("fight-") || tag.startsWith("battle-") || tag.startsWith("win-") ||
        tag.startsWith("tournament-") || tag == "create" -> Cue.BATTLE
    tag.startsWith("join-") || tag.startsWith("room-") || tag == "home-friends" ||
        tag.contains("invite") || tag == "demo-create" -> Cue.ROOM
    tag.startsWith("demo-") || tag.startsWith("style-") || tag.startsWith("open-") ||
        tag in listOf("home-new", "home-resume", "menu-play", "menu-rom", "menu-preset") -> Cue.STEP
    else -> Cue.SELECT
}

internal fun menuTrack(choice: MusicChoice, area: MusicChoice) = when (if (choice == MusicChoice.AUTO) area else choice) {
    MusicChoice.TRAIL -> R.raw.menu_trail
    MusicChoice.PLAZA -> R.raw.menu_plaza
    MusicChoice.ARENA -> R.raw.menu_arena
    else -> R.raw.menu_theme
}

internal data class MenuChannels(val music: Boolean = false, val effects: Boolean = false)

internal fun menuChannels(options: GameOptions?, foreground: Boolean, playing: Boolean) =
    if (foreground && !playing && options?.sound == true) MenuChannels(options.menuMusic, options.menuEffects)
    else MenuChannels()

/** Una instancia por actividad. Todas las transiciones y callbacks se ejecutan en el hilo principal. */
internal class MenuAudio(private val context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private var options: GameOptions? = null
    private var area = MusicChoice.HOME
    private var track = R.raw.menu_theme
    fun area(value: MusicChoice) { area = value; refresh() }
    private var foreground = false
    private var emulators = 0
    private val handler = Handler(Looper.getMainLooper())
    private val retry = Runnable { if (channels.music && music == null) startMusic(false) }
    private val ready = mutableSetOf<Int>()
    private var channels = MenuChannels()
    private var music: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var interrupted = false
    private var pool: SoundPool? = null
    private var samples = emptyMap<Cue, Int>()

    fun configure(value: GameOptions?) { options = value; refresh() }
    fun foreground(value: Boolean) { foreground = value; refresh() }
    fun emulating(value: Boolean) {
        emulators += if (value) 1 else -1
        refresh()
    }

    private fun refresh() {
        val next = menuChannels(options, foreground, emulators > 0)
        val old = channels
        channels = next
        val selected = menuTrack(options?.musicChoice ?: MusicChoice.AUTO, area)
        val changed = track != selected
        track = selected
        // Respeta una pérdida de foco aunque cambie la pantalla durante la interrupción.
        if (next.music && old.music && changed && !interrupted && music != null) {
            stopMusic()
            startMusic(true)
        } else if (next.music != old.music) {
            if (next.music) startMusic(true) else stopMusic()
        }
        if (next.effects != old.effects) {
            pool?.release()
            pool = null
            ready.clear()
            samples = emptyMap()
            if (next.effects) {
                try {
                    val sounds = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
                        AudioAttributes.Builder(attributes).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    ).build()
                    pool = sounds
                    sounds.setOnLoadCompleteListener { source, id, status ->
                        if (source === pool && status == 0 && id != 0) ready.add(id)
                    }
                    samples = Cue.entries.associateWith { sounds.load(context, it.resource, 1) }
                } catch (error: RuntimeException) {
                    Log.w("MenuAudio", "Efectos no disponibles", error)
                    pool?.release()
                    pool = null
                }
            }
        }
    }

    fun play(cue: Cue = Cue.SELECT) {
        // SoundPool comparte el canal multimedia. No consultar isMusicActive entre dos efectos.
        if (interrupted || (channels.music && focus == null)) return
        if (cue.group in options?.mutedEffects.orEmpty()) return
        val sample = samples[cue] ?: return
        if (sample !in ready) return
        pool?.play(sample, .26f, .26f, 1, 0, 1f)
    }

    private fun startMusic(allowRetry: Boolean) {
        val audio = manager ?: return
        try {
            // Al salir de la partida todavía pueden quedar muestras del emulador.
            if (audio.isMusicActive) {
                if (allowRetry) handler.postDelayed(retry, 750)
                return
            }
            val playingTrack = track
            val player = MediaPlayer()
            music = player
            player.setAudioAttributes(attributes)
            context.resources.openRawResourceFd(track).use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            player.isLooping = true
            player.setVolume(.28f, .28f)
            player.setOnErrorListener { failed, what, extra ->
                Log.w("MenuAudio", "Error de reproducción $what/$extra")
                if (music === failed) stopMusic()
                true
            }
            player.setOnPreparedListener {
                if (music !== player) return@setOnPreparedListener
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener { change ->
                        if (music !== player) return@setOnAudioFocusChangeListener
                        safely {
                            when (change) {
                                AudioManager.AUDIOFOCUS_LOSS -> stopMusic()
                                AudioManager.AUDIOFOCUS_GAIN -> {
                                    interrupted = false
                                    if (playingTrack == track) player.start() else {
                                        stopMusic()
                                        startMusic(true)
                                    }
                                }
                                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                                    interrupted = true
                                    player.pause()
                                }
                            }
                        }
                    }.build()
                safely {
                    if (!audio.isMusicActive && audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                        focus = request
                        player.start()
                    } else {
                        stopMusic()
                        if (allowRetry) handler.postDelayed(retry, 750)
                    }
                }
            }
            player.prepareAsync()
        } catch (error: IOException) {
            Log.w("MenuAudio", "No se pudo leer el tema", error)
            stopMusic()
        } catch (error: RuntimeException) {
            Log.w("MenuAudio", "Música no disponible", error)
            stopMusic()
        }
    }

    private fun safely(action: () -> Unit) {
        try {
            action()
        } catch (error: RuntimeException) {
            Log.w("MenuAudio", "No se pudo cambiar el foco de audio", error)
            stopMusic()
        }
    }

    private fun stopMusic() {
        handler.removeCallbacks(retry)
        val player = music
        music = null
        player?.release()
        focus?.let { manager?.abandonAudioFocusRequest(it) }
        focus = null
        interrupted = false
    }
}
