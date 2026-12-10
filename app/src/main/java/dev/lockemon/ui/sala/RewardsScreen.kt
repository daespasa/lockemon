package dev.lockemon.ui.sala

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.motion.rememberReducedMotion
import dev.lockemon.ui.theme.ItemSprite
import dev.lockemon.ui.theme.PixelIcons
import dev.lockemon.ui.theme.PokemonSprite
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CaseInk = Color(0xFF20344A)
private val CaseBlue = Color(0xFF335D76)
private val Light = Color(0xFFF9E5A3)
private val Silver = Color(0xFFB5D9D3)
private val Colors = listOf(
    Color(0xFFF3C960), Color(0xFF83C395), Color(0xFFF39C8B), Color(0xFF82C9DB),
    Color(0xFFCF92A6), Color(0xFFC9BD81), Color(0xFFAAC3D8), Color(0xFF8CACC9),
)

@Composable
internal fun RewardsScreen(state: RoomState, data: GameData, busy: Boolean,
                           lastResult: Pair<String, RouletteResult>?, onSpin: (String) -> Unit,
                           loadEconomy: suspend () -> EconomyStatus, refresh: Int, economyResult: EconomyResult?,
                           onClaim: (String, String, String) -> Unit) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val mine = state.members.firstOrNull { it.isMe }
    val turns = state.roulette
    var selected by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var requested by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var showOdds by rememberSaveable(state.room.id) { mutableStateOf(false) }
    var showHistory by rememberSaveable(state.room.id) { mutableStateOf(false) }
    var page by rememberSaveable(state.room.id) { mutableStateOf("wheel") }
    var economyStatus by remember(state.room.id) { mutableStateOf<EconomyStatus?>(null) }
    var economyFailed by remember(state.room.id) { mutableStateOf(false) }
    var retryEconomy by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.room.id, page, refresh, retryEconomy) {
        if (page == "wheel") return@LaunchedEffect
        economyFailed = false
        try {
            do {
                val latest = loadEconomy()
                economyStatus = latest
                val rotation = latest.shopRotation
                if (page != "shop" || rotation == null) break
                kotlinx.coroutines.delay(rotation.endsInMs.coerceAtLeast(1))
                economyStatus = latest.copy(shopRotation = null)
            } while (true)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            economyFailed = true
        }
    }
    fun resolved(turn: RouletteSpin) = lastResult?.takeIf { it.first == turn.id }?.second ?: turn.result
    val pending = turns.filter { resolved(it) == null }
    val completed = turns.filter { resolved(it) != null }.asReversed()
    val turn = turns.firstOrNull { it.id == selected } ?: pending.firstOrNull() ?: completed.firstOrNull()
    val result = turn?.let(::resolved)
    val wheelEnabled = !state.room.finished && (state.room.rules?.afterBadge ?: "roulette") == "roulette"
    val canShowWheel = wheelEnabled || turn != null
    val savedRules = state.room.rules
    val preset = RulesPreset.entries.find { it.id == savedRules?.preset } ?: RulesPreset.CLASICO
    val slots = turn?.options ?: savedRules?.roulette?.takeIf { it.isNotEmpty() } ?: preset.slots()
    var from = 0f
    val total = slots.sumOf { it.weight }.coerceAtLeast(1)
    val slices = slots.filter { it.weight > 0 }.mapIndexed { index, slot ->
        val sweep = 360f * slot.weight / total
        WheelSlice(slot, from, sweep, Colors[index % Colors.size]).also { from += sweep }
    }
    val rotation = remember(turn?.id) { Animatable(0f) }
    var animating by remember { mutableStateOf(false) }
    val reduceMotion = rememberReducedMotion()
    LaunchedEffect(turn?.id, result, reduceMotion) {
        val slice = result?.index?.let(slices::getOrNull) ?: return@LaunchedEffect
        val stop = (360f - slice.midpoint) % 360f
        if (requested == turn?.id && !reduceMotion) {
            animating = true
            try {
                rotation.animateTo(1440f + stop, tween(1750, easing = FastOutSlowInEasing))
            } finally { animating = false }
        } else rotation.snapTo(stop)
    }

    LazyColumn(Modifier.fillMaxSize().testTag("rewards-screen"), state = listState, contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item("wallet") {
            Row(Modifier.fillMaxWidth().background(Color(0xFFFAEDC0)).border(2.dp, GbaInk).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ItemSprite("coin-case", 32)
                Text("${mine?.pokedollars ?: 0} ₽", style = gbaText(), modifier = Modifier.weight(1f))
                if (pending.isNotEmpty()) Text(if (pending.size == 1) "1 tirada disponible" else "${pending.size} tiradas disponibles",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
        item("reward-sections") {
            val pages = listOf("wheel" to "RULETA", "shop" to "TIENDA", "objectives" to "RETOS", "games" to "JUEGOS")
            SmallTabs(
                labels = pages.map { it.second },
                selected = pages.indexOfFirst { it.first == page },
                color = CaseBlue,
                tag = { pages[it].first },
                fillWidth = true,
            ) { index -> page = pages[index].first }
        }
        if (page != "wheel") {
            item("economy") {
                EconomyPanel(state, data, page, economyStatus, economyResult, economyFailed, busy,
                    onRetry = { retryEconomy++ }, onClaim = onClaim)
            }
        }
        if (page == "wheel" && canShowWheel) {
            item("wheel") {
                Column(Modifier.fillMaxWidth().background(CaseBlue).border(3.dp, CaseInk).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().background(CaseInk).padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("RULETA DE MEDALLAS", style = gbaText().copy(color = Light))
                        ItemSprite("coin-case", 24)
                    }
                    PrizeWheel(slices, { rotation.value }, animating)
                    when {
                        animating || busy && requested == turn?.id && requested != null ->
                            Text("Girando…", style = gbaText().copy(color = Light))
                        result != null -> PrizeResult(turn?.badge, result, data)
                        turn != null -> Text("Medalla ${turn.badge} · Tirada disponible", style = gbaText().copy(color = Light))
                        else -> Text("Gana una medalla para girar.", style = gbaText().copy(color = Light))
                    }
                    val next = pending.firstOrNull { it.id != turn?.id }
                    if (!busy && turn != null && result == null) {
                        RoomAction("GIRAR LA RULETA", "menu-spin", {
                            selected = turn.id
                            requested = turn.id
                            onSpin(turn.id)
                        }, Modifier.fillMaxWidth(), tone = Light)
                    }
                    if (!animating && result != null && next != null) {
                        RoomAction("SIGUIENTE TIRADA", "menu-next-spin", {
                            selected = next.id
                            requested = null
                        }, Modifier.fillMaxWidth(), tone = Light)
                    }
                }
            }
            item("odds") {
                RoomAction(if (showOdds) "OCULTAR PREMIOS Y PROBABILIDADES" else "PREMIOS Y PROBABILIDADES",
                    "rewards-odds", { showOdds = !showOdds }, Modifier.fillMaxWidth(),
                    icon = { PixelArrow(GbaInk, showOdds, Modifier.size(10.dp, 12.dp)) })
                if (showOdds) TabCard("CASILLAS", Section.PREMIOS.color, Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    slices.forEach { slice ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(slice.color).border(1.dp, GbaInk))
                            PrizeIcon(slice.slot.prize, 28)
                            Text(prizeNames[slice.slot.prize] ?: slice.slot.prize, style = gbaText(), modifier = Modifier.weight(1f))
                            Text(String.format(Locale.forLanguageTag("es-ES"), "%.1f%%", slice.sweep / 3.6f), style = gbaText())
                        }
                    }
                }
            }
        } else if (page == "wheel") item("wheel-unavailable") {
            TextBox(Modifier.fillMaxWidth()) {
                Text(when {
                    state.room.finished -> "El locke ha terminado."
                    savedRules?.afterBadge == "egg" -> "El reglamento concede un huevo al ganar una medalla."
                    else -> "El reglamento tiene desactivada la ruleta."
                }, style = gbaText())
            }
        }
        item("pending-title") {
            Text("PENDIENTES EN LA PARTIDA", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp))
            if (state.pendingRewards.isEmpty()) TextBox(Modifier.fillMaxWidth()) {
                Text("No hay ediciones pendientes.", style = gbaText())
            } else Text("Se aplican al volver a entrar al juego.", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp))
        }
        items(state.pendingRewards, key = { "edit-${it.id}" }) { record ->
            RewardRow(record, data)
        }
        if (page == "wheel" && completed.isNotEmpty()) {
            item("history") {
                RoomAction("HISTORIAL DE TIRADAS · ${completed.size}", "rewards-history", { showHistory = !showHistory },
                    Modifier.fillMaxWidth(), icon = { PixelArrow(GbaInk, showHistory, Modifier.size(10.dp, 12.dp)) })
            }
            if (showHistory) items(completed, key = { "spin-${it.id}" }) { entry ->
                val prize = resolved(entry)?.prize.orEmpty()
                RoomAction("MEDALLA ${entry.badge} · ${prizeNames[prize] ?: prize}", "history-${entry.id}", {
                    selected = entry.id
                    requested = null
                    scope.launch { listState.animateScrollToItem(2) }
                }, Modifier.fillMaxWidth(), icon = { PrizeIcon(prize, 26) })
            }
        }
    }
}

