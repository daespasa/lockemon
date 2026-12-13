package dev.lockemon.ui.gba

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalDensity
import dev.lockemon.R
import dev.lockemon.data.LocalGameOptions
import kotlin.math.roundToInt

internal val GbaInk = Color(0xFF383838)
internal val GbaShadow = Color(0xFFB8B8C0)

/** Fondo de las pantallas de menú (Mis salas, OPCIONES). */
internal val GbaMenuSky = Color(0xFF58A8B8)

/** Fuente de diálogo de Esmeralda (reconstrucción de pizzacatz); cubre á é í ó ú ñ ¿ ¡ ü y mayúsculas. */
val EmeraldFont = FontFamily(Font(R.font.emerald_pixel_vector))

/** Texto de juego. Con 24 sp cada píxel de la fuente (16 px por em) mide 1,5 dp. */
val GbaText = TextStyle(
    fontFamily = EmeraldFont, fontSize = 24.sp, lineHeight = 36.sp,
    color = GbaInk, shadow = Shadow(GbaShadow, Offset(2f, 2f), 0f),
)

/** `GbaText` con la sombra de 1,5 dp (un píxel de la fuente) en px de esta pantalla. */
@Composable
internal fun gbaText(): TextStyle {
    val d = LocalDensity.current.density
    val options = LocalGameOptions.current
    return remember(d, options.plainText, options.largeText, options.contrast) {
        val scale = if (options.largeText) 1.25f else 1f
        val plain = options.plainText
        GbaText.copy(
            fontFamily = if (plain) FontFamily.SansSerif else EmeraldFont,
            fontSize = (if (plain) 17.sp else 24.sp) * scale,
            lineHeight = (if (plain) 25.sp else 36.sp) * scale,
            color = if (options.contrast) Color.Black else GbaInk,
            shadow = if (plain || options.contrast) null else Shadow(GbaShadow, Offset(1.5f * d, 1.5f * d), 0f),
        )
    }
}

/**
 * Texto del diálogo: un escalón de píxel entero por encima de [gbaText] (cada píxel de la fuente
 * ocupa px enteros de pantalla), escalado por el tamaño de fuente del sistema. Sombra de un píxel.
 */
@Composable
internal fun dialogText(): TextStyle {
    val options = LocalGameOptions.current
    if (options.plainText || options.largeText || options.contrast) return gbaText()
    val density = LocalDensity.current
    return remember(density) {
        val px = (((1.5f * density.density).roundToInt() + 1) * density.fontScale).roundToInt().coerceAtLeast(1)
        with(density) {
            GbaText.copy(fontSize = (16f * px).toSp(), lineHeight = (24f * px).toSp(),
                shadow = Shadow(GbaShadow, Offset(px.toFloat(), px.toFloat()), 0f))
        }
    }
}
