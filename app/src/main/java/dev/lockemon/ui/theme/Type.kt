package dev.lockemon.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.lockemon.R

val Pixelify = FontFamily(Font(R.font.pixelify_sans_bold, FontWeight.Bold))
val Lexend = FontFamily(
    Font(R.font.lexend_regular, FontWeight.Normal),
    Font(R.font.lexend_semibold, FontWeight.SemiBold),
)

private fun display(size: Int, line: Int) = TextStyle(
    fontFamily = Pixelify, fontWeight = FontWeight.Bold, fontSize = size.sp,
    lineHeight = line.sp, fontFeatureSettings = "tnum",
)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Lexend, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
)

internal val DiaryTypography = Typography(
    displayLarge = display(30, 36), displayMedium = display(26, 32), displaySmall = display(22, 27),
    headlineLarge = display(30, 36), headlineMedium = display(22, 27), headlineSmall = display(19, 24),
    titleLarge = display(22, 27), titleMedium = display(19, 24), titleSmall = display(18, 22),
    bodyLarge = text(15, 21), bodyMedium = text(15, 21), bodySmall = text(13, 18),
    labelLarge = text(15, 21, FontWeight.SemiBold), labelMedium = text(13, 18, FontWeight.SemiBold),
    labelSmall = text(11, 15, FontWeight.SemiBold),
)
