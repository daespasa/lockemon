package dev.lockemon.ui.gba

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import dev.lockemon.data.LocalGameOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.theme.ItemSprite

/** Secciones de la sala: color e icono (sprite de objeto del juego). */
enum class Section(val label: String, val color: Color, val icon: String) {
    DIARIO("DIARIO", Color(0xFF48A040), "town-map"),
    PARTIDA("PARTIDA", Color(0xFFD85838), "poke-ball"),
    PREMIOS("PREMIOS", Color(0xFFD8A820), "coin-case"),
    ADMIN("ADMIN", Color(0xFF7880A0), "card-key"),
    TORNEOS("TORNEOS", Color(0xFF495296), "vs-seeker"),
}

private val Folder = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)

/** Pestañas de carpeta de colores; la activa sube y una franja de su color las une al contenido. */
@Composable
fun SectionTabs(sections: List<Section>, selected: Section, onSelect: (Section) -> Unit, modifier: Modifier = Modifier, practice: Section? = null) {
    val audio = LocalMenuAudio.current
    val options = LocalGameOptions.current
    val scroll = options.largeText || options.plainText || LocalDensity.current.fontScale > 1.15f
    // Rebuild the focus group when changing between scrolling tabs and fixed tabs.
    key(practice != null && scroll) {
        Column(modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(GbaInk))
            Box(Modifier.fillMaxWidth().height(6.dp).background(selected.color))
            Row(Modifier.fillMaxWidth().then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier).background(GbaInk.copy(alpha = 0.08f)).selectableGroup()
                .padding(horizontal = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sections.forEach { s ->
                    val active = s == selected
                    val fill = when {
                        options.contrast -> if (active) Color.Black else Color.White
                        active -> s.color
                        else -> lerp(s.color, Color.White, .68f)
                    }
                    Column(
                        (if (scroll) Modifier.widthIn(min = 88.dp) else Modifier.weight(1f)).testTag("tab-${s.label}")
                            .clip(Folder).practiceFocus(s == practice, outline = false)
                            .background(fill)
                            .border(2.dp, GbaInk, Folder)
                            .then(if (s == practice) Modifier.padding(2.dp).border(3.dp, Color(0xFFFFDA42), Folder) else Modifier)
                            .selectable(active, role = Role.Tab, onClick = { if (!active) audio?.play(when (s) { Section.TORNEOS -> Cue.BATTLE; Section.PREMIOS -> Cue.REWARD; else -> Cue.TAB }); onSelect(s) })
                            .heightIn(min = if (active) 64.dp else 52.dp).padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ItemSprite(s.icon, 24)
                        val tabInk = fill.onSectionColor()
                        val tabShadow = if (tabInk == Color.White) Shadow(Color(0x55000000), Offset(2f, 2f), 0f) else Shadow.None
                        Text(s.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = gbaText().copy(color = tabInk, shadow = tabShadow,
                                fontSize = gbaText().fontSize * if (scroll) 1f else if (sections.size == 5) 0.65f else 0.75f, lineHeight = gbaText().lineHeight * 0.75f))
                    }
                }
            }
        }
    }
}

private val SmallTab = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)

/** Pestañas pequeñas dentro de una pantalla (páginas de Partida, tipo de recompensa). */
@Composable
fun SmallTabs(labels: List<String>, selected: Int, color: Color, tag: (Int) -> String, onSelect: (Int) -> Unit) =
    SmallTabs(labels, selected, color, tag, fillWidth = false, onSelect = onSelect)

@Composable
fun SmallTabs(
    labels: List<String>,
    selected: Int,
    color: Color,
    tag: (Int) -> String,
    fillWidth: Boolean,
    onSelect: (Int) -> Unit,
) {
    val audio = LocalMenuAudio.current
    Row(
        modifier = (if (fillWidth) Modifier.fillMaxWidth() else Modifier).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (fillWidth) 4.dp else 6.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val active = i == selected
            val tabInk = if (active) color.onSectionColor() else GbaInk
            val tabShadow = if (tabInk == Color.White) Shadow(Color(0x55000000), Offset(2f, 2f), 0f) else Shadow.None
            val baseStyle = gbaText().copy(color = tabInk, shadow = tabShadow)
            val style = if (fillWidth) baseStyle.copy(fontSize = 18.sp, lineHeight = 24.sp) else baseStyle
            Box(
                modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                    .heightIn(min = 44.dp).testTag(tag(i))
                    .background(if (active) color else lerp(color, Color.White, 0.6f), SmallTab)
                    .border(2.dp, GbaInk, SmallTab)
                    .selectable(active, role = Role.Tab, onClick = { if (!active) audio?.play(Cue.TAB); onSelect(i) })
                    .padding(horizontal = if (fillWidth) 4.dp else 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = style)
            }
        }
    }
}
