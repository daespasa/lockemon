package dev.lockemon.ui.diario

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.lockemon.data.MemberView
import dev.lockemon.ui.theme.*

private val gyms = listOf("Roca", "Lucha", "Eléctrico", "Fuego", "Normal", "Volador", "Psíquico", "Agua")
private val points = listOf(40 to 350, 150 to 316, 290 to 290, 250 to 214, 110 to 196, 66 to 122, 196 to 92, 306 to 49)

@Composable
fun ProgressMap(members: List<MemberView>, onPlayer: (MemberView) -> Unit) {
    val mine = members.firstOrNull { it.isMe }?.badges ?: 0
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().height(400.dp).clip(shape).background(Ink.mapGrass).border(2.dp, Ink.ink, shape)) {
        Canvas(Modifier.matchParentSize()) {
            fun x(v: Int) = size.width * v / 354
            fun y(v: Int) = size.height * v / 388
            val meadow = Path().apply {
                moveTo(0f, y(250)); cubicTo(x(60), y(240), x(120), y(306), x(170), y(290))
                cubicTo(x(225), y(288), x(300), y(340), size.width, y(320))
                lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            drawPath(meadow, Ink.mapField)
            val water = Path().apply {
                moveTo(x(210), 0f); cubicTo(x(230), y(60), x(330), y(60), size.width, y(90))
                lineTo(size.width, 0f); close()
            }
            drawPath(water, Ink.mapWater)
            val path = Path().apply {
                points.forEachIndexed { index, (px, py) ->
                    if (index == 0) moveTo(x(px), y(py)) else lineTo(x(px), y(py))
                }
            }
            drawPath(path, Ink.surface, style = Stroke(12.dp.toPx()))
            drawPath(path, Ink.trail, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))))
        }
        gyms.forEachIndexed { i, type ->
            val (px, py) = points[i]
            val x = maxWidth * (px / 354f)
            val y = maxHeight * (py / 388f)
            Box(Modifier.offset(x - 18.dp, y - 18.dp)) {
                MedalBadge(i, got = i < mine)
                if (i < mine) Icon(PixelIcons.check, null, Modifier.align(Alignment.TopEnd).size(14.dp)
                    .background(Ink.route, RoundedCornerShape(4.dp)), tint = Ink.surface)
            }
            val labelX = if (px >= 235) x - 86.dp else x + 20.dp
            Text("${i + 1} $type", Modifier.offset(labelX, y - 8.dp)
                .background(Ink.surface, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
                color = Ink.ink, style = MaterialTheme.typography.labelSmall)
        }
        members.groupBy { (it.badges - 1).coerceIn(0, 7) }.forEach { (gym, group) ->
            val (px, py) = points[gym]
            val width = (44.dp * group.size).coerceAtMost(maxWidth - 8.dp)
            val x = (maxWidth * (px / 354f) - 22.dp).coerceIn(4.dp, maxWidth - width - 4.dp)
            val y = (maxHeight * (py / 388f) - 70.dp).coerceAtLeast(0.dp)
            Row(Modifier.offset(x, y).width(width).horizontalScroll(rememberScrollState())) {
                group.forEach { member ->
                    val color = runCatching { Color(android.graphics.Color.parseColor(member.color)) }.getOrDefault(Ink.route)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (member.isMe) Text("Tú", color = Ink.surface, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.background(Ink.ink, RoundedCornerShape(4.dp)).padding(horizontal = 4.dp))
                        else Spacer(Modifier.height(15.dp))
                        PlayerPin(member.name.firstOrNull() ?: '?', color, member.isMe,
                            Modifier.clickable(onClickLabel = "Ver partida de ${member.name}", role = Role.Button) { onPlayer(member) }
                                .clearAndSetSemantics { contentDescription = "${member.name}, ${member.badges} medallas" })
                    }
                }
            }
        }
    }
}
