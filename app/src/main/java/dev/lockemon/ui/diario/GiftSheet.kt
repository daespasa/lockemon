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
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.theme.Ink
import dev.lockemon.ui.theme.InkButton
import dev.lockemon.ui.gba.EmeraldFont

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
        val q = query.trim().lowercase()
        (if (kind == GiftKind.ITEM) items.map { it.gen3Id to it.nameEs } else species.map { it.internalId to it.nameEs })
            .filter { q.isEmpty() || it.second.lowercase().contains(q) }.take(30)
    }

    GbaWindow(modifier = Modifier.fillMaxWidth().testTag("giftSheet")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DAR A ${recipient.uppercase()}", style = gbaText())
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GiftKind.entries.forEach { k ->
                    Text(k.label, style = gbaText().copy(color = if (k == kind) Ink.route else Ink.inkSoft),
                        modifier = Modifier.heightIn(min = 44.dp).testTag("tab-${k.tag}")
                            .semantics { selected = k == kind }
                            .clickable { kind = k; chosen = 0; sent = false })
                }
            }
            BasicTextField(query, { query = it; sent = false }, singleLine = true,
                textStyle = TextStyle(fontFamily = EmeraldFont, fontSize = 18.sp, color = Ink.ink), cursorBrush = SolidColor(Ink.ink),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("giftSearch")
                    .semantics { contentDescription = "Buscar por nombre" },
                decorationBox = { field -> if (query.isEmpty()) Text("Buscar…", color = Ink.inkSoft); field() })
            Column {
                matches.forEach { (id, name) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("gift-$id")
                        .semantics(mergeDescendants = true) { selected = id == chosen }
                        .clickable { chosen = id; sent = false }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (id == chosen) "▶" else "", Modifier.width(20.dp), style = MaterialTheme.typography.bodyLarge)
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            when (kind) {
                GiftKind.ITEM -> OptionLine(OptionRow("qty", "CANTIDAD", "$qty", step = { qty = (qty + it).coerceIn(1, 99) }) {}, false) { qty = (qty % 99) + 1 }
                GiftKind.POKEMON -> OptionLine(OptionRow("level", "NIVEL", "$level", step = { level = (level + it).coerceIn(1, 100) }) {}, false) { level = (level % 100) + 1 }
                GiftKind.EGG -> Unit
            }
            if (sent) Text("Enviado. Le llegará al reiniciar su juego.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InkButton("Enviar a $recipient", {
                    if (chosen == 0) return@InkButton
                    onSend(when (kind) {
                        GiftKind.ITEM -> SaveEdit.GiveItem(chosen, qty)
                        GiftKind.POKEMON -> SaveEdit.GivePokemon(chosen, level)
                        GiftKind.EGG -> SaveEdit.GiveEgg(chosen)
                    })
                    sent = true
                }, primary = true)
                InkButton("Cerrar", onClose)
            }
        }
    }
}
