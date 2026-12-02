package dev.lockemon.ui.gba

import dev.lockemon.ui.motion.rememberReducedMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import kotlin.math.ceil
import kotlin.math.hypot

private const val FADE_MS = 250
private const val SWIRL_MS = 600

/** Fundido a negro (o blanco) entre páginas: sale la anterior y entra la nueva, 250 ms en total. Sin animaciones, corte directo. */
@Composable
fun <T> FadeTransition(page: T, white: Boolean = false, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val reduced = rememberReducedMotion()
    val transition = updateTransition(page, label = "fade")
    // El fondo de color solo se pinta mientras dura el fundido; fuera de él cada página pone el suyo.
    val veil = if (transition.isRunning) (if (white) Color.White else Color.Black) else Color.Transparent
    Box(modifier.background(veil)) {
        transition.AnimatedContent(Modifier.fillMaxSize(), transitionSpec = {
            if (reduced) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(FADE_MS / 2, delayMillis = FADE_MS / 2, easing = LinearEasing)) togetherWith
                fadeOut(tween(FADE_MS / 2, easing = LinearEasing))).using(SizeTransform(clip = false))
        }) { content(it) }
    }
}

/** Remolino de entrada a combate: negro total que se abre en espiral en 600 ms sobre lo que hay debajo. */
@Composable
fun BattleSwirl(onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (rememberReducedMotion()) {
        LaunchedEffect(Unit) { onDone() }
        return
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(SWIRL_MS, easing = LinearEasing))
        onDone()
    }
    Canvas(modifier.fillMaxSize().testTag("battleSwirl")) {
        val wedges = 24
        val reach = hypot(size.width, size.height) / 2
        for (i in 0 until wedges) {
            // Cada cuña empieza a abrirse un poco después que la anterior; el radio baja a saltos de 1/16.
            val open = (progress.value * 1.6f - i / wedges.toFloat() * 0.6f).coerceIn(0f, 1f)
            val radius = ceil((1f - open) * 16) / 16 * reach
            if (radius > 0f) drawArc(Color.Black, i * 360f / wedges, 360f / wedges + 0.5f, true,
                Offset(center.x - radius, center.y - radius), Size(2 * radius, 2 * radius))
        }
    }
}

/** Encoge el contenido a saltos de un octavo y funde a negro; al acabar llama a `onDone`. */
@Stable
class ShrinkToMap internal constructor(private val shrink: Animatable<Float, *>, private val fade: Animatable<Float, *>) {
    /** Para el elemento que se encoge. */
    val modifier: Modifier = Modifier.graphicsLayer {
        val s = ceil(shrink.value * 8) / 8
        scaleX = s; scaleY = s
    }

    /** Velo negro del fundido; colócalo encima de todo. */
    @Composable
    fun Veil() {
        if (fade.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black))
    }
}

@Composable
fun rememberShrinkToMap(leaving: Boolean, onDone: () -> Unit): ShrinkToMap {
    val reduced = rememberReducedMotion()
    val shrink = remember { Animatable(1f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        if (!reduced) {
            shrink.animateTo(0f, tween(600, easing = LinearEasing))
            fade.animateTo(1f, tween(400, easing = LinearEasing))
        }
        onDone()
    }
    return remember { ShrinkToMap(shrink, fade) }
}
