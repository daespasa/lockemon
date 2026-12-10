package dev.lockemon.ui.sala

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.share.inviteLink
import dev.lockemon.share.inviteText
import dev.lockemon.share.qrMatrix
import dev.lockemon.ui.gba.*

/** INVITAR A <SALA>: código en grande, QR del enlace y ENVIAR / COPIAR / CERRAR. */
@Composable
fun InviteWindow(room: String, code: String, onShare: (String) -> Unit, onCopy: () -> Unit, onClose: () -> Unit) {
    val qr = remember(code) { qrMatrix(inviteLink(code)) }
    var copied by rememberSaveable(code) { mutableStateOf(false) }
    GbaWindow(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("INVITAR A ${room.uppercase()}", style = gbaText(), maxLines = 1)
            InfoTag(code)
            // Módulos de tamaño entero en px para que el lector no vea bordes borrosos.
            Canvas(Modifier.size(220.dp).testTag("invite-qr").semantics { contentDescription = "QR para unirse a $room" }) {
                val cell = (size.minDimension / qr.width).toInt().coerceAtLeast(1).toFloat()
                val side = cell * qr.width
                val o = Offset((size.width - side) / 2, (size.height - side) / 2)
                drawRect(Color.White, o, Size(side, side))
                for (y in 0 until qr.height) for (x in 0 until qr.width) if (qr[x, y])
                    drawRect(GbaInk, Offset(o.x + x * cell, o.y + y * cell), Size(cell, cell))
            }
            TextBox(Modifier.fillMaxWidth()) { Text("Escanéalo o envía el enlace a tus amigos.", style = gbaText()) }
            MenuWindow(listOf(
                MenuOption("ENVIAR", "share") { onShare(inviteText(room, code)) },
                MenuOption(if (copied) "COPIADO" else "COPIAR", "copy") {
                    copied = true
                    onCopy()
                },
                MenuOption("CERRAR", "close-invite", onClose),
            ), requestFocusOnStart = true)
        }
    }
}
