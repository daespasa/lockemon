package dev.lockemon.ui.sala

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.RouletteResult
import dev.lockemon.data.RouletteSpin
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.motion.rememberReducedMotion
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

private val sliceColors = listOf(
    Color(0xFFD8A820), Color(0xFF589C50), Color(0xFF5D87A8), Color(0xFFC86448),
    Color(0xFFB88C98), Color(0xFF779962), Color(0xFFA89054), Color(0xFF7880A0),
)

@Composable
fun RouletteDialog(
    spins: List<RouletteSpin>, pokedollars: Int, data: GameData, busy: Boolean,
    lastResult: Pair<String, RouletteResult>?, onSpin: (String) -> Unit, onClose: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(spins.firstOrNull { it.result == null }?.id ?: spins.lastOrNull()?.id) }
    var requested by rememberSaveable { mutableStateOf<String?>(null) }
    val spin = spins.firstOrNull { it.id == selected } ?: spins.firstOrNull { it.result == null } ?: spins.lastOrNull()
    val result = spin?.let { turn -> lastResult?.takeIf { it.first == turn.id }?.second ?: turn.result }
    val options = spin?.options.orEmpty()
    val total = options.sumOf { it.weight }.coerceAtLeast(1)
    val wheel = remember(spin?.id) { Animatable(0f) }
    var animating by remember { mutableStateOf(false) }
    val reduceMotion = rememberReducedMotion()
    LaunchedEffect(spin?.id, result, reduceMotion) {
        val slot = result?.index?.let(options::getOrNull) ?: return@LaunchedEffect
        val before = options.take(result.index).sumOf { it.weight }
        val stop = (360f - 360f * (before + slot.weight / 2f) / total) % 360f
        if (requested == spin?.id && !reduceMotion) {
            animating = true
            try {
                wheel.animateTo(1080f + stop, tween(1250, easing = FastOutSlowInEasing))
            } finally { animating = false }
        } else wheel.snapTo(stop)
    }
    Dialog(onDismissRequest = onClose) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RULETA", style = gbaText())
                Text("$pokedollars ₽", style = gbaText())
                if (spin == null) {
                    Text("Gana una medalla para conseguir una tirada.", style = gbaText())
                } else {
                    val pending = spins.count { it.result == null && lastResult?.first != it.id }
                    val badge = "Medalla ${spin.badge}"
                    Text(when (pending) {
                        0 -> badge
                        1 -> "$badge · 1 pendiente"
                        else -> "$badge · $pending pendientes"
                    }, style = gbaText())
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Canvas(Modifier.padding(top = 8.dp).size(144.dp)) {
                            rotate(wheel.value) {
                                var angle = -90f
                                options.forEachIndexed { index, slot ->
                                    val sweep = 360f * slot.weight / total
                                    drawArc(sliceColors[index % sliceColors.size], angle, sweep, useCenter = true)
                                    angle += sweep
                                }
                            }
                        }
                        PixelArrow(GbaInk, down = true, Modifier.size(16.dp, 12.dp))
                    }
                    if (animating || busy && requested == spin.id) {
                        Text("Girando…", style = gbaText())
                    } else if (result != null) {
                        TextBox(Modifier.fillMaxWidth()) {
                            Column {
                                Text(prizeNames[result.prize] ?: result.prize, style = gbaText())
                                val op = result.op
                                val item = op?.get("item")?.jsonPrimitive?.intOrNull?.let(data::item)?.nameEs
                                val species = op?.get("species")?.jsonPrimitive?.intOrNull?.let(data::species)?.nameEs
                                if (item != null && result.prize in listOf("lose-item", "random-tm")) Text(item, style = gbaText())
                                if (species != null && result.prize == "random-pokemon") Text(species, style = gbaText())
                                if (op != null) Text("Se aplica al volver al juego.", style = gbaText())
                                if (result.emptyBag) Text("La mochila está vacía.", style = gbaText())
                            }
                        }
                    } else {
                        options.forEachIndexed { index, slot ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(12.dp).background(sliceColors[index % sliceColors.size]))
                                Text("${prizeNames[slot.prize] ?: slot.prize} · ${slot.weight}", style = gbaText())
                            }
                        }
                    }
                }
                val next = spins.firstOrNull { it.id != spin?.id && it.result == null }
                MenuWindow(buildList {
                    if (spin != null && result == null && !busy) add(MenuOption("GIRAR LA RULETA", "spin") {
                        selected = spin.id; requested = spin.id; onSpin(spin.id)
                    })
                    if (result != null && next != null && !animating) add(MenuOption("SIGUIENTE TIRADA", "next-spin") {
                        selected = next.id; requested = null
                    })
                    add(MenuOption("CERRAR", "close-roulette", onClose))
                })
            }
        }
    }
}
