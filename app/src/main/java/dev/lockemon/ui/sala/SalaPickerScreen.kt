package dev.lockemon.ui.sala

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import android.net.Uri
import dev.lockemon.data.RoomDto
import dev.lockemon.ui.theme.InkButton

@Composable
fun SalaPickerScreen(rooms: List<RoomDto>, busy: Boolean, onRoom: (String) -> Unit, onJoin: (String) -> Unit,
                     onCreate: (String, Uri) -> Unit, onLogout: () -> Unit, onRetry: (() -> Unit)? = null) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onCreate(name.trim(), uri)
    }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item("title") { Text("Mis salas", style = MaterialTheme.typography.headlineLarge) }
        if (onRetry != null) item("retry") { InkButton("Volver a cargar salas", onRetry, enabled = !busy) }
        items(rooms, key = { it.id }) { room ->
            InkButton(room.name, { onRoom(room.id) }, enabled = !busy,
                modifier = Modifier.semantics { contentDescription = "Abrir sala ${room.name}" })
        }
        item("code") { OutlinedTextField(code, { code = it.take(6).uppercase() }, label = { Text("Código de invitación") }, singleLine = true) }
        item("join") { InkButton("Unirse a sala", { onJoin(code) }, primary = true, enabled = !busy && code.length == 6) }
        item("name") { OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nombre de la nueva sala") }, singleLine = true) }
        item("create") { InkButton("Elegir ROM y crear sala", { picker.launch(arrayOf("*/*")) }, enabled = !busy && name.isNotBlank()) }
        item("logout") { InkButton("Cerrar sesión", onLogout, enabled = !busy) }
    }
}
