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
import java.io.IOException

internal val LocalMenuAudio = staticCompositionLocalOf<MenuAudio?> { null }

internal enum class Cue(val resource: Int) {
    SELECT(R.raw.menu_select), BACK(R.raw.menu_back), STEP(R.raw.menu_step),
    CATCH(R.raw.menu_catch), REWARD(R.raw.menu_reward),
}

internal fun menuCue(tag: String) = when {
    tag == "demo-catch" -> Cue.CATCH
    tag == "demo-claim" || tag == "demo-summary" -> Cue.REWARD
    tag.endsWith("-back") || tag.endsWith("-exit") || tag == "oak-prev" -> Cue.BACK
    tag.startsWith("demo-") -> Cue.STEP
    else -> Cue.SELECT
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
        if (next.music != old.music) {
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
            val player = MediaPlayer()
            music = player
            player.setAudioAttributes(attributes)
            context.resources.openRawResourceFd(R.raw.menu_theme).use {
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
                                AudioManager.AUDIOFOCUS_GAIN -> { interrupted = false; player.start() }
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
