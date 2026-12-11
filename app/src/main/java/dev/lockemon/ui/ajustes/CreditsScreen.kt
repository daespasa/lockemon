package dev.lockemon.ui.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.gbaKeys
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.motion.rememberReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Aviso legal, literal de la especificación. */
const val LEGAL_NOTICE = "Pokémon y todos sus nombres y gráficos pertenecen a Nintendo, Game Freak y The Pokémon Company. " +
    "Lockemon es un proyecto de fans sin ánimo de lucro, sin anuncios ni pagos, y no incluye ROMs"

private const val SCROLL_DP_PER_SECOND = 28f
private val Gold = Color(0xFFF8D868)
private val Pale = Color(0xFFE8E8F0)

/** Entradas «- **Nombre** resto» del manifiesto de créditos, incluidas las licencias GPL-3.0 de melonDS y melonDS DS. */
internal fun creditItems(markdown: String): List<Pair<String, String>> {
    val items = mutableListOf<Pair<String, StringBuilder>>()
    for (line in markdown.lines()) {
        val head = Regex("""^- \*\*(.+?)\*\*\s*(.*)$""").find(line)
        if (head != null) items += head.groupValues[1] to StringBuilder(head.groupValues[2])
        else if (line.isNotBlank() && line.startsWith(" ") && items.isNotEmpty()) items.last().second.append(' ').append(line.trim())
    }
    return items.map { (name, text) -> name to text.toString() }
}

/**
 * Créditos como los del juego: texto claro sobre negro que sube despacio. Un toque o A pausa/reanuda,
 * B vuelve; con «Quitar animaciones» no se mueve (se puede desplazar con el dedo).
 */
@Composable
fun CreditsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val items by produceState(emptyList<Pair<String, String>>()) {
        value = withContext(Dispatchers.IO) {
            creditItems(context.assets.open("gamedata/CREDITS.md").bufferedReader().use { it.readText() })
        }
    }
    val reduced = rememberReducedMotion()
    val scroll = rememberScrollState()
    var paused by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current.density
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(paused, reduced, items) {
        if (paused || reduced || items.isEmpty()) return@LaunchedEffect
        val end = snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE && it > 0 }
        val ms = ((end - scroll.value) / (SCROLL_DP_PER_SECOND * density) * 1000).toInt()
        if (ms > 0) scroll.animateScrollTo(end, tween(ms, easing = LinearEasing))
    }
    BackHandler(onBack = onBack)
    val title = gbaText().copy(color = Gold, shadow = null)
    val body = gbaText().copy(color = Pale, shadow = null)

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black).testTag("credits")
            .focusRequester(focus).focusable().gbaKeys(onA = { paused = !paused }, onB = onBack)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = if (paused) "Reanudar" else "Pausar", role = Role.Button) { paused = !paused },
    ) {
        val screen = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll, enabled = reduced || paused).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(screen))
            Text("CRÉDITOS", style = title, textAlign = TextAlign.Center)
            items.forEach { (name, text) ->
                Spacer(Modifier.height(28.dp))
                Text(name.uppercase(), style = title, textAlign = TextAlign.Center)
                Text(text, style = body, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(36.dp))
            Text(LEGAL_NOTICE, style = body, textAlign = TextAlign.Center)
            Spacer(Modifier.height(screen / 2))
        }
        Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("VOLVER", style = title, modifier = Modifier.heightIn(min = 44.dp).wrapContentHeight(Alignment.CenterVertically)
                .clickable(role = Role.Button, onClick = onBack).padding(horizontal = 8.dp))
            Spacer(Modifier.weight(1f))
            if (paused) Text("PAUSA", style = body)
        }
    }
}
