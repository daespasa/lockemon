package dev.lockemon.ui.sala

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.GbaInk
import dev.lockemon.ui.gba.GbaShadow
import dev.lockemon.ui.gba.PixelArrow
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.gba.onSectionColor
import dev.lockemon.ui.theme.ItemSprite

private val CardShape = RoundedCornerShape(6.dp)
private val PillShape = RoundedCornerShape(4.dp)

@Composable
internal fun StatusPill(text: String, background: Color, modifier: Modifier = Modifier) {
    val ink = background.onSectionColor()
    Box(
        modifier
            .background(background, PillShape)
            .border(1.5.dp, GbaInk, PillShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall.copy(color = ink, fontWeight = FontWeight.Bold))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PresetCard(
    tag: String,
    icon: String,
    title: String,
    blurb: String,
    selected: Boolean,
    accent: Color,
    badge: String? = null,
    highlights: List<String> = emptyList(),
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val fill = if (selected) Color(0xFFFFF8DC) else Color(0xFFF8F8F8)
    val borderColor = if (selected) accent else GbaInk
    val borderWidth = if (selected) 3.dp else 2.dp
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(tag)
            .drawBehind { drawRect(GbaInk.copy(alpha = 0.30f), Offset(3.dp.toPx(), 3.dp.toPx()), size) }
            .clip(CardShape)
            .background(fill, CardShape)
            .border(borderWidth, borderColor, CardShape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(lerp(accent, Color.White, 0.78f), CardShape)
                    .border(1.5.dp, GbaInk, CardShape),
                contentAlignment = Alignment.Center,
            ) {
                ItemSprite(icon, 30)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(title, style = gbaText(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    badge?.let { StatusPill(it, accent) }
                }
                Text(blurb, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF3E4A43)))
            }
            if (selected) {
                StatusPill("ACTIVO", accent)
            }
        }
        if (highlights.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                highlights.forEach { label ->
                    Box(
                        Modifier
                            .background(if (selected) Color.White else Color(0xFFEBECE6), PillShape)
                            .border(1.dp, GbaShadow, PillShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = GbaInk))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipSelector(
    tagPrefix: String,
    label: String,
    options: List<Pair<T, String>>,
    selectedKey: T,
    accent: Color,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = gbaText(), modifier = Modifier.weight(1f))
            if (options.none { it.first == selectedKey }) {
                StatusPill("Importado", accent)
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (key, title) ->
                val active = key == selectedKey
                val bg = when {
                    !enabled && active -> lerp(accent, Color(0xFFE0E0E0), 0.45f)
                    !enabled -> Color(0xFFEAEAE6)
                    active -> accent
                    else -> Color.White
                }
                val ink = if (enabled) bg.onSectionColor() else GbaInk.copy(alpha = 0.6f)
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .testTag("$tagPrefix-$key")
                        .clip(PillShape)
                        .background(bg, PillShape)
                        .border(if (active) 2.dp else 1.5.dp, if (enabled) GbaInk else GbaShadow, PillShape)
                        .selectable(selected = active, enabled = enabled, role = Role.RadioButton) { onSelect(key) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge.copy(color = ink, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium))
                }
            }
        }
    }
}

@Composable
internal fun GbaToggleRow(
    tag: String,
    title: String,
    checked: Boolean,
    accent: Color = Color(0xFF48A040),
    subtitle: String? = null,
    enabled: Boolean = true,
    icon: String? = null,
    onToggle: (Boolean) -> Unit,
) {
    val pillBg = when {
        !enabled -> Color(0xFFDADAD4)
        checked -> accent
        else -> Color(0xFFE2E4DE)
    }
    val pillInk = if (enabled && checked) accent.onSectionColor() else Color(0xFF2F2A22)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .clip(PillShape)
            .clickable(enabled = enabled, role = Role.Switch) { onToggle(!checked) }
            .semantics(mergeDescendants = true) {
                contentDescription = title
                toggleableState = ToggleableState(checked)
                stateDescription = if (checked) "Activado" else "Desactivado"
            }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            ItemSprite(icon, 26)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = gbaText().copy(color = if (enabled) GbaInk else GbaInk.copy(alpha = 0.6f)))
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF48524C)))
            }
        }
        Box(
            Modifier
                .widthIn(min = 54.dp)
                .height(34.dp)
                .background(pillBg, PillShape)
                .border(2.dp, if (enabled) GbaInk else GbaShadow, PillShape)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (checked) "SÍ" else "NO", style = MaterialTheme.typography.labelLarge.copy(color = pillInk, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
internal fun GbaStepperRow(
    tag: String,
    title: String,
    valueText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    enabled: Boolean = true,
    subtitle: String? = null,
    icon: String? = null,
    trailingBadge: String? = null,
    onStep: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .semantics {
                contentDescription = title
                stateDescription = valueText
                if (enabled) {
                    customActions = listOfNotNull(
                        CustomAccessibilityAction("Disminuir") { onStep(-1); true }.takeIf { canDecrement },
                        CustomAccessibilityAction("Aumentar") { onStep(1); true }.takeIf { canIncrement },
                    )
                }
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            ItemSprite(icon, 24)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = gbaText(), modifier = Modifier.weight(1f, fill = false))
                if (trailingBadge != null) {
                    Text(trailingBadge, style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF44524A)))
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF48524C)))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StepButton(tag = "$tag-dec", symbol = "−", enabled = enabled && canDecrement) { onStep(-1) }
            Box(
                Modifier
                    .widthIn(min = 52.dp)
                    .height(38.dp)
                    .background(Color.White, PillShape)
                    .border(2.dp, GbaInk, PillShape)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(valueText, maxLines = 1, style = gbaText())
            }
            StepButton(tag = "$tag-inc", symbol = "+", enabled = enabled && canIncrement) { onStep(1) }
        }
    }
}

@Composable
private fun StepButton(tag: String, symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .testTag(tag)
            .clip(PillShape)
            .background(if (enabled) Color(0xFFF0EFE6) else Color(0xFFE4E4E0), PillShape)
            .border(2.dp, if (enabled) GbaInk else GbaShadow, PillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = gbaText().copy(color = if (enabled) GbaInk else GbaShadow))
    }
}

@Composable
internal fun ExpandableSection(
    tag: String,
    title: String,
    icon: String,
    accent: Color,
    summaryBadge: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(tag)
            .drawBehind { drawRect(GbaInk.copy(alpha = 0.25f), Offset(2.dp.toPx(), 2.dp.toPx()), size) }
            .clip(CardShape)
            .background(Color(0xFFF8F8F8), CardShape)
            .border(2.dp, GbaInk, CardShape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .background(if (expanded) lerp(accent, Color.White, 0.72f) else Color(0xFFF0F2EC))
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ItemSprite(icon, 24)
            Text(title, style = gbaText(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            StatusPill(summaryBadge, if (summaryBadge == "Original") Color(0xFFE0E2DC) else accent)
            PixelArrow(GbaInk, down = false, Modifier.size(10.dp, 14.dp).rotate(if (expanded) 90f else 0f))
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
}
