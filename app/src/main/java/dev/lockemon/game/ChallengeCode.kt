package dev.lockemon.game

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.sala.RandomPreset

internal data class ChallengeCode(val preset: RandomPreset, val seed: Int) {
    init { require(seed > 0 && preset in localPresets) }

    fun encode(): String = "LK1-${preset.name}-$seed"

    companion object {
        fun parse(text: String): ChallengeCode? {
            val fields = text.trim().uppercase().split('-')
            if (fields.size != 3 || fields[0] != "LK1") return null
            val preset = localPresets.find { it.name == fields[1] } ?: return null
            val seed = fields[2].toIntOrNull()?.takeIf { it > 0 && it.toString() == fields[2] } ?: return null
            return ChallengeCode(preset, seed)
        }
    }
}

@Composable
internal fun ChallengePanel(preset: RandomPreset, seed: String, apply: (ChallengeCode) -> Unit) {
    val clipboard = LocalClipboardManager.current
    var entering by rememberSaveable { mutableStateOf(false) }
    var value by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable(preset, seed) { mutableStateOf("") }
    val number = seed.toIntOrNull()
    if (entering) {
        GbaTextField(value, { if (it.length <= 32) value = it }, placeholder = "LK1-…", contentDescription = "Código de reto")
        val code = ChallengeCode.parse(value)
        RoomAction("APLICAR CÓDIGO", "apply-code", {
            if (code != null) {
                apply(code)
                value = ""
                entering = false
                message = ""
            }
        }, Modifier.fillMaxWidth(), enabled = code != null)
    } else {
        RoomAction("COPIAR RETO", "copy-code", {
            if (number != null && number > 0) {
                val code = ChallengeCode(preset, number).encode()
                clipboard.setText(AnnotatedString(code))
                message = "Copiado · $code"
            }
        }, Modifier.fillMaxWidth(), enabled = number != null && number > 0)
    }
    RoomAction(if (entering) "CANCELAR" else "INTRODUCIR RETO", "enter-code", {
        entering = !entering
        message = ""
    }, Modifier.fillMaxWidth())
    if (message.isNotEmpty()) Text(message, style = gbaText())
    Text("Comparte perfil y semilla. Usad la misma revisión de ROM y de Lockemon.", style = gbaText())
}
