package dev.lockemon.ui.title

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/** Amarillo rotulador de la marca (BRAND.md); también lo usa la consola del emulador. */
internal val LogoYellow = Color(0xFFF6E27A)
private val LogoPaper = Color(0xFFF2F4EE)
private val LogoInk = Color(0xFF2F2A22)

/** Letras propias de 7 filas con trazo de 2 píxeles; no calcan ningún logo existente. */
private val Glyphs = mapOf(
    'L' to listOf("##...", "##...", "##...", "##...", "##...", "#####", "#####"),
    'O' to listOf(".###.", "##.##", "##.##", "##.##", "##.##", "##.##", ".###."),
    'C' to listOf(".###.", "##.##", "##...", "##...", "##...", "##.##", ".###."),
    'K' to listOf("##.##", "##.##", "####.", "###..", "####.", "##.##", "##.##"),
    'E' to listOf("#####", "##...", "##...", "####.", "##...", "##...", "#####"),
    'M' to listOf("##...##", "###.###", "#######", "##.#.##", "##...##", "##...##", "##...##"),
    'N' to listOf("##..##", "###.##", "######", "##.###", "##..##", "##..##", "##..##"),
)

/** Celdas rellenas de «LOCKEMON» en coordenadas del lienzo (x, y). */
private val Cells: List<Pair<Int, Int>> = buildList {
    var x = 1
    "LOCKEMON".forEach { ch ->
        val rows = Glyphs.getValue(ch)
        rows.forEachIndexed { row, line ->
            line.forEachIndexed { col, c -> if (c == '#') add(x + col to 1 + row) }
        }
        x += rows[0].length + 1
    }
}

/** Tamaño del logo en píxeles GBA, para escalarlo a enteros. */
internal const val LogoPixelsWide = 52
internal const val LogoPixelsHigh = 10

private fun PathBuilder.cell(x: Int, y: Int, grow: Int, dx: Int = 0, dy: Int = 0) {
    moveTo((x - grow + dx).toFloat(), (y - grow + dy).toFloat())
    horizontalLineToRelative(1f + 2 * grow); verticalLineToRelative(1f + 2 * grow)
    horizontalLineToRelative(-1f - 2 * grow); close()
}

private fun ImageVector.Builder.layer(color: Color, block: PathBuilder.(Pair<Int, Int>) -> Unit) =
    addPath(PathBuilder().apply { Cells.forEach { block(it) } }.nodes, fill = SolidColor(color))

/**
 * Logo «LOCKEMON» de la marca: letras en papel con sombra dura de tinta desplazada un píxel. Sin
 * contorno: con un píxel entre letras, el contorno rellena los huecos y el rótulo se vuelve un bloque.
 * Lienzo de 52×10 píxeles: dibújalo a un múltiplo entero para que no se suavice.
 */
val LockemonLogo: ImageVector = ImageVector.Builder(
    "LockemonLogo", LogoPixelsWide.dp, LogoPixelsHigh.dp, LogoPixelsWide.toFloat(), LogoPixelsHigh.toFloat(),
).apply {
    layer(LogoInk) { (x, y) -> cell(x, y, 0, 1, 1) }
    layer(LogoPaper) { (x, y) -> cell(x, y, 0) }
}.build()
