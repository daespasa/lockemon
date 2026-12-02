package dev.lockemon.ui.gba

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.theme.ItemSprite

/** Secciones de la sala: color e icono (sprite de objeto del juego). */
enum class Section(val label: String, val color: Color, val icon: String) {
    DIARIO("DIARIO", Color(0xFF48A040), "town-map"),
    PARTIDA("PARTIDA", Color(0xFFD85838), "poke-ball"),
}

private val Folder = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)

/** Pestañas de carpeta de colores; la activa sube y una franja de su color las une al contenido. */
@Composable
fun SectionTabs(sections: List<Section>, selected: Section, onSelect: (Section) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(GbaInk))
        Box(Modifier.fillMaxWidth().height(6.dp).background(selected.color))
        Row(Modifier.fillMaxWidth().background(GbaInk.copy(alpha = 0.08f)).selectableGroup()
            .padding(horizontal = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sections.forEach { s ->
                val active = s == selected
                Column(
                    Modifier.weight(1f).testTag("tab-${s.label}").clip(Folder)
                        .background(if (active) s.color else lerp(s.color, Color(0xFFB8B8B8), 0.45f))
                        .border(2.dp, GbaInk, Folder)
                        .selectable(active, role = Role.Tab, onClick = { onSelect(s) })
                        .heightIn(min = if (active) 64.dp else 52.dp).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    ItemSprite(s.icon, 24)
                    Text(s.label, style = gbaText().copy(color = if (active) Color.White else GbaInk,
                        fontSize = gbaText().fontSize * 0.75f, lineHeight = gbaText().lineHeight * 0.75f))
                }
            }
        }
    }
}
