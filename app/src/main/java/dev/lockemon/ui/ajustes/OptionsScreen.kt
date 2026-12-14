package dev.lockemon.ui.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.ButtonSize
import dev.lockemon.data.GameOptions
import dev.lockemon.data.nextSpeed
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.gba.EmeraldFont
import dev.lockemon.ui.theme.menuTypography
import dev.lockemon.ui.welcome.validServer

/** Aplica las opciones al instante a todo lo que lee los CompositionLocal de juego. */
@Composable
fun ProvideGameOptions(options: GameOptions, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGameOptions provides options, LocalFrameStyle provides options.frame,
        LocalTextSpeed provides options.textSpeed,
    ) {
        val typography = remember(options.plainText, options.largeText) {
            menuTypography(options.plainText, options.largeText)
        }
        MaterialTheme(typography = typography, content = content)
    }
}

private val Ink = Color(0xFF383838)

internal class OptionRow(val tag: String, val label: String, val value: String? = null,
                        val toggle: Boolean? = null, val step: (Int) -> Unit = {}, val act: () -> Unit)

internal fun <E : Enum<E>> Array<E>.cycle(from: E, by: Int) = this[(from.ordinal + by).mod(size)]

private const val LIST = 0
private const val SERVER = 1
private const val CONFIRM = 2
private const val CLOSE_LOCKE = 3
private const val EMULATOR = 4
private const val LEAVE_ROOM = 5

/**
 * OPCIONES como en Esmeralda: etiqueta a la izquierda, valor a la derecha y cursor ▶. Cruceta
 * izquierda/derecha o ◀ ▶ cambian el valor; A o tocar la fila lo avanza o ejecuta la acción; B vuelve.
 */