private data class WheelSlice(val slot: RouletteSlot, val start: Float, val sweep: Float, val color: Color) {
    val midpoint = start + sweep / 2f
}

@Composable
private fun PrizeWheel(slices: List<WheelSlice>, rotation: () -> Float, animating: Boolean) {
    BoxWithConstraints(Modifier.widthIn(max = 248.dp).fillMaxWidth().aspectRatio(1f).testTag("prize-wheel"),
        contentAlignment = Alignment.Center) {
        val diameter = maxWidth
        Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension / 2
            val radius = r * 0.81f
            val top = Offset(center.x - radius, center.y - radius)
            val bounds = Size(radius * 2f, radius * 2f)
            drawCircle(CaseInk, r * 0.97f)
            drawCircle(Silver, r * 0.92f, style = Stroke(width = r * 0.024f))
            repeat(24) { i ->
                val a = i * Math.PI / 12
                val point = center + Offset((cos(a) * r * 0.88f).toFloat(), (sin(a) * r * 0.88f).toFloat())
                val lit = !animating || (i + rotation().toInt() / 15) % 3 == 0
                val dot = r * 0.04f
                drawRect(if (lit) Light else CaseBlue, point - Offset(dot / 2, dot / 2), Size(dot, dot))
            }
            rotate(rotation()) {
                slices.forEach { slice ->
                    drawArc(slice.color, slice.start - 90, slice.sweep, true, topLeft = top, size = bounds)
                    drawArc(CaseInk, slice.start - 90, slice.sweep, true, topLeft = top, size = bounds,
                        style = Stroke(width = r * 0.018f))
                }
            }
            drawCircle(CaseInk, r * 0.25f)
            drawCircle(Light, r * 0.21f)
        }
        slices.forEach { slice ->
            val size = if (slice.sweep < 22f) 16 else 28
            Box(Modifier.offset {
                val angle = (slice.midpoint + rotation() - 90) * Math.PI / 180
                val radius = diameter.toPx() * 0.3f
                IntOffset((cos(angle) * radius).roundToInt(), (sin(angle) * radius).roundToInt())
            }) { PrizeIcon(slice.slot.prize, size) }
        }
        ItemSprite("poke-ball", 36)
        PixelArrow(Light, down = true, Modifier.align(Alignment.TopCenter).size(20.dp, 17.dp))
    }
}

