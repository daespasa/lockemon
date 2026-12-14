package dev.lockemon.ui.gba

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val UPPER = "ABCDEFGHIJKLMNÑOPQRSTUVWXYZÁÉÍÓÚÜ.-"
// Todos tienen glifo en la letra de Esmeralda (comprobado con fc-query).
private const val OTHERS = "0123456789!?¿¡.,-:'/&()+"
private val PAGES = listOf(UPPER, UPPER.lowercase(), OTHERS)
private val PAGE_NAMES = listOf("MAYÚS", "minús", "OTROS")
private const val COLS = 7
private val Highlight = Color(0xFFFFD8A0)

/**
 * Teclado de nombre: páginas MAYÚS, minús y OTROS (cifras y signos; SELECT pasa de página), BORRA y FIN. Con [alphabet]
 * solo ofrece esos caracteres (sin MAYÚS/minús), p. ej. para un código; [label] es lo que lee TalkBack.
 */
@Composable
fun GbaKeyboard(
    value: String, maxLength: Int, onChange: (String) -> Unit, onDone: () -> Unit,
    requestFocusOnStart: Boolean = true, alphabet: String? = null, label: String = "Nombre",
    inlineDigits: Boolean = false,
) {
    val audio = LocalMenuAudio.current
    var page by remember { mutableIntStateOf(0) }
    var row by remember { mutableIntStateOf(0) }
    var col by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    GbaWindow {
        // Tantas columnas de 44 dp como quepan (7 como máximo): en móviles estrechos la rejilla gana filas.
        BoxWithConstraints {
            val cols = (maxWidth / 44.dp).toInt().coerceIn(1, COLS)
            val letters = alphabet ?: if (inlineDigits && page < 2) PAGES[page] + "0123456789 " else PAGES[page]
            val letterRows = letters.chunked(cols)
            val lastRow = letterRows.size // fila de comandos: siguiente página, BORRA, FIN
            val commands = if (alphabet != null) listOf("BORRA", "FIN") else listOf(PAGE_NAMES[(page + 1) % PAGES.size], "BORRA", "FIN")
            val rowSize = { r: Int -> if (r == lastRow) commands.size else letterRows[r].length }
            // Al cambiar el número de columnas (girar el móvil) el cursor puede quedar fuera.
            val curRow = row.coerceIn(0, lastRow)
            val curCol = col.coerceIn(0, rowSize(curRow) - 1)

            fun move(r: Int, c: Int) { row = r.coerceIn(0, lastRow); col = c.coerceIn(0, rowSize(row) - 1) }
            fun type(ch: Char) { if (value.length < maxLength) { audio?.play(); onChange(value + ch) } }
            fun delete() { if (value.isNotEmpty()) { audio?.play(Cue.BACK); onChange(value.dropLast(1)) } }
            fun nextPage() { if (alphabet == null) page = (page + 1) % PAGES.size }
            fun command(c: Int) = when (commands[c]) { "BORRA" -> delete(); "FIN" -> { audio?.play(Cue.SAVE); onDone() }; else -> nextPage() }
            fun activate(r: Int, c: Int) { if (r == lastRow) command(c) else type(letterRows[r][c]) }

            LaunchedEffect(requestFocusOnStart) { if (requestFocusOnStart) focus.requestFocus() }
            Column(
                Modifier.focusRequester(focus).focusable().gbaKeys(
                    onUp = { move(curRow - 1, curCol) }, onDown = { move(curRow + 1, curCol) },
                    onLeft = { move(curRow, curCol - 1) }, onRight = { move(curRow, curCol + 1) },
                    onA = { activate(curRow, curCol) }, onB = ::delete, onSelect = ::nextPage,
                ).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text((value + "_".repeat((maxLength - value.length).coerceAtLeast(0))).toList().joinToString(" "),
                    style = gbaText(), modifier = Modifier.testTag("keyboardValue").padding(bottom = 8.dp)
                        .semantics { contentDescription = "$label: $value" })
                letterRows.forEachIndexed { r, chars ->
                    Row {
                        chars.forEachIndexed { c, ch ->
                            Key(if (ch == ' ') "ESP" else ch.toString(), if (ch == ' ') "key-space" else "key-$ch",
                                r == curRow && c == curCol, Modifier.size(44.dp)) { move(r, c); type(ch) }
                        }
                    }
                }
                Row(Modifier.padding(top = 4.dp)) {
                    commands.forEachIndexed { c, cmd ->
                        Key(cmd, "cmd-$c", curRow == lastRow && c == curCol, Modifier.widthIn(min = 44.dp).height(44.dp), 6.dp) {
                            move(lastRow, c); command(c)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Key(label: String, tag: String, selected: Boolean, modifier: Modifier, pad: Dp = 0.dp, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier.testTag(tag).semantics {
            this.selected = selected
            if (tag == "key-space") contentDescription = "Espacio"
        }
            .background(when { pressed -> Color(0xFFFFF2C6); selected -> Highlight; else -> Color.Transparent })
            .clickable(role = Role.Button, indication = null, interactionSource = interaction, onClick = onClick)
            .padding(horizontal = pad),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = gbaText(), textAlign = TextAlign.Center) }
}
