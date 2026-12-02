package dev.lockemon.ui.gba

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalDensity
import dev.lockemon.R

internal val GbaInk = Color(0xFF383838)
internal val GbaShadow = Color(0xFFB8B8C0)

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
    return remember(d) { GbaText.copy(shadow = Shadow(GbaShadow, Offset(1.5f * d, 1.5f * d), 0f)) }
}

/** «Quitar animaciones» del sistema: sin transiciones ni texto letra a letra. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
