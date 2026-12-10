package dev.lockemon.ui.sala

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lockemon.R
import dev.lockemon.data.RoomDto
import dev.lockemon.data.RoomEmblem
import dev.lockemon.data.access
import dev.lockemon.ui.gba.SignWindow
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.theme.ProfileShortcut

@Composable
internal fun RoomTopBar(
    room: RoomDto, avatar: String, onRooms: () -> Unit, onOptions: () -> Unit, onProfile: (() -> Unit)?,
    modifier: Modifier = Modifier, detail: String? = null, actions: (@Composable () -> Unit)? = null,
) {
    SignWindow(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(44.dp).testTag("menu-rooms").clickable(role = Role.Button, onClick = onRooms),
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_room_return), "Volver a Mis salas",
                        Modifier.size(30.dp), tint = Color.Unspecified)
                }
                RoomMark(RoomEmblem.from(room.emblem), 22)
                Column(Modifier.weight(1f)) {
                    Text(room.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = gbaText())
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        val style = MaterialTheme.typography.bodySmall
                        Text(room.access.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style,
                            modifier = Modifier.weight(1f, fill = false))
                        detail?.let {
                            Text("·", style = style)
                            Text(it, maxLines = 1, style = style)
                        }
                    }
                }
                Box(Modifier.size(44.dp).testTag("menu-options").clickable(role = Role.Button, onClick = onOptions),
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_room_options), "Opciones",
                        Modifier.size(30.dp), tint = Color.Unspecified)
                }
                onProfile?.let { ProfileShortcut(avatar, it) }
            }
            actions?.invoke()
        }
    }
}
