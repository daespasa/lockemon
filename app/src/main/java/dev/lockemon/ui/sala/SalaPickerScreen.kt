package dev.lockemon.ui.sala

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Mis salas", style = MaterialTheme.typography.headlineLarge)
        if (onRetry != null) InkButton("Volver a cargar salas", onRetry, enabled = !busy)
        rooms.forEach { room -> InkButton(room.name, { onRoom(room.id) }, enabled = !busy) }
        OutlinedTextField(code, { code = it.take(6).uppercase() }, label = { Text("Código de invitación") }, singleLine = true)
        InkButton("Unirse a sala", { onJoin(code) }, primary = true, enabled = !busy && code.length == 6)
        OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nombre de la nueva sala") }, singleLine = true)
        InkButton("Elegir ROM y crear sala", { picker.launch(arrayOf("*/*")) }, enabled = !busy && name.isNotBlank())
        TextButton(onClick = onLogout, enabled = !busy) { Text("Cerrar sesión") }
    }
}
