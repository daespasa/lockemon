package dev.lockemon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.UPLOAD_CONFLICT_MESSAGE
import dev.lockemon.ui.gba.MenuOption
import dev.lockemon.ui.gba.MenuWindow
import dev.lockemon.ui.gba.TextBox
import dev.lockemon.ui.gba.gbaText

@Composable
internal fun SaveRestoreDialog(
    conflict: Boolean,
    canPlayWithoutRestoring: Boolean,
    busy: Boolean,
    onCancel: () -> Unit,
    onPlayWithoutRestoring: () -> Unit,
    onRestore: () -> Unit,
) {
    Dialog(onDismissRequest = { if (!busy) onCancel() }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextBox(Modifier.fillMaxWidth()) {
                Text(
                    if (conflict) UPLOAD_CONFLICT_MESSAGE
                    else "Hay un guardado en la nube. Si restauras, se conservará una copia del guardado local legible.",
                    style = gbaText(),
                )
            }
            if (busy) {
                TextBox(Modifier.fillMaxWidth()) { Text("Restaurando guardado…", style = gbaText()) }
            } else {
                MenuWindow(buildList {
                    add(MenuOption("RESTAURAR ÚLTIMO GUARDADO", "restore-save", onRestore))
                    if (canPlayWithoutRestoring) {
                        add(MenuOption("JUGAR SIN RESTAURAR", "play-without-restore", onPlayWithoutRestoring))
                    }
                    add(MenuOption("VOLVER", "cancel-restore", onCancel))
                }, modifier = Modifier.fillMaxWidth(), requestFocusOnStart = true)
            }
        }
    }
}
