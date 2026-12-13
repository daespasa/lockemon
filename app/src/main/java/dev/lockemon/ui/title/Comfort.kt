package dev.lockemon.ui.title

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.lockemon.data.*
import dev.lockemon.ui.gba.*

@Composable
internal fun Comfort(change: ((GameOptions) -> GameOptions) -> Unit, firstAction: Modifier) {
    val options = LocalGameOptions.current
    val wide = Modifier.fillMaxWidth()
    TabCard("LECTURA Y CONTROLES", Section.TORNEOS.color, wide) {
        Text("Vista previa · Tu aventura empieza aquí.", style = gbaText())
        ComfortSwitch("Letra grande", "large", options.largeText, firstAction) { change { it.copy(largeText = !it.largeText) } }
        ComfortSwitch("Letra sencilla", "plain", options.plainText) { change { it.copy(plainText = !it.plainText) } }
        ComfortSwitch("Alto contraste", "contrast", options.contrast) { change { it.copy(contrast = !it.contrast) } }
        ComfortSwitch("Reducir movimiento", "motion", options.reduceMotion) { change { it.copy(reduceMotion = !it.reduceMotion) } }
        ComfortSwitch("Modo zurdo", "left", options.leftHanded) { change { it.copy(leftHanded = !it.leftHanded) } }
        Text("El modo zurdo cambia de lado los mandos predeterminados de GB, GBA y DS. Tus ajustes manuales tienen prioridad.", style = gbaText())
        val size = when (options.buttons) {
            ButtonSize.S -> "Pequeños"
            ButtonSize.M -> "Medianos"
            ButtonSize.L -> "Grandes"
        }
        RoomAction("Botones · $size", "comfort-size", {
            change { it.copy(buttons = ButtonSize.entries[(it.buttons.ordinal + 1) % ButtonSize.entries.size]) }
        }, wide, detail = "Cambia el tamaño en GB y GBA")
    }
}

@Composable
private fun ComfortSwitch(label: String, tag: String, enabled: Boolean, modifier: Modifier = Modifier, toggle: () -> Unit) {
    RoomAction("$label · ${if (enabled) "Sí" else "No"}", "comfort-$tag", toggle,
        modifier.fillMaxWidth().padding(top = 6.dp), checked = enabled)
}

@Composable
internal fun OakHelp(id: String, topic: String, answer: String) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RoomAction("OAK · $topic", "help-$id", { open = !open },
            Modifier.fillMaxWidth().semantics {
                stateDescription = if (open) "Ayuda abierta" else "Ayuda cerrada"
            }, detail = if (open) "Cerrar ayuda" else null)
        if (open) OakMessage(answer)
    }
}
