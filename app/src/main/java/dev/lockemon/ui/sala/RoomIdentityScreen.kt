package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.lockemon.data.RoomEmblem
import dev.lockemon.data.RoomMode
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.ItemSprite

internal val RoomMode.title: String get() = when (this) {
    RoomMode.PRIVATE -> "Privada"
    RoomMode.PUBLIC -> "Pública"
    RoomMode.SOLO -> "Locke en solitario"
}

private val RoomMode.description: String get() = when (this) {
    RoomMode.PRIVATE -> "Se entra con un código de invitación."
    RoomMode.PUBLIC -> "Aparece en el mundo y cualquiera con cuenta puede unirse."
    RoomMode.SOLO -> "Solo tú puedes jugar en esta partida."
}

private val RoomEmblem.title: String get() = when (this) {
    RoomEmblem.LEAF -> "Hoja"
    RoomEmblem.FLAME -> "Llama"
    RoomEmblem.WAVE -> "Ola"
    RoomEmblem.STAR -> "Estrella"
}

@Composable
internal fun RoomMark(emblem: RoomEmblem, size: Int = 24) {
    val sprite = when (emblem) {
        RoomEmblem.LEAF -> "leaf-stone"
        RoomEmblem.FLAME -> "fire-stone"
        RoomEmblem.WAVE -> "water-stone"
        RoomEmblem.STAR -> "star-piece"
    }
    ItemSprite(sprite, size)
}

@Composable
internal fun RoomIdentityScreen(
    title: String, initialName: String, mode: RoomMode, emblem: RoomEmblem,
    onEmblem: (RoomEmblem) -> Unit, onBack: () -> Unit, onAccept: (String) -> Unit,
    onMode: ((RoomMode) -> Unit)? = null, busy: Boolean = false,
) {
    val creating = onMode != null
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    BackHandler { onBack() }
    Column(
        Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SignWindow(Modifier.fillMaxWidth()) {
            Column {
                if (creating) Text("PASO 2/3 · SALA Y ROM", style = MaterialTheme.typography.bodyMedium)
                Text(title, style = gbaText())
            }
        }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GbaWindow(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (creating) Text(name, style = gbaText())
                    else {
                        Text("NOMBRE DE LA SALA", style = gbaText())
                        GbaTextField(
                            value = name,
                            onValueChange = { if (it.length <= 40) name = it },
                            modifier = Modifier.fillMaxWidth().testTag("identity-name"),
                            placeholder = "Nombre de la sala",
                            contentDescription = "Nombre de la sala",
                            singleLine = true,
                        )
                    }
                    Text("EMBLEMA", style = gbaText())
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RoomEmblem.entries.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                pair.forEach { mark ->
                                    Row(
                                        Modifier.weight(1f).heightIn(min = 48.dp)
                                            .border(2.dp, if (mark == emblem) GbaInk else GbaInk.copy(alpha = .25f))
                                            .selectable(mark == emblem, role = Role.RadioButton, enabled = !busy) { onEmblem(mark) }
                                            .testTag("emblem-${mark.id}").padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RoomMark(mark)
                                        Text(mark.title, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (onMode != null) GbaWindow(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("TIPO DE PARTIDA", style = gbaText())
                    RoomMode.entries.forEach { choice ->
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .border(2.dp, if (choice == mode) GbaInk else GbaInk.copy(alpha = .25f))
                                .selectable(choice == mode, role = Role.RadioButton, enabled = !busy) { onMode(choice) }
                                .testTag("room-mode-${choice.id}").padding(6.dp),
                        ) {
                            Text(choice.title, style = gbaText())
                            Text(choice.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (creating) TextBox(Modifier.fillMaxWidth()) {
                Text("Al aceptar se pedirá tu archivo .gba de Pokémon Esmeralda en español.", style = gbaText())
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomAction("VOLVER", "identity-back", onBack, Modifier.weight(1f))
            if (name.isNotBlank() && !busy) RoomAction(
                if (creating) "ELEGIR ROM" else "GUARDAR", "identity-accept", { onAccept(name.trim()) },
                Modifier.weight(1f), tone = Color(0xFFA8D68E),
            )
        }
    }
}
