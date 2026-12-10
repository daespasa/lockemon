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
internal fun AdminScreen(
    state: RoomState, data: GameData, busy: Boolean, onRules: () -> Unit,
    onGift: (String, SaveEdit) -> Unit, onCloseLocke: () -> Unit, onIdentity: (() -> Unit)?,
    onResetBaseline: (String) -> Unit, onSetAdmin: (String, Boolean) -> Unit, onKick: (String) -> Unit,
) {
    var recipient by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var selected by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var confirm by rememberSaveable(state.room.id) { mutableStateOf<MemberAction?>(null) }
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
        item("recipients") { Text("ENTRENADORES", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp)) }
        items(state.members, key = { it.memberId }) { member ->
            RoomAction(member.name.ifBlank { "Entrenador" }, "admin-member-${member.memberId}",
                { selected = member.memberId }, Modifier.fillMaxWidth(),
                description = "Gestionar a ${member.name.ifBlank { "un entrenador" }}")
        }
    }
    state.members.firstOrNull { it.memberId == selected }?.let { member ->
        val name = member.name.ifBlank { "Entrenador" }
        val isOwner = member.userId == state.room.owner
        val isAdmin = member.userId in state.room.admins
        val ownerCanManage = state.members.any { it.isMe && it.userId == state.room.owner }
        fun close() { selected = null; confirm = null }
        fun complete(action: () -> Unit) { close(); action() }
        Dialog(onDismissRequest = ::close) {
            GbaWindow(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val action = confirm
                    if (action == null) {
                        Text(name, style = gbaText())
                        MenuWindow(buildList {
                            if (!busy) {
                                add(MenuOption("DAR RECOMPENSA", "admin-gift-${member.memberId}") {
                                    complete { recipient = member.memberId }
                                })
                                add(MenuOption(MemberAction.RESET.label, "admin-reset") { confirm = MemberAction.RESET })
                                if (ownerCanManage && !isOwner) {
                                    val label = if (isAdmin) "QUITAR ADMIN" else "NOMBRAR ADMIN"
                                    add(MenuOption(label, "admin-toggle") { complete { onSetAdmin(member.memberId, !isAdmin) } })
                                }
                                if (!member.isMe && !isOwner && (ownerCanManage || !isAdmin)) {
                                    add(MenuOption(MemberAction.KICK.label, "admin-kick") { confirm = MemberAction.KICK })
                                }
                            }
                            add(MenuOption("VOLVER", "admin-member-back", ::close))
                        }, modifier = Modifier.fillMaxWidth(), requestFocusOnStart = true)
                    } else {
                        val question = when (action) {
                            MemberAction.RESET -> "¿Reiniciar la base de guardado de $name? Su próxima subida fijará la nueva base."
                            MemberAction.KICK -> "¿Expulsar a $name? Se borrarán su respaldo en la nube y sus eventos de la sala."
                        }
                        Text(question, style = gbaText())
                        MenuWindow(buildList {
                            add(MenuOption("CANCELAR", "admin-cancel-member-action") { confirm = null })
                            if (!busy) add(MenuOption(action.label, "admin-confirm-member-action") {
                                complete {
                                    when (action) {
                                        MemberAction.RESET -> onResetBaseline(member.memberId)
                                        MemberAction.KICK -> onKick(member.memberId)
                                    }
                                }
                            })
                        }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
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

private enum class MemberAction(val label: String) {
    RESET("REINICIAR BASE DE GUARDADO"),
    KICK("EXPULSAR"),
}
