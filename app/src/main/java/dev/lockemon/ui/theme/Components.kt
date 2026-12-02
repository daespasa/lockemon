package dev.lockemon.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor


@Composable
fun PlayerPin(initial: Char, color: Color, isMe: Boolean, modifier: Modifier = Modifier) {
    val drop = RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 50, bottomStartPercent = 12)
    val description = if (isMe) "Tu posición, $initial" else "Jugador $initial"
    Box(modifier.size(44.dp).semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center) {
        val pin = Modifier.size(if (isMe) 36.dp else 32.dp).rotate(-45f)
        Box(if (isMe) pin.border(2.dp, Ink.ink, drop).padding(2.dp).border(2.dp, Ink.surface, drop).padding(2.dp)
                .background(color, drop)
            else pin.background(color, drop).border(2.dp, Ink.ink, drop))
        Text(initial.toString(), color = Ink.surface, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp)
    }
}

// Matrices de las ocho insignias del prototipo Diario, en el orden de los gimnasios.
private val medals = listOf(
    Color(0xFF7C849C) to listOf("...##...", "..####..", ".######.", "########", "########", ".######.", "..####..", "...##..."),
    Color(0xFF2F78D0) to listOf("...##...", "...##...", "..####..", ".######.", "########", "########", ".######.", "..####.."),
    Color(0xFFC89A10) to listOf("....###.", "...###..", "..###...", ".######.", "...###..", "..###...", ".###....", ".##....."),
    Color(0xFFD85A24) to listOf("...#....", "..##..#.", "..###.#.", ".#####..", ".######.", "########", "########", ".######."),
    Color(0xFF8A6236) to listOf("########", "########", "##.##.##", "########", ".######.", ".######.", "..####..", "...##..."),
    Color(0xFF3A9CC8) to listOf("#......#", "##....##", "###..###", "########", ".######.", "..####..", "..####..", "...##..."),
    Color(0xFF9450C8) to listOf("..####..", ".######.", "###..###", "##....##", "##....##", "###..###", ".######.", "..####.."),
    Color(0xFFC83C6C) to listOf("#..##..#", "#..##..#", "##.##.##", "########", "########", ".######.", ".######.", "########"),
)

@Composable
fun MedalBadge(index: Int, got: Boolean, modifier: Modifier = Modifier) {
    val (color, bitmap) = medals.getOrNull(index) ?: return
    val description = "Medalla ${index + 1} " + if (got) "conseguida" else "pendiente"
    Canvas(modifier.size(36.dp).semantics { contentDescription = description }) {
        val stroke = 2.dp.toPx()
        val radius = size.minDimension / 2f - stroke / 2f
        if (got) drawCircle(Ink.surface, radius)
        drawCircle(if (got) color else Ink.inkSoft, radius, style = Stroke(
            width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2, stroke * 1.5f)),
        ))
        val pixel = floor(size.minDimension * 0.60f / 8f).coerceAtLeast(1f)
        val left = floor(center.x - 4f * pixel)
        val top = floor(center.y - 4f * pixel)
        val fill = if (got) color else Ink.ink.copy(alpha = 0.18f)
        bitmap.forEachIndexed { y, row ->
            row.forEachIndexed { x, cell ->
                if (cell == '#') drawRect(fill, Offset(left + x * pixel, top + y * pixel), Size(pixel, pixel))
            }
        }
    }
}
