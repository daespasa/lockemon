package dev.lockemon.ui.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.ui.gba.*

@Composable
internal fun SoundOptions(options: GameOptions, change: ((GameOptions) -> GameOptions) -> Unit, back: () -> Unit) {
    BackHandler { back() }
    val focus = remember { FocusRequester() }
    val guided = dev.lockemon.ui.title.LocalOak.current?.stop != null
    LaunchedEffect(Unit) { if (!guided) focus.requestFocus() }
    val wide = Modifier.fillMaxWidth()
    val on = options.sound
    Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding()
        .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(wide) {
            Text("OPCIONES · SONIDO", Modifier.semantics { heading() }, style = gbaText())
        }
        RoomAction("VOLVER", "audio-back", back, wide.focusRequester(focus))
        AudioSwitch("Sonido general", "sound", on, true) { change { it.copy(sound = !it.sound) } }
        if (!on) Text("Todo silenciado. Tus ajustes se conservan.", style = gbaText())
        AudioSwitch("Audio del juego", "game", options.gameSound, on) { change { it.copy(gameSound = !it.gameSound) } }
        AudioSwitch("Juego a 2×", "double", options.doubleAudio, on && options.gameSound) {
            change { it.copy(doubleAudio = !it.doubleAudio) }
        }
        TabCard("MÚSICA DE MENÚ", Section.DIARIO.color, wide) {
            AudioSwitch("Música", "music", options.menuMusic, on) { change { it.copy(menuMusic = !it.menuMusic) } }
            for (choice in MusicChoice.entries) {
                val selected = options.musicChoice == choice
                RoomAction(choice.label, "audio-track-${choice.name}", {
                    change { it.copy(musicChoice = choice) }
                }, wide.padding(top = 5.dp), enabled = on && options.menuMusic,
                    tone = if (selected) Section.PREMIOS.color else androidx.compose.ui.graphics.Color.White,
                    detail = if (selected) "Elegida" else null)
            }
        }
        TabCard("EFECTOS", Section.TORNEOS.color, wide) {
            AudioSwitch("Todos los efectos", "effects", options.menuEffects, on) {
                change { it.copy(menuEffects = !it.menuEffects) }
            }
            for (group in EffectGroup.entries) {
                AudioSwitch(group.label, group.name, group !in options.mutedEffects, on && options.menuEffects) {
                    change { current ->
                        val muted = current.mutedEffects
                        current.copy(mutedEffects = if (group in muted) muted - group else muted + group)
                    }
                }
            }
        }
        RoomAction("LISTO", "audio-done", back, wide)
    }
}

@Composable
private fun AudioSwitch(label: String, key: String, active: Boolean, enabled: Boolean, toggle: () -> Unit) {
    RoomAction("$label · ${if (active) "Sí" else "No"}", "audio-$key", toggle,
        Modifier.fillMaxWidth().padding(top = 4.dp), enabled = enabled, checked = active)
}
