package dev.lockemon.ui.diario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.text.matchesSearch
import dev.lockemon.ui.theme.ItemSprite
import dev.lockemon.ui.theme.PixelIcons
import dev.lockemon.ui.theme.PokemonSprite

private enum class GiftKind(val tag: String, val label: String) {
    ITEM("item", "OBJETO"), POKEMON("pokemon", "POKÉMON"), EGG("egg", "HUEVO")
}

private data class GiftOption(val id: Int, val name: String, val itemSprite: String = "", val nationalId: Int? = null)
private val Gold = Color(0xFFD8A820)

/** Selector que prepara una recompensa pendiente para el próximo arranque del juego. */
@Composable
fun GiftSheet(data: GameData, recipient: String, onSend: (SaveEdit) -> Unit, onClose: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(GiftKind.ITEM) }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    var qty by rememberSaveable { mutableIntStateOf(1) }
    var level by rememberSaveable { mutableIntStateOf(5) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val itemOptions = remember(data) { data.allItems().sortedBy { it.nameEs }.map { GiftOption(it.gen3Id, it.nameEs, it.sprite) } }
    val pokemonOptions = remember(data) {
        data.allSpecies().sortedBy { it.nationalId }.map { GiftOption(it.internalId, it.nameEs, nationalId = it.nationalId) }
    }
    val matches = remember(kind, query, itemOptions, pokemonOptions) {
        (if (kind == GiftKind.ITEM) itemOptions else pokemonOptions).filter { matchesSearch(it.name, query) }
    }

    Dialog(onDismissRequest = onClose) {
        GbaWindow(modifier = Modifier.fillMaxWidth().testTag("giftSheet")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DAR A ${recipient.uppercase()}", style = gbaText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SmallTabs(GiftKind.entries.map { it.label }, kind.ordinal, Gold, { "tab-${GiftKind.entries[it].tag}" }) {
                    kind = GiftKind.entries[it]
                    chosen = 0
                    sent = false
                }
                BasicTextField(query, {
                    query = it
                    chosen = 0
                    sent = false
                }, singleLine = true, textStyle = gbaText(), cursorBrush = SolidColor(GbaInk),
                    modifier = Modifier.fillMaxWidth().testTag("giftSearch")
                        .semantics { contentDescription = "Buscar por nombre" },
                    decorationBox = { field ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color.White)
                            .border(2.dp, GbaInk).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Buscar por nombre…", style = gbaText().copy(color = GbaInk.copy(alpha = 0.65f)))
                            field()
                        }
                    })
                key(kind, query) {
                    LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 176.dp)
                        .border(2.dp, GbaShadow).padding(2.dp).selectableGroup().testTag("gift-results")) {
                        if (matches.isEmpty()) item {
                            Text("Nada con ese nombre.", style = gbaText(), modifier = Modifier.padding(8.dp))
                        }
                        items(matches, key = { it.id }) { option ->
                            GiftRow(option, kind, option.id == chosen) {
                                chosen = option.id
                                sent = false
                            }
                        }
                    }
                }
                when (kind) {
                    GiftKind.ITEM -> OptionLine(OptionRow("qty", "CANTIDAD", "$qty", step = { qty = (qty + it).coerceIn(1, 99) }) {}, false) {
                        qty = (qty % 99) + 1
                    }
                    GiftKind.POKEMON -> OptionLine(OptionRow("level", "NIVEL", "$level", step = { level = (level + it).coerceIn(1, 100) }) {}, false) {
                        level = (level % 100) + 1
                    }
                    GiftKind.EGG -> Unit
                }
                if (sent) Text("Enviado. Le llegará al reiniciar su juego.", style = gbaText())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GiftAction("CERRAR", "close-gift", Modifier.weight(1f), onClick = onClose)
                    GiftAction("ENVIAR", "send", Modifier.weight(1f), enabled = chosen != 0, primary = true) {
                        onSend(when (kind) {
                            GiftKind.ITEM -> SaveEdit.GiveItem(chosen, qty)
                            GiftKind.POKEMON -> SaveEdit.GivePokemon(chosen, level)
                            GiftKind.EGG -> SaveEdit.GiveEgg(chosen)
                        })
                        sent = true
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftRow(option: GiftOption, kind: GiftKind, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("gift-${option.id}")
        .background(if (selected) Gold.copy(alpha = 0.25f) else Color.Transparent)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            when {
                option.itemSprite.isNotBlank() -> ItemSprite(option.itemSprite, sizeDp = 36)
                option.nationalId != null -> PokemonSprite(option.nationalId, sizeDp = 36)
                else -> Icon(PixelIcons.bag, null, Modifier.size(24.dp), tint = GbaInk)
            }
            if (kind == GiftKind.EGG) {
                Icon(PixelIcons.egg, null,
                    Modifier.align(Alignment.BottomEnd).background(Color.White).size(16.dp), tint = GbaInk)
            }
        }
        Text(option.name, style = gbaText(), modifier = Modifier.weight(1f), maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        if (selected) PixelArrow(GbaInk, down = false, Modifier.size(9.dp, 12.dp))
    }
}

@Composable
private fun GiftAction(
    label: String, tag: String, modifier: Modifier, enabled: Boolean = true, primary: Boolean = false, onClick: () -> Unit,
) {
    Box(modifier.heightIn(min = 44.dp).testTag("menu-$tag")
        .background(if (primary && enabled) Gold else Color.White)
        .border(2.dp, if (enabled) GbaInk else GbaShadow)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(label, style = gbaText().copy(color = if (enabled) GbaInk else GbaInk.copy(alpha = 0.65f)))
    }
}
