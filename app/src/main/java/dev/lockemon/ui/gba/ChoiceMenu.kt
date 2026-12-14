package dev.lockemon.ui.gba

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Menú vertical con cursor ▶: cruceta mueve, A elige, B llama a [onB]; tocar una opción la elige.
 * Con un `DialogBox` en pantalla, solo el componente activo pasa `requestFocusOnStart = true`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChoiceMenu(
    options: List<String>, onChoose: (Int) -> Unit, modifier: Modifier = Modifier, initial: Int = 0,
    requestFocusOnStart: Boolean = true, onB: () -> Unit = {},
    tags: List<String>? = null, followCursor: Boolean = false,
) {
    val audio = LocalMenuAudio.current
    val oak = dev.lockemon.ui.title.LocalOak.current
    fun choose(index: Int) {
        oak?.leave?.invoke()
        audio?.play(menuCue(tags?.getOrNull(index).orEmpty()))
        onChoose(index)
    }
    var cursor by remember { mutableIntStateOf(initial.coerceIn(0, (options.size - 1).coerceAtLeast(0))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(requestFocusOnStart) { if (requestFocusOnStart) focus.requestFocus() }
    GbaWindow(modifier = modifier.width(IntrinsicSize.Max).focusRequester(focus).focusable().gbaKeys(
        onUp = { if (cursor > 0) audio?.play(Cue.TAB); cursor = (cursor - 1).coerceAtLeast(0) },
        onDown = { if (cursor < options.lastIndex) audio?.play(Cue.TAB); cursor = (cursor + 1).coerceAtMost((options.size - 1).coerceAtLeast(0)) },
        onA = { if (cursor in options.indices) choose(cursor) }, onB = { audio?.play(Cue.BACK); onB() },
    )) {
        Column {
            options.forEachIndexed { i, label ->
                val bring = if (followCursor) remember { BringIntoViewRequester() } else null
                if (bring != null && i == cursor) LaunchedEffect(bring) { bring.bringIntoView() }
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag(tags?.getOrNull(i) ?: "choice-$i")
                        .then(if (bring != null) Modifier.bringIntoViewRequester(bring) else Modifier)
                        .background(if (pressed) Color(0xFFFFF2C6) else Color.Transparent)
                        .semantics { selected = i == cursor }
                        .clickable(role = Role.Button, indication = null, interactionSource = interaction) {
                            cursor = i; choose(i)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(14.dp, 16.dp).testTag(if (i == cursor) "cursor" else "nocursor-$i")) {
                        if (i == cursor) PixelArrow(GbaInk, down = false, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = gbaText())
                }
            }
        }
    }
}