@Composable
private fun PrizeResult(badge: Int?, result: RouletteResult, data: GameData) {
    TextBox(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrizeIcon(result.prize, 38)
            Column {
                badge?.let { Text("MEDALLA $it", style = MaterialTheme.typography.bodyMedium) }
                Text(prizeNames[result.prize] ?: result.prize, style = gbaText())
                val op = result.op
                if (op != null) {
                    val item = op["item"]?.jsonPrimitive?.intOrNull?.let(data::item)?.nameEs
                    val species = op["species"]?.jsonPrimitive?.intOrNull?.let(data::species)?.nameEs
                    if (item != null && result.prize in listOf("lose-item", "random-tm")) Text(item, style = gbaText())
                    if (species != null && result.prize == "random-pokemon") Text(species, style = gbaText())
                    Text("Pendiente al volver al juego.", style = MaterialTheme.typography.bodyMedium)
                }
                if (result.emptyBag) Text("La mochila está vacía.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PrizeIcon(prize: String, diameter: Int) {
    val sprite = when (prize) {
        "rare-candy" -> "rare-candy"
        "revive" -> "revive"
        "coins-300" -> "coin-case"
        "lose-item" -> "potion"
        "random-pokemon" -> "poke-ball"
        "random-tm" -> "tm-case"
        else -> null
    }
    if (sprite != null) ItemSprite(sprite, diameter)
    else Icon(if (prize == "mystery-egg") PixelIcons.egg else PixelIcons.minus, null,
        Modifier.size(diameter.dp), tint = CaseInk)
}

@Composable
private fun RewardRow(record: RewardRecord, data: GameData) {
    val op = record.op
    val type = op?.get("op")?.jsonPrimitive?.contentOrNull
    val item = op?.get("item")?.jsonPrimitive?.intOrNull?.let(data::item)
    val species = op?.get("species")?.jsonPrimitive?.intOrNull?.let(data::species)
    val qty = op?.get("qty")?.jsonPrimitive?.intOrNull ?: 1
    val title = when (type) {
        "remove_item" -> "Retirar ${item?.nameEs ?: "objeto"} ×$qty"
        "give_item" -> "${item?.nameEs ?: "Objeto"} ×$qty"
        "give_egg" -> "Huevo de ${species?.nameEs ?: "Pokémon"}"
        "give_pokemon" -> species?.nameEs ?: "Pokémon"
        else -> "Edición pendiente"
    }
    Row(Modifier.fillMaxWidth().background(Color.White).border(2.dp, GbaInk).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            type == "give_egg" -> PrizeIcon("mystery-egg", 32)
            item?.sprite?.isNotBlank() == true -> ItemSprite(item.sprite, 32)
            species != null -> PokemonSprite(species.nationalId, sizeDp = 32)
            else -> Icon(PixelIcons.bag, null, Modifier.size(24.dp), tint = GbaInk)
        }
        Column {
            Text(title, style = gbaText())
            val source = when (record.source) {
                "roulette" -> "Ruleta"
                "admin" -> "Admin"
                "badge" -> "Medalla"
                "shop" -> "Tienda"
                "shop_offer" -> "Oferta del día"
                "gacha" -> "Gachapón"
                "mission" -> "Misión"
                "daily" -> "Reto diario"
                "scratch" -> "Rasca y gana"
                else -> null
            }
            source?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
