package dev.lockemon.ui.gba

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class TextSpeed(val msPerLetter: Long) { SLOW(60), MID(30), FAST(8) }

val LocalTextSpeed = compositionLocalOf { TextSpeed.MID }

private val Arrow = Color(0xFFD83828)

/** Diálogo inferior: texto letra a letra; un toque (o A) completa la página y otro pasa a la siguiente. */
@Composable
fun DialogBox(pages: List<String>, speed: TextSpeed, onFinished: () -> Unit, modifier: Modifier = Modifier) {
    var page by remember(pages) { mutableIntStateOf(0) }
    var shown by remember(pages) { mutableIntStateOf(0) }
    val reduced = rememberReducedMotion()
    val text = pages.getOrElse(page) { "" }
    val complete = shown >= text.length
    var blink by remember { mutableStateOf(true) }

    LaunchedEffect(pages, page) {
        if (reduced) { shown = text.length; return@LaunchedEffect }
        shown = 0
        while (shown < text.length) { delay(speed.msPerLetter); shown++ }
    }
    LaunchedEffect(complete) {
        blink = true
        while (complete && !reduced) { delay(400); blink = !blink }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun advance() {
        when {
            !complete -> shown = text.length
            page < pages.lastIndex -> page++
            else -> onFinished()
        }
    }

    GbaWindow(modifier = modifier.fillMaxWidth().testTag("dialogBox")
        .focusRequester(focus).focusable().gbaKeys(onA = ::advance)
        .semantics { contentDescription = text }
        .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, onClick = ::advance)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 84.dp)) {
            Text(text.take(shown), style = GbaText, modifier = Modifier.padding(end = 24.dp))
            if (complete && blink) PixelArrow(Arrow, down = true,
                Modifier.align(Alignment.BottomEnd).size(18.dp, 12.dp))
        }
    }
}
