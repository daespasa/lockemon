package dev.lockemon.ui.gba

import dev.lockemon.ui.motion.rememberReducedMotion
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

enum class TextSpeed(val msPerLetter: Long) { SLOW(60), MID(30), FAST(8) }

val LocalTextSpeed = compositionLocalOf { TextSpeed.MID }

private val Arrow = Color(0xFFD83828)

/**
 * Diálogo inferior: texto letra a letra; un toque (o A) completa la página y otro pasa a la siguiente.
 * `onFinished` se llama una sola vez por `pages`. Con varios componentes de juego en pantalla
 * (diálogo + menú), solo el activo debe tener `requestFocusOnStart = true`; la bienvenida pasa `false`
 * al diálogo mientras el menú de respuesta está activo.
 */
@Composable
fun DialogBox(
    pages: List<String>, speed: TextSpeed, onFinished: () -> Unit, modifier: Modifier = Modifier,
    requestFocusOnStart: Boolean = true,
) {
    var page by remember(pages) { mutableIntStateOf(0) }
    var shown by remember(pages, page) { mutableIntStateOf(0) }
    var fired by remember(pages) { mutableStateOf(false) }
    val reduced = rememberReducedMotion()
    val text = pages.getOrElse(page) { "" }
    val complete = shown >= text.length
    var blink by remember { mutableStateOf(true) }

    LaunchedEffect(pages, page, reduced) {
        if (reduced) { shown = text.length; return@LaunchedEffect }
        while (shown < text.length) { delay(speed.msPerLetter); shown++ }
    }
    LaunchedEffect(complete, reduced) {
        blink = true
        while (complete && !reduced) { delay(400); blink = !blink }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(requestFocusOnStart) { if (requestFocusOnStart) focus.requestFocus() }

    fun advance() {
        when {
            !complete -> shown = text.length
            page < pages.lastIndex -> page++
            !fired -> { fired = true; onFinished() }
        }
    }

    GbaWindow(modifier = modifier.fillMaxWidth().testTag("dialogBox")
        .focusRequester(focus).focusable().gbaKeys(onA = ::advance)
        .semantics { contentDescription = text; liveRegion = LiveRegionMode.Polite }
        .clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
            onClickLabel = "Continuar", role = Role.Button, onClick = ::advance,
        )) {
        val style = dialogText()
        // Siempre dos líneas de alto, como el diálogo de Gen 3.
        val twoLines = with(LocalDensity.current) { (style.lineHeight * 2).toDp() }
        Box(Modifier.fillMaxWidth().heightIn(min = twoLines)) {
            Text(text.take(shown), style = style, modifier = Modifier.padding(end = 24.dp))
            if (complete && blink) PixelArrow(Arrow, down = true,
                Modifier.align(Alignment.BottomEnd).size(18.dp, 12.dp).testTag("dialogArrow"))
        }
    }
}
