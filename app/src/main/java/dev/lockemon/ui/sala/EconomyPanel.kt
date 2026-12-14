package dev.lockemon.ui.sala

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.lockemon.data.EconomyResult
import dev.lockemon.data.EconomyStatus
import dev.lockemon.data.RoomState
import dev.lockemon.data.Rules
import dev.lockemon.data.ShopEntry
import dev.lockemon.data.ShopRotation
import dev.lockemon.gen3.GameData
import dev.lockemon.data.finished
import dev.lockemon.ui.gba.GbaInk
import dev.lockemon.ui.gba.RoomAction
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.TabCard
import dev.lockemon.ui.gba.TextBox
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.theme.ItemSprite
import java.util.UUID
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
internal fun EconomyPanel(
    state: RoomState,
    data: GameData,
    page: String,
    status: EconomyStatus?,
    result: EconomyResult?,
    failed: Boolean,
    busy: Boolean,
    onRetry: () -> Unit,
    onClaim: (String, String, String) -> Unit,
) {
    if (failed || status == null) {
        TextBox(Modifier.fillMaxWidth()) {
            Text(if (failed) "No se pudieron cargar las actividades." else "Cargando actividades…", style = gbaText())
        }
        if (failed) RoomAction("VOLVER A INTENTAR", "economy-retry", onRetry, Modifier.fillMaxWidth())
        return
    }

    val rules = state.room.rules ?: Rules()
    val mine = state.members.firstOrNull { it.isMe }
    val canPlay = mine != null && !mine.eliminated && !state.room.finished
    if (!canPlay) Text("Tu participación en el locke ha terminado.", style = gbaText())
    val allow = canPlay && !busy
    val balance = mine?.pokedollars ?: 0

    result?.takeIf {
        when (page) {
            "shop" -> it.action == "shop" || it.action == "shop_offer"
            "objectives" -> it.action == "mission" || it.action == "daily"
            else -> it.action == "scratch" || it.action == "gacha"
        }
    }?.let {
        val message = when (it.action) {
            "shop", "shop_offer" -> "Compra hecha. Se aplica al volver al juego."
            "gacha" -> "¡Un huevo! Se enviará a tus cajas al volver al juego."
            else -> if (it.coins > 0) "Has ganado ${it.coins} ₽." else "Esta vez no ha tocado premio."
        }
        TextBox(Modifier.fillMaxWidth()) { Text(message, style = gbaText()) }
    }
    when (page) {
        "shop" -> {
            if (rules.shop.open) status.shopRotation?.let { rotation ->
                ShopOffers(rotation, data, balance, allow, result, onClaim)
            }
            ShopPanel(rules.shop.items, balance, rules.shop.open, allow, result, onClaim)
        }
        "objectives" -> TabCard("OBJETIVOS DEL LOCKE", Section.PREMIOS.color, Modifier.fillMaxWidth()) {
            if (rules.sideRewards.missions) status.missions.forEach { mission ->
                val title = if (mission.badges == 1) "PRIMERA MEDALLA" else "${mission.badges} MEDALLAS"
                val description = if (mission.badges == 1) "Consigue tu primera medalla" else "Consigue ${mission.badges} medallas"
                Objective(title, "$description · ${mission.coins} ₽", mission.ready, mission.claimed, allow,
                    "mission", mission.id, onClaim)
            }
            if (rules.sideRewards.daily) Objective("RETO DIARIO", "Registra una captura hoy · 150 ₽",
                status.dailyReady, status.dailyClaimed, allow, "daily", "", onClaim)
            if (!rules.sideRewards.missions && !rules.sideRewards.daily) {
                Text("La sala tiene los objetivos desactivados.", style = gbaText())
            }
        }
        else -> {
            val side = rules.sideRewards
            if (side.scratch) {
                var distance by rememberSaveable(status.day) { mutableFloatStateOf(0f) }
                val revealDistance = with(LocalDensity.current) { 80.dp.toPx() }
                val surface = if (allow && !status.scratchClaimed) Modifier.pointerInput(status.day) {
                    detectHorizontalDragGestures(
                        onDragStart = { distance = 0f },
                        onDragEnd = {
                            if (distance >= revealDistance) onClaim("scratch", "", "")
                            else distance = 0f
                        },
                        onDragCancel = { distance = 0f },
                    ) { change, amount -> change.consume(); distance += abs(amount) }
                } else Modifier
                TabCard("RASCA Y GANA", Section.PREMIOS.color, Modifier.fillMaxWidth().then(surface)) {
                    Text(if (status.scratchClaimed) "Ya has jugado hoy." else "Rasca la barra o pulsa el botón · hasta 200 ₽",
                        style = gbaText())
                    if (!status.scratchClaimed && allow) {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp).clearAndSetSemantics {},
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            repeat(8) { index ->
                                val scratched = distance >= revealDistance * (index + 1) / 8
                                Box(Modifier.weight(1f).height(18.dp).background(
                                    if (scratched) Section.PREMIOS.color else GbaInk,
                                ))
                            }
                        }
                        RoomAction("DESCUBRIR PREMIO", "scratch",
                            { onClaim("scratch", "", "") }, Modifier.fillMaxWidth())
                    }
                }
            }
            if (side.gacha) TabCard("GACHAPÓN", Section.PREMIOS.color, Modifier.fillMaxWidth()) {
                Text(
                    when {
                        status.gachaClaimed -> "Ya has sacado una cápsula hoy."
                        balance < side.gachaPrice -> "Necesitas ${side.gachaPrice} ₽ para sacar un huevo."
                        else -> "Un huevo misterioso · ${side.gachaPrice} ₽"
                    },
                    style = gbaText(),
                )
                if (!status.gachaClaimed && balance >= side.gachaPrice && allow) RoomAction(
                    "SACAR CÁPSULA · ${side.gachaPrice} ₽", "gacha",
                    { onClaim("gacha", "", "") }, Modifier.fillMaxWidth(), icon = { ItemSprite("poke-ball", 24) },
                )
            }
            if (!side.scratch && !side.gacha) Text("La sala tiene los minijuegos desactivados.", style = gbaText())
        }
    }
}

