package dev.lockemon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object Ink {
    val paper = Color(0xFFF2F4EE)
    val surface = Color.White
    val ink = Color(0xFF2F2A22)
    val inkSoft = Color(0xFF5E594E)
    val route = Color(0xFF3E7A34)
    val alert = Color(0xFFD2503C)
    val marker = Color(0xFFF6E27A)
    val note = Color(0xFFFFF4A8)
    val mapGrass = Color(0xFFE3EDD6)
    val mapField = Color(0xFFC9DEB4)
    val mapWater = Color(0xFFB8D6EC)
    val trail = Color(0xFF8A7A5A)
    val diario = Color(0xFFCFE6BE)
    val partida = Color(0xFFC6DAF4)
    val premios = Color(0xFFF8E89A)
    val torneos = Color(0xFFF4C2B6)
    val admin = Color(0xFFE0DCD0)
    val divider = Color(0xFFCFD8C2)
    val switchOn = Color(0xFF9BD08E)
}

private val palette = lightColorScheme(
    primary = Ink.route, onPrimary = Ink.surface,
    primaryContainer = Ink.diario, onPrimaryContainer = Ink.ink,
    secondary = Ink.inkSoft, onSecondary = Ink.surface,
    secondaryContainer = Ink.mapGrass, onSecondaryContainer = Ink.ink,
    tertiary = Ink.trail, onTertiary = Ink.surface,
    tertiaryContainer = Ink.note, onTertiaryContainer = Ink.ink,
    background = Ink.paper, onBackground = Ink.ink,
    surface = Ink.surface, onSurface = Ink.ink,
    surfaceVariant = Ink.paper, onSurfaceVariant = Ink.inkSoft,
    surfaceTint = Ink.surface, outline = Ink.ink, outlineVariant = Ink.divider,
    error = Ink.alert, onError = Ink.surface,
)

private val shapes = Shapes(medium = RoundedCornerShape(12.dp))

@Composable
fun LockemonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = palette, typography = LockemonTypography, shapes = shapes, content = content)
}
