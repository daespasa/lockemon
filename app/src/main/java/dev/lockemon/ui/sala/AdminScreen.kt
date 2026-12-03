package dev.lockemon.ui.sala

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.RoomState
import dev.lockemon.data.finished
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.ui.diario.GiftSheet
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.ItemSprite

@Composable
internal fun AdminScreen(state: RoomState, data: GameData, busy: Boolean, onRules: () -> Unit,
                         onGift: (String, SaveEdit) -> Unit, onCloseLocke: () -> Unit, onIdentity: (() -> Unit)? = null) {
    var recipient by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var closing by rememberSaveable(state.room.id) { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item("rules") {
            TabCard("REGLAMENTO", Section.ADMIN.color, Modifier.fillMaxWidth()) {
                RoomAction("EDITAR REGLAMENTO", "admin-rules", onRules, Modifier.fillMaxWidth(),
                    icon = { ItemSprite("card-key", 24) })
                if (!state.room.finished) {
                    Spacer(Modifier.height(6.dp))
                    RoomAction("CERRAR EL LOCKE", "admin-close", { closing = true }, Modifier.fillMaxWidth())
                }
            }
        }
        if (onIdentity != null) item("identity") {
            RoomAction("EDITAR IDENTIDAD", "admin-identity", onIdentity, Modifier.fillMaxWidth())
        }
        item("recipients") { Text("DAR RECOMPENSA", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp)) }
        items(state.members, key = { it.memberId }) { member ->
            RoomAction(member.name.ifBlank { "Entrenador" }, "admin-gift-${member.memberId}",
                { recipient = member.memberId }, Modifier.fillMaxWidth(),
                description = "Dar recompensa a ${member.name.ifBlank { "un entrenador" }}",
                icon = { ItemSprite("rare-candy", 24) })
        }
    }
    state.members.firstOrNull { it.memberId == recipient }?.let { member ->
        GiftSheet(data, member.name.ifBlank { "Entrenador" },
            { onGift(member.memberId, it) }, { recipient = null })
    }
    if (closing) Dialog(onDismissRequest = { closing = false }) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("¿Cerrar el locke? Se guardará la clasificación actual.", style = gbaText())
                MenuWindow(buildList {
                    add(MenuOption("VOLVER", "cancel-close-admin") { closing = false })
                    if (!busy) add(MenuOption("CERRAR EL LOCKE", "confirm-close-admin") {
                        closing = false
                        onCloseLocke()
                    })
                })
            }
        }
    }
}