@Composable
fun OptionsScreen(
    options: GameOptions, onChange: ((GameOptions) -> GameOptions) -> Unit, server: String, onServer: (String) -> Unit,
    onCredits: () -> Unit, onLogout: () -> Unit, onBack: () -> Unit,
    /** Solo para el admin de una sala en curso: cierra el locke tras confirmar. */
    onClose: (() -> Unit)? = null,
    onRules: (() -> Unit)? = null,
    emulatorPackage: String? = null,
    onEmulatorChange: ((String?, () -> Unit) -> Unit)? = null,
    onLegal: () -> Unit = {},
    onVersion: () -> Unit = {},
    onLeaveRoom: (() -> Unit)? = null,
    onEnableNotifications: () -> Unit = {},
) {
    var soundPanel by rememberSaveable { mutableStateOf(false) }
    if (soundPanel) {
        SoundOptions(options, onChange) { soundPanel = false }
        return
    }
    val audio = LocalMenuAudio.current
    var mode by rememberSaveable { mutableIntStateOf(LIST) }
    var bios by rememberSaveable { mutableStateOf(false) }
    var cursor by rememberSaveable { mutableIntStateOf(0) }
    var editor by rememberSaveable { mutableStateOf<Boolean?>(null) }
    editor?.let { ds ->
        BackHandler { editor = null }
        ProvideGameOptions(options) {
            dev.lockemon.game.PlayerConsole(ds, true, { editor = null }, onChange,
                { _, _ -> }, {}, {}, {}, {}) {}
        }
        return
    }
    if (bios) NdsBiosDialog { bios = false }
    if (mode == EMULATOR && onEmulatorChange != null) {
        EmulatorPicker(emulatorPackage, onSelect = { onEmulatorChange(it) { mode = LIST } }, onBack = { mode = LIST })
        return
    }
    fun yesNo(v: Boolean) = if (v) "SÍ" else "NO"
    val rows = listOf(
        OptionRow("speed", "VELOCIDAD TEXTO", listOf("LENTA", "MEDIA", "RÁPIDA")[options.textSpeed.ordinal],
            step = { d -> onChange { o -> o.copy(textSpeed = enumValues<TextSpeed>().cycle(o.textSpeed, d)) } }, act = {}),
        OptionRow("frame", "MARCO", "TIPO ${options.frame.ordinal + 1}",
            step = { d -> onChange { o -> o.copy(frame = enumValues<FrameStyle>().cycle(o.frame, d)) } }, act = {}),
        OptionRow("gamespeed", "VELOCIDAD JUEGO", "${options.speed}×",
            step = { onChange { o -> o.copy(speed = nextSpeed(o.speed)) } }, act = {}),
        OptionRow("sound", "AUDIO GENERAL", yesNo(options.sound), toggle = options.sound, step = { onChange { o -> o.copy(sound = !o.sound) } }, act = {}),
        OptionRow("audio", "SONIDO") { soundPanel = true },
        OptionRow("doubleaudio", "SONIDO A 2×", yesNo(options.doubleAudio), toggle = options.doubleAudio,
            step = { onChange { o -> o.copy(doubleAudio = !o.doubleAudio) } }, act = {}),
        OptionRow("buttons", "BOTONES", when (options.buttons) {
            ButtonSize.S -> "PEQUEÑOS"
            ButtonSize.M -> "MEDIANOS"
            ButtonSize.L -> "GRANDES"
        }, step = { d -> onChange { o -> o.copy(buttons = enumValues<ButtonSize>().cycle(o.buttons, d)) } }, act = {}),
        OptionRow("vibration", "VIBRACIÓN", yesNo(options.vibration),
            toggle = options.vibration, step = { onChange { o -> o.copy(vibration = !o.vibration) } }, act = {}),
        OptionRow("notifications", "AVISOS", yesNo(options.notifications), toggle = options.notifications,
            step = {
                val enabled = !options.notifications
                onChange { o -> o.copy(notifications = enabled) }
                if (enabled) onEnableNotifications()
            }, act = {}),
        OptionRow("design-gba", "PERSONALIZAR GBA") { editor = false },
        OptionRow("design-nds", "PERSONALIZAR DS") { editor = true },
        OptionRow("server", "SERVIDOR") { mode = SERVER },
        OptionRow("bios-nds", "BIOS NDS") { bios = true },
        OptionRow("credits", "CRÉDITOS", act = onCredits),
        OptionRow("legal", "LEGAL", act = onLegal),
        OptionRow("version", "VERSIÓN", act = onVersion),
        OptionRow("logout", "CERRAR SESIÓN") { mode = CONFIRM },
    ) + listOfNotNull(
        onEmulatorChange?.let { OptionRow("emulator", "EMULADOR") { mode = EMULATOR } },
        onRules?.let { OptionRow("rules", "REGLAMENTO DEL LOCKE", act = it) },
        onClose?.let { OptionRow("close", "CERRAR EL LOCKE") { mode = CLOSE_LOCKE } },
        onLeaveRoom?.let { OptionRow("leave-room", "SALIR DE LA SALA") { mode = LEAVE_ROOM } },
        OptionRow("back", "SALIR", act = onBack),
    )
    val focus = remember { FocusRequester() }
    LaunchedEffect(mode) { if (mode == LIST) focus.requestFocus() }
    BackHandler(enabled = mode != LIST) { mode = LIST }
    fun activate(row: OptionRow) {
        if (row.tag != "sound") audio?.play(menuCue(row.tag, row.toggle))
        if (row.value != null) row.step(1) else row.act()
    }

    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) { Text("OPCIONES", style = gbaText()) }
        GbaWindow(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).focusRequester(focus).focusable().gbaKeys(
                onUp = { if (mode == LIST) cursor = (cursor - 1).coerceAtLeast(0) },
                onDown = { if (mode == LIST) cursor = (cursor + 1).coerceAtMost(rows.lastIndex) },
                onLeft = { if (mode == LIST) rows[cursor].step(-1) },
                onRight = { if (mode == LIST) rows[cursor].step(1) },
                onA = { if (mode == LIST) activate(rows[cursor]) },
                onB = { if (mode == LIST) onBack() },
            ),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.forEachIndexed { i, row ->
                    OptionLine(row, i == cursor) { cursor = i; if (mode == LIST) activate(row) }
                }
            }
        }
        when (mode) {
            SERVER -> ServerEditor(server, onSave = onServer, onCancel = { mode = LIST })
            CONFIRM -> {
                DialogBox(listOf("¿Seguro que quieres cerrar sesión?"), LocalTextSpeed.current, {},
                    requestFocusOnStart = false)
                ChoiceMenu(listOf("SÍ", "NO"), { if (it == 0) onLogout() else mode = LIST }, initial = 1)
            }
            LEAVE_ROOM -> Dialog(onDismissRequest = { mode = LIST }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextBox(Modifier.fillMaxWidth()) {
                        Text("¿Salir de la sala? Se borrarán tu respaldo en la nube y tus eventos en esta sala.", style = gbaText())
                    }
                    MenuWindow(listOf(
                        MenuOption("VOLVER", "cancel-leave-room") { mode = LIST },
                        MenuOption("SALIR DE LA SALA", "confirm-leave-room") {
                            mode = LIST
                            onLeaveRoom?.invoke()
                        },
                    ), modifier = Modifier.fillMaxWidth(), requestFocusOnStart = true)
                }
            }
            CLOSE_LOCKE -> {
                DialogBox(listOf("¿Cerrar el locke? Se queda la clasificación de ahora."), LocalTextSpeed.current, {},
                    requestFocusOnStart = false)
                ChoiceMenu(listOf("SÍ", "NO"), { mode = LIST; if (it == 0) onClose?.invoke() }, initial = 1)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OptionLine(row: OptionRow, active: Boolean, onClick: () -> Unit) {
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) bring.bringIntoView() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val value = row.value
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).bringIntoViewRequester(bring).testTag("option-${row.tag}")
            .background(if (pressed) Color(0xFFFFF2C6) else Color.Transparent)
            .semantics(mergeDescendants = true) {
                contentDescription = row.label
                if (value != null) stateDescription = value
                row.toggle?.let { toggleableState = ToggleableState(it) }
                if (value != null && row.toggle == null) customActions = listOf(
                    CustomAccessibilityAction("Anterior") { row.step(-1); true },
                    CustomAccessibilityAction("Siguiente") { row.step(1); true })
            }
            .clickable(role = if (row.toggle != null) Role.Switch else Role.Button, indication = null,
                interactionSource = interaction, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp, 16.dp)) { if (active) PixelArrow(GbaInk, down = false, Modifier.fillMaxSize()) }
        Spacer(Modifier.width(8.dp))
        Text(row.label, style = gbaText(), modifier = Modifier.weight(1f))
        if (value != null) {
            Step(left = true) { row.step(-1) }
            Text(value, style = gbaText(), modifier = Modifier.widthIn(min = 56.dp))
            Step(left = false) { row.step(1) }
        }
    }
}

/** ◀ o ▶ con zona táctil de 44 dp que se anuncia con el valor, no por separado. */
@Composable
private fun Step(left: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clearAndSetSemantics {}
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { PixelArrow(GbaInk, down = false, Modifier.size(10.dp, 14.dp).rotate(if (left) 180f else 0f)) }
}

@Composable
private fun ServerEditor(server: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(server) }
    var bad by remember { mutableStateOf(false) }
    GbaWindow(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("SERVIDOR", style = gbaText())
            GbaTextField(
                value = text,
                onValueChange = { text = it; bad = false },
                modifier = Modifier.fillMaxWidth().testTag("serverField"),
                contentDescription = "Dirección del servidor",
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                textStyle = TextStyle(fontFamily = EmeraldFont, fontSize = 18.sp, color = Ink),
            )
            Text(if (bad) "La dirección debe ser http o https." else "Cambiar el servidor cierra la sesión.",
                style = TextStyle(fontFamily = EmeraldFont, fontSize = 14.sp, color = Ink))
        }
    }
    ChoiceMenu(listOf("GUARDAR", "CANCELAR"), {
        if (it == 1) onCancel() else if (validServer(text)) onSave(text.trim().trimEnd('/')) else bad = true
    })
}
