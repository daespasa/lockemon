package dev.lockemon.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.gba.EmeraldFont

private fun style(size: Int, line: Int) = TextStyle(fontFamily = EmeraldFont, fontSize = size.sp, lineHeight = line.sp)

/** Una sola letra, la del juego, en toda la app. */
internal val LockemonTypography = Typography(
    displayLarge = style(26, 34), displayMedium = style(24, 32), displaySmall = style(22, 30),
    headlineLarge = style(26, 34), headlineMedium = style(22, 30), headlineSmall = style(22, 30),
    titleLarge = style(22, 30), titleMedium = style(22, 30), titleSmall = style(18, 26),
    bodyLarge = style(18, 26), bodyMedium = style(18, 26), bodySmall = style(16, 22),
    labelLarge = style(18, 26), labelMedium = style(16, 22), labelSmall = style(16, 22),
)