@Composable
private fun Objective(
    title: String, description: String, ready: Boolean, claimed: Boolean, allow: Boolean,
    action: String, id: String, onClaim: (String, String, String) -> Unit,
) {
    Text(title, style = gbaText(), modifier = Modifier.padding(top = 8.dp))
    Text(if (claimed) "Recompensa cobrada" else description, style = gbaText())
    if (ready && !claimed && allow) RoomAction("COBRAR RECOMPENSA", id.ifEmpty { action },
        { onClaim(action, id, "") }, Modifier.fillMaxWidth(), cue = dev.lockemon.ui.gba.Cue.REWARD)
}

@Composable
private fun ShopOffers(
    rotation: ShopRotation, data: GameData, balance: Int, allow: Boolean, result: EconomyResult?,
    onClaim: (String, String, String) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf("") }
    var nonce by rememberSaveable { mutableStateOf("") }
    val deadline = remember(rotation) { SystemClock.elapsedRealtime() + rotation.endsInMs }
    var remaining by remember(deadline) { mutableLongStateOf(rotation.endsInMs) }
    LaunchedEffect(deadline) {
        while (true) {
            remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            if (remaining == 0L) break
            delay(minOf(remaining, 15_000L))
        }
    }
    val minutes = remaining / 60_000
    val timeLabel = when {
        remaining == 0L -> "Renovando las ofertas…"
        minutes == 0L -> "Nuevas ofertas en menos de 1 min"
        minutes < 60 -> "Nuevas ofertas en $minutes min"
        else -> "Nuevas ofertas en ${minutes / 60} h ${minutes % 60} min"
    }
    TabCard("OFERTAS DEL DÍA", Section.PREMIOS.color,
        Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(timeLabel, style = gbaText())
        rotation.offers.forEach { offer ->
            val item = data.item(offer.item)
            val title = item?.nameEs ?: "Objeto especial"
            val purchased = offer.purchased || result?.let { it.action == "shop_offer" && it.item == offer.id } == true
            val confirm = selected == offer.id && result?.nonce != nonce
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                item?.sprite?.takeIf { it.isNotBlank() }?.let { ItemSprite(it, 24) }
                Text(title, style = gbaText(), modifier = Modifier.weight(1f))
                Text("${offer.regularPrice} ₽", style = gbaText(), textDecoration = TextDecoration.LineThrough)
                Text("${offer.price} ₽", style = gbaText())
            }
            when {
                purchased -> Text("Ya comprada", style = gbaText())
                balance < offer.price -> Text("Saldo insuficiente", style = gbaText())
                allow && remaining > 0L && confirm -> Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RoomAction(
                        "CONFIRMAR · ${offer.price} ₽",
                        "shop-offer-${offer.item}",
                        { onClaim("shop_offer", offer.id, nonce) },
                        Modifier.weight(1f),
                        tone = Color(0xFFA8D68E),
                    )
                    RoomAction("CANCELAR", "shop-offer-cancel-${offer.item}", { selected = "" })
                }
                allow && remaining > 0L -> RoomAction(
                    "COMPRAR · ${offer.price} ₽",
                    "shop-offer-${offer.item}",
                    { selected = offer.id; nonce = UUID.randomUUID().toString() },
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ShopPanel(
    items: List<ShopEntry>, balance: Int, open: Boolean, allow: Boolean, result: EconomyResult?,
    onClaim: (String, String, String) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf("") }
    var nonce by rememberSaveable { mutableStateOf("") }
    TabCard("TIENDA DE LA SALA", Section.PREMIOS.color, Modifier.fillMaxWidth()) {
        val catalogue = items.filter { it.item in shopItemNames }
        when {
            !open -> Text("La tienda está cerrada.", style = gbaText())
            catalogue.isEmpty() -> Text("La tienda está vacía.", style = gbaText())
            else -> catalogue.forEach { entry ->
                val title = shopItemNames.getValue(entry.item)
                val canBuy = allow && balance >= entry.price
                val confirm = canBuy && selected == entry.item && result?.nonce != nonce
                val spriteName = if (entry.item == "mystery-egg") "poke-ball" else entry.item
                if (confirm) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoomAction(
                            "CONFIRMAR · ${entry.price} ₽",
                            "shop-${entry.item}",
                            { onClaim("shop", entry.item, nonce) },
                            Modifier.weight(1f),
                            tone = Color(0xFFA8D68E),
                            detail = title,
                            icon = { ItemSprite(spriteName, 24) },
                        )
                        RoomAction("CANCELAR", "shop-cancel-${entry.item}", { selected = "" })
                    }
                } else {
                    RoomAction(
                        "$title · ${entry.price} ₽",
                        "shop-${entry.item}",
                        { selected = entry.item; nonce = UUID.randomUUID().toString() },
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        detail = if (balance < entry.price) "Saldo insuficiente" else null,
                        enabled = canBuy,
                        icon = { ItemSprite(spriteName, 24) },
                    )
                }
            }
        }
    }
}
