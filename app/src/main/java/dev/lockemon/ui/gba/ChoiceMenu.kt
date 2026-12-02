package dev.lockemon.ui.gba

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Menú vertical con cursor ▶: cruceta mueve, A elige; tocar una opción la elige. */
@Composable
fun ChoiceMenu(options: List<String>, onChoose: (Int) -> Unit, initial: Int = 0) {
    var cursor by remember { mutableIntStateOf(initial.coerceIn(0, (options.size - 1).coerceAtLeast(0))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    GbaWindow(modifier = Modifier.width(IntrinsicSize.Max).focusRequester(focus).focusable().gbaKeys(
        onUp = { cursor = (cursor - 1).coerceAtLeast(0) },
        onDown = { cursor = (cursor + 1).coerceAtMost(options.lastIndex) },
        onA = { onChoose(cursor) },
    )) {
        Column {
            options.forEachIndexed { i, label ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("choice-$i")
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                            cursor = i; onChoose(i)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(14.dp, 16.dp).testTag(if (i == cursor) "cursor" else "nocursor-$i")) {
                        if (i == cursor) PixelArrow(GbaInk, down = false, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = GbaText)
                }
            }
        }
    }
}
