package dev.lockemon.ui.gba

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.theme.Pixelify

internal val GbaInk = Color(0xFF383838)
internal val GbaShadow = Color(0xFFB8B8C0)

/**
 * Texto de juego. Pixelify Sans: no hay una fuente de estilo Gen 3 con licencia redistribuible
 * (las reconstrucciones de la fuente de Esmeralda no tienen licencia para el arte de los glifos).
 */
val GbaText = TextStyle(
    fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp,
    color = GbaInk, shadow = Shadow(GbaShadow, Offset(2f, 2f), 0f),
)

/** «Quitar animaciones» del sistema: sin transiciones ni texto letra a letra. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
