package dev.lockemon.ui.gba

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Ventanas por función (DESIGN.md): solo el menú sigue el MARCO de OPCIONES; las demás son fijas.

/** Color de texto con contraste WCAG AA (≥ 4,5:1) sobre un color de sección o cabecera. */
internal fun Color.onSectionColor(): Color = if (luminance() > 0.179f) Color(0xFF15150E) else Color.White

/** Caja de texto del juego, para avisos y estados. */
private val TextFrame = Frame(
    listOf(Color(0xFF285850) to 1, Color(0xFF58C8B0) to 2, Color(0xFFC8F0E8) to 1), Color.White, 2)

@Composable
fun TextBox(modifier: Modifier = Modifier, more: Boolean = false, content: @Composable () -> Unit) =
    FramedBox(TextFrame, modifier) {
        Box {
            Box(Modifier.padding(end = if (more) 24.dp else 0.dp)) { content() }
            if (more) PixelArrow(Color(0xFFE05038), down = true,
                Modifier.align(Alignment.BottomEnd).size(18.dp, 12.dp))
        }
    }

/** Letrero de madera: cartel de la sala y marco del mapa. */
@Composable
fun SignWindow(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    FramedBox(frameOf(FrameStyle.PAPER), modifier, content)

private val CardShape = RoundedCornerShape(6.dp)

/** Ficha con pestaña de color para listas (HOY EN EL GRUPO, EQUIPO…). */
@Composable
fun TabCard(title: String, color: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val header = if (dev.lockemon.data.LocalGameOptions.current.contrast) Color.Black else color
    val headerInk = header.onSectionColor()
    val headerShadow = if (headerInk == Color.White) Shadow(Color(0x55000000), Offset(2f, 2f), 0f) else Shadow.None
    Column(
        modifier.testTag("card-$title")
            .drawBehind { drawRect(GbaInk.copy(alpha = 0.35f), Offset(3.dp.toPx(), 3.dp.toPx()), size) }
            .background(Color(0xFFF8F8F8), CardShape).border(2.dp, GbaInk, CardShape),
    ) {
        Text(title,
            style = gbaText().copy(color = headerInk, shadow = headerShadow),
            modifier = Modifier.fillMaxWidth().background(header, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                .heightIn(min = 28.dp).padding(horizontal = 10.dp, vertical = 2.dp))
        Column(Modifier.padding(10.dp), content = content)
    }
}

/** Botón de acción enmarcado con soporte táctil, foco visible y activación por mando. */
@Composable
internal fun RoomAction(
    label: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tone: Color = Color.White, description: String? = null, detail: String? = null,
    enabled: Boolean = true, checked: Boolean? = null, cue: Cue? = null, icon: (@Composable () -> Unit)? = null,
) {
    val audio = LocalMenuAudio.current
    val oak = dev.lockemon.ui.title.LocalOak.current
    val marked = oak?.target == tag
    val returnFocus = remember { FocusRequester() }
    if (oak?.restore == tag && enabled) LaunchedEffect(tag) {
        returnFocus.requestFocus()
        oak.restored()
    }
    val activate = {
        if (enabled) {
            if (tag !in listOf("home-sound", "home-effects", "home-music", "audio-sound", "audio-effects")) audio?.play(cue ?: menuCue(tag, checked))
            onClick()
            if (oak?.stop != null) oak.touch(tag)
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val contrast = dev.lockemon.data.LocalGameOptions.current.contrast
    val bg = when {
        contrast && enabled && pressed -> Color(0xFFFFE25A)
        contrast && enabled -> if (tone == Color.White) Color.White else Color.Black
        !enabled -> lerp(tone, Color(0xFFE0E0E0), 0.55f)
        pressed -> if (tone == Color.White) Color(0xFFFFF2C6) else lerp(tone, Color(0xFFFFF2C6), 0.6f)
        else -> tone
    }
    val ink = when {
        !enabled -> GbaInk
        contrast -> if (bg == Color.Black) Color.White else Color.Black
        else -> bg.onSectionColor()
    }
    val borderColor = when {
        !enabled -> GbaShadow
        focused -> Color(0xFF176B57)
        else -> GbaInk
    }
    Row(
        modifier.focusRequester(returnFocus).practiceFocus(marked)
            .then(if (marked) Modifier.semantics {
                stateDescription = when (checked) {
                    true -> "Señalado por Oak · Activado"
                    false -> "Señalado por Oak · Desactivado"
                    null -> "Señalado por Oak"
                }
            } else Modifier)
            .heightIn(min = 48.dp)
            .background(bg)
            .border(if (focused && enabled) 3.dp else 2.dp, borderColor)
            .testTag(tag)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                if (!enabled || e.type != KeyEventType.KeyDown || e.nativeKeyEvent.repeatCount > 0) return@onKeyEvent false
                when (e.key) {
                    Key.ButtonA, Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> { activate(); true }
                    else -> false
                }
            }
            .focusable(enabled)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = if (checked == null) Role.Button else Role.Switch, onClick = activate)
            .semantics { if (checked != null) toggleableState = ToggleableState(checked) }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.invoke()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = gbaText().copy(color = ink), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(color = ink), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

/** Etiqueta amarilla: el código de la sala. */
@Composable
fun InfoTag(
    text: String, modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    val audio = LocalMenuAudio.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier.heightIn(min = 48.dp).background(Color(0xFFF8D030), shape).border(2.dp, GbaInk, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button) { audio?.play(Cue.ROOM); onClick() } else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, style = gbaText(), maxLines = 1)
        icon?.invoke()
    }
}

data class MenuOption(val label: String, val tag: String, val onClick: () -> Unit)

/** Menú de acciones con cursor ▶ (el marco elegido en OPCIONES). */
@Composable
fun MenuWindow(options: List<MenuOption>, modifier: Modifier = Modifier, requestFocusOnStart: Boolean = false) =
    ChoiceMenu(options.map { it.label }, onChoose = { options[it].onClick() },
        requestFocusOnStart = requestFocusOnStart, modifier = modifier, tags = options.map { "menu-${it.tag}" })
