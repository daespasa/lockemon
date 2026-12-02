package dev.lockemon.ui.title

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

internal val LogoYellow = Color(0xFFFFCB05)
internal val LogoBlue = Color(0xFF2A75BB)
private val LogoLight = Color(0xFFFFE97A)
private val LogoAmber = Color(0xFFE59A00)
private val LogoDepth = Color(0xFF173F6C)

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

/** Arco del rótulo: las letras de los extremos bajan, como una pancarta. */
private val Arch = listOf(2, 1, 0, 0, 0, 0, 1, 2)

/** Celdas rellenas de «LOCKEMON» en coordenadas del lienzo (x, y, fila dentro de la letra). */
private val Cells: List<Triple<Int, Int, Int>> = buildList {
    var x = 1
    "LOCKEMON".forEachIndexed { i, ch ->
        val rows = Glyphs.getValue(ch)
        rows.forEachIndexed { row, line ->
            line.forEachIndexed { col, c -> if (c == '#') add(Triple(x + col, 1 + Arch[i] + row, row)) }
        }
        x += rows[0].length + 1
    }
}

/** Tamaño del logo en píxeles GBA, para escalarlo a enteros. */
internal const val LogoPixelsWide = 52
internal const val LogoPixelsHigh = 12

private fun PathBuilder.cell(x: Int, y: Int, grow: Int, dx: Int = 0, dy: Int = 0) {
    moveTo((x - grow + dx).toFloat(), (y - grow + dy).toFloat())
    horizontalLineToRelative(1f + 2 * grow); verticalLineToRelative(1f + 2 * grow)
    horizontalLineToRelative(-1f - 2 * grow); close()
}

private fun ImageVector.Builder.layer(color: Color, cells: List<Triple<Int, Int, Int>>, block: PathBuilder.(Triple<Int, Int, Int>) -> Unit) =
    addPath(PathBuilder().apply { cells.forEach { block(it) } }.nodes, fill = SolidColor(color))

/**
 * Logo «LOCKEMON»: relleno amarillo en tres tonos, contorno azul de un píxel compartido entre letras
 * y sombra de profundidad. Lienzo de 52×12 píxeles: dibújalo a un múltiplo entero para que no se suavice.
 */
val LockemonLogo: ImageVector = ImageVector.Builder(
    "LockemonLogo", LogoPixelsWide.dp, LogoPixelsHigh.dp, LogoPixelsWide.toFloat(), LogoPixelsHigh.toFloat(),
).apply {
    layer(LogoDepth, Cells) { (x, y) -> cell(x, y, 1, 1, 1) }
    layer(LogoBlue, Cells) { (x, y) -> cell(x, y, 1) }
    layer(LogoYellow, Cells.filter { it.third in 1..4 }) { (x, y) -> cell(x, y, 0) }
    layer(LogoLight, Cells.filter { it.third == 0 }) { (x, y) -> cell(x, y, 0) }
    layer(LogoAmber, Cells.filter { it.third >= 5 }) { (x, y) -> cell(x, y, 0) }
}.build()
