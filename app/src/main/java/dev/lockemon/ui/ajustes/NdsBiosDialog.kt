package dev.lockemon.ui.ajustes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import dev.lockemon.game.NdsSystem
import dev.lockemon.game.NdsSystemFile
import dev.lockemon.ui.gba.MenuOption
import dev.lockemon.ui.gba.MenuWindow
import dev.lockemon.ui.gba.TextBox
import dev.lockemon.ui.gba.gbaText
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun NdsBiosDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val system = remember(context) { NdsSystem(context) }
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf<NdsSystemFile?>(null) }
    var installed by remember { mutableStateOf(emptySet<NdsSystemFile>()) }
    val ready = installed.size == NdsSystemFile.entries.size
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(system) { installed = withContext(Dispatchers.IO) { system.installed() } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val type = selected
        selected = null
        if (uri != null && type != null) scope.launch {
            busy = true
            try {
                installed = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Archivo inaccesible")
                    system.install(type, stream)
                    system.installed()
                }
                status = "${type.filename} importado. Se aplicará al volver a abrir el juego."
            } catch (e: IllegalArgumentException) {
                status = e.message
            } catch (_: IOException) {
                status = "No se pudo importar ${type.filename}."
            } catch (_: SecurityException) {
                status = "Android no permitió leer ${type.filename}."
            } finally {
                busy = false
            }
        }
    }
    Dialog(onDismissRequest = { if (!busy) onClose() }) {
        Column {
            TextBox(Modifier.fillMaxWidth()) {
                Text(status ?: if (ready) "BIOS locales listas para el próximo arranque."
                    else "FreeBIOS activa. Las tres BIOS locales son opcionales.", style = gbaText())
            }
            if (!busy) MenuWindow(
                NdsSystemFile.entries.map { file ->
                    MenuOption(file.filename + if (file in installed) " · OK" else "", "nds-bios-${file.name}") {
                        selected = file
                        picker.launch(arrayOf("*/*"))
                    }
                } + listOf(
                    MenuOption("BORRAR BIOS", "nds-bios-clear") {
                        busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { system.clear() }
                                installed = emptySet()
                                status = "FreeBIOS se usará la próxima vez."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    MenuOption("VOLVER", "nds-bios-back", onClose),
                ), Modifier.fillMaxWidth(),
            )
        }
    }
}
