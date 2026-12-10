package dev.lockemon.ui.gba

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.motion.rememberReducedMotion
import kotlinx.coroutines.delay

/** Campo de texto del sistema «Ventanas Esmeralda». */
@Composable
fun GbaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    contentDescription: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle? = null,
) {
    val style = textStyle ?: gbaText()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = style,
        cursorBrush = SolidColor(GbaInk),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        modifier = modifier
            .heightIn(min = 44.dp)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        decorationBox = { innerTextField ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .background(Color.White)
                    .border(2.dp, GbaInk)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty() && placeholder != null) {
                    Text(placeholder, style = style.copy(color = GbaInk.copy(alpha = 0.65f)))
                }
                innerTextField()
            }
        },
    )
}

/** Separador horizontal pixel art de 2 dp. */
@Composable
fun GbaDivider(modifier: Modifier = Modifier, color: Color = GbaShadow) {
    Box(modifier.fillMaxWidth().height(2.dp).background(color))
}

/** Barra de progreso indeterminada en bloques GBA; estática con movimiento reducido. */
@Composable
fun GbaLoadingBar(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        while (true) {
            delay(150L)
            step = (step + 1) % 12
        }
    }
    Canvas(
        modifier.fillMaxWidth().height(10.dp)
            .background(Color(0xFF182030))
            .border(2.dp, GbaInk)
            .semantics { contentDescription = "Cargando" },
    ) {
        val segments = 12
        val gap = 2.dp.toPx()
        val inset = 2.dp.toPx()
        val usableW = (size.width - inset * 2 - gap * (segments - 1)).coerceAtLeast(1f)
        val segW = usableW / segments
        val segH = (size.height - inset * 2).coerceAtLeast(1f)
        repeat(segments) { i ->
            val lit = if (reduced) i in 4..7 else ((i - step).mod(segments)) < 4
            drawRect(
                color = if (lit) Color(0xFF58C8B0) else Color(0xFF304058),
                topLeft = Offset(inset + i * (segW + gap), inset),
                size = Size(segW, segH),
            )
        }
    }
}

/** Tres puntos pixel art de espera; estáticos con movimiento reducido. */
@Composable
fun GbaLoadingDots(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    var active by remember { mutableIntStateOf(0) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        while (true) {
            delay(220L)
            active = (active + 1) % 3
        }
    }
    Row(
        modifier.heightIn(min = 24.dp).semantics { contentDescription = "Cargando" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { i ->
            val lit = !reduced && i == active
            Box(
                Modifier
                    .offset(y = if (lit) (-4).dp else 0.dp)
                    .size(12.dp)
                    .background(if (lit || (reduced && i == 1)) Color(0xFFF8D030) else Color.White)
                    .border(2.dp, GbaInk),
            )
        }
    }
}
