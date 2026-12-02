package dev.lockemon.ui.diario

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.text.matchesSearch

private enum class GiftKind(val tag: String, val label: String) { ITEM("item", "OBJETO"), POKEMON("pokemon", "POKÉMON"), EGG("egg", "HUEVO") }

/**
 * Lo que el admin da a un jugador: un objeto con su cantidad, un Pokémon con su nivel o un huevo.
 * Llega a su partida como recompensa pendiente y se aplica al reiniciar su juego.
 */
@Composable
fun GiftSheet(data: GameData, recipient: String, onSend: (SaveEdit) -> Unit, onClose: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(GiftKind.ITEM) }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    var qty by rememberSaveable { mutableIntStateOf(1) }
    var level by rememberSaveable { mutableIntStateOf(5) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val items = remember(data) { data.allItems().sortedBy { it.nameEs } }
    val species = remember(data) { data.allSpecies().sortedBy { it.nationalId } }
    val matches: List<Pair<Int, String>> = remember(kind, query, items, species) {
        (if (kind == GiftKind.ITEM) items.map { it.gen3Id to it.nameEs } else species.map { it.internalId to it.nameEs })
            .filter { matchesSearch(it.second, query) }.take(30)
    }

    fun send() {
        if (chosen == 0) return
        onSend(when (kind) {
            GiftKind.ITEM -> SaveEdit.GiveItem(chosen, qty)
            GiftKind.POKEMON -> SaveEdit.GivePokemon(chosen, level)
            GiftKind.EGG -> SaveEdit.GiveEgg(chosen)
        })
        sent = true
    }

    GbaWindow(modifier = Modifier.fillMaxWidth().testTag("giftSheet")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DAR A ${recipient.uppercase()}", style = gbaText())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GiftKind.entries.forEach { k ->
                    val active = k == kind
                    Text(k.label, style = gbaText().copy(color = if (active) Color.White else GbaInk),
                        modifier = Modifier.heightIn(min = 44.dp).testTag("tab-${k.tag}")
                            .background(if (active) Gold else Gold.copy(alpha = 0.35f), SmallTab)
                            .border(2.dp, GbaInk, SmallTab)
                            .semantics { selected = active }
                            .clickable { kind = k; chosen = 0; sent = false }
                            .padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            TextBox(Modifier.fillMaxWidth()) {
                BasicTextField(query, { query = it; sent = false }, singleLine = true,
                    textStyle = gbaText(), cursorBrush = SolidColor(GbaInk),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("giftSearch")
                        .semantics { contentDescription = "Buscar por nombre" },
                    decorationBox = { field -> if (query.isEmpty()) Text("Buscar…", style = gbaText().copy(color = GbaInk.copy(alpha = 0.5f))); field() })
            }
            TabCard(if (kind == GiftKind.ITEM) "OBJETOS" else "POKÉMON", Gold, Modifier.fillMaxWidth()) {
                if (matches.isEmpty()) Text("Nada con ese nombre.", style = gbaText())
                matches.forEach { (id, name) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("gift-$id")
                        .semantics(mergeDescendants = true) { selected = id == chosen }
                        .clickable { chosen = id; sent = false }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (id == chosen) "▶" else "", Modifier.width(24.dp), style = gbaText())
                        Text(name, style = gbaText())
                    }
                }
            }
            when (kind) {
                GiftKind.ITEM -> OptionLine(OptionRow("qty", "CANTIDAD", "$qty", step = { qty = (qty + it).coerceIn(1, 99) }) {}, false) { qty = (qty % 99) + 1 }
                GiftKind.POKEMON -> OptionLine(OptionRow("level", "NIVEL", "$level", step = { level = (level + it).coerceIn(1, 100) }) {}, false) { level = (level % 100) + 1 }
                GiftKind.EGG -> Unit
            }
            if (sent) TextBox(Modifier.fillMaxWidth()) { Text("Enviado. Le llegará al reiniciar su juego.", style = gbaText()) }
            MenuWindow(listOf(MenuOption("ENVIAR A ${recipient.uppercase()}", "send", ::send),
                MenuOption("CERRAR", "close-gift", onClose)))
        }
    }
}

private val Gold = Color(0xFFD8A820)
private val SmallTab = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
