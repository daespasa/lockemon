package dev.lockemon.ui.sala

import android.net.Uri
import androidx.activity.compose.BackHandler
import dev.lockemon.ui.title.OakPath
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.RoomDto
import dev.lockemon.data.gameVersion
import dev.lockemon.gen3.GameVersion
import dev.lockemon.data.RoomEmblem
import dev.lockemon.data.RoomMode
import dev.lockemon.data.RoomSetup
import dev.lockemon.data.access
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RoomState
import dev.lockemon.ui.gba.*
import dev.lockemon.data.platform
import dev.lockemon.data.Platform
import dev.lockemon.game.ndsEdition
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.nds.Gen5Edition
import dev.lockemon.ui.theme.ProfileShortcut


/** Alfabeto de los códigos de invitación del servidor. */
const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private const val NONE = 0
private const val JOIN = 1
private const val NAME = 2
private const val RULES = 3
private const val IDENTITY = 4
private const val PLATFORM = 5

/** Ficha de una sala. Solo lo que ya está en la caché local: la lista no hace una petición por sala. */
data class RoomCard(val room: RoomDto, val players: Int?, val badges: Int?, val playSeconds: Long?) {
    val time: String get() = playSeconds?.let { "%d:%02d".format(it / 3600, it / 60 % 60) } ?: "-:--"
    val gameName: String get() = if (room.platform == Platform.NDS) {
        when (ndsEdition(room.game)) {
            Gen4Edition.DIAMOND -> "Diamante"
            Gen4Edition.PEARL -> "Perla"
            Gen4Edition.PLATINUM -> "Platino"
            Gen4Edition.HEART_GOLD -> "Oro HeartGold"
            Gen4Edition.SOUL_SILVER -> "Plata SoulSilver"
            Gen5Edition.BLACK -> "Negro"
            Gen5Edition.WHITE -> "Blanco"
            Gen5Edition.BLACK_2 -> "Negro 2"
            Gen5Edition.WHITE_2 -> "Blanco 2"
            Gen5Edition.BOUNDLESS_BLACK_2 -> "Boundless Black 2"
            null -> "Nintendo DS"
        }
    } else when (room.gameVersion) {
        GameVersion.RUBY -> "Rubí"
        GameVersion.SAPPHIRE -> "Zafiro"
        GameVersion.FIRE_RED -> "Rojo Fuego"
        GameVersion.LEAF_GREEN -> "Verde Hoja"
        else -> "Esmeralda"
    }

    val description: String get() =
        "Sala ${room.name}, $gameName, jugadores ${players ?: "sin datos"}, medallas ${badges ?: "sin datos"}, tiempo $time"

    companion object {
        fun of(room: RoomDto, cached: RoomState?): RoomCard {
            val me = cached?.members?.firstOrNull { it.isMe }
            return RoomCard(room, cached?.members?.size, me?.badges, me?.summary?.playSeconds)
        }
    }
}

/**
 * Mis salas como CONTINUAR / NUEVA PARTIDA: una ventana por sala y, debajo, las acciones.
 * Cruceta y A, o tocar. «Unirse» y «Crear» piden el código o el nombre con el teclado del juego.
 */
@Composable
fun SalaPickerScreen(
    rooms: List<RoomCard>, busy: Boolean, onRoom: (String) -> Unit, onJoin: (String) -> Unit,
    onCreate: (RoomSetup, Uri, RulesChoice, Platform) -> Unit, onOptions: () -> Unit, onRetry: (() -> Unit)? = null,
    /** Lector de QR del sistema; null si el móvil no tiene Google Play. */
    onScan: (() -> Unit)? = null,
    onProfile: (() -> Unit)? = null,
    avatar: String = "boy",
    onWorld: (() -> Unit)? = null,
    guidedRoom: OakPath? = null, onGuidanceUsed: () -> Unit = {},
    helpSection: String? = null, closeHelp: () -> Unit = {},
) {
    var mode by rememberSaveable { mutableIntStateOf(NONE) }
    val audio = LocalMenuAudio.current
    var explanation by rememberSaveable { mutableStateOf<OakPath?>(null) }
    LaunchedEffect(guidedRoom) {
        if (guidedRoom != null) {
            explanation = guidedRoom
            mode = when (guidedRoom) {
                OakPath.CREATE -> NAME
                OakPath.JOIN -> JOIN
                else -> NONE
            }
            onGuidanceUsed()
        }
    }
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var cursor by rememberSaveable { mutableIntStateOf(0) }
    var rom by rememberSaveable { mutableStateOf("") }
    var selectedPlatform by rememberSaveable { mutableStateOf(Platform.GBA) }
    var roomMode by rememberSaveable { mutableStateOf(RoomMode.PRIVATE) }
    var emblem by rememberSaveable { mutableStateOf(RoomEmblem.LEAF) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { rom = uri.toString(); mode = RULES }
    }
    if (mode == IDENTITY) {
        RoomIdentityScreen("NUEVA PARTIDA", name.trim(), roomMode, emblem, onEmblem = { emblem = it },
            onBack = { mode = NAME }, onAccept = { mode = PLATFORM }, onMode = { roomMode = it })
        return
    }
    if (mode == PLATFORM) {
        BackHandler { mode = IDENTITY }
        Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp)) {
            MenuWindow(listOf(
                MenuOption("GAME BOY ADVANCE", "platform-gba") {
                    selectedPlatform = Platform.GBA
                    picker.launch(arrayOf("*/*"))
                },
                MenuOption("NINTENDO DS", "platform-nds") {
                    selectedPlatform = Platform.NDS
                    picker.launch(arrayOf("*/*"))
                },
                MenuOption("VOLVER", "platform-back") { mode = IDENTITY },
            ))
        }
        return
    }
    if (mode == RULES) {
        ReglamentoScreen(onChoose = { onCreate(RoomSetup(name.trim(), roomMode, emblem), Uri.parse(rom), it, selectedPlatform) },
            onBack = { mode = PLATFORM }, onChangeRom = { picker.launch(arrayOf("*/*")) },
            busy = busy, nds = selectedPlatform == Platform.NDS)
        return
    }
    val actions = buildList {
        if (onRetry != null) add("VOLVER A CARGAR" to onRetry)
        add("UNIRSE CON UN CÓDIGO" to { mode = JOIN })
        if (onScan != null) add("ESCANEAR UN QR" to onScan)
        add("CREAR SALA" to { mode = NAME })
        if (onWorld != null) add("EXPLORAR EL MUNDO" to onWorld)
        add("OPCIONES" to onOptions)
    }
    val profileIndex = rooms.size + actions.size
    val total = profileIndex + if (onProfile != null) 1 else 0
    // El cursor se guarda, pero la lista puede encoger (carga vacía, desaparece «VOLVER A CARGAR»).
    if (cursor >= total) cursor = total - 1
    fun activate(i: Int) {
        if (busy) return
        explanation = null
        audio?.play(Cue.ROOM)
        when {
            i < rooms.size -> onRoom(rooms[i].room.id)
            i == profileIndex -> onProfile?.invoke()
            else -> actions[i - rooms.size].second()
        }
    }
    BackHandler(enabled = mode != NONE) { mode = NONE }
    val focus = remember { FocusRequester() }
    LaunchedEffect(mode) { if (mode == NONE) focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (mode == NONE) Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).focusRequester(focus).focusable()
                .gbaKeys(
                    onUp = { if (mode == NONE) cursor = (cursor - 1).coerceAtLeast(0) },
                    onDown = { if (mode == NONE) cursor = (cursor + 1).coerceAtMost(total - 1) },
                    onA = { if (mode == NONE) activate(cursor) },
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (helpSection != null) {
                val hint = if (rooms.isEmpty()) "Necesitas una sala. Crea una o usa un código."
                    else "Elige una sala para que te enseñe $helpSection."
                RoomAction("OAK · $helpSection", "oak-picker", closeHelp, Modifier.fillMaxWidth(),
                    detail = "$hint Toca aquí para cerrar la ayuda.")
            }
            SignWindow(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("MIS SALAS", style = gbaText(), modifier = Modifier.weight(1f))
                    onProfile?.let { ProfileShortcut(avatar, it, active = cursor == profileIndex) }
                }
            }
            if (rooms.isEmpty()) {
                TextBox(Modifier.fillMaxWidth()) {
                    Text("Aún no estás en ninguna sala. Crea una o únete con un código.", style = gbaText())
                }
            }
            rooms.forEachIndexed { i, card ->
                Entry(i == cursor, "room-${card.room.id}", card.description, Modifier.fillMaxWidth(), { cursor = i; activate(i) }) {
                    GbaWindow(modifier = Modifier.weight(1f)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                RoomMark(RoomEmblem.from(card.room.emblem))
                                Text(card.room.name.uppercase(), style = gbaText())
                            }
                            Text(card.room.access.title, style = gbaText())
                            Text("JUEGO  ${card.gameName.uppercase()}", style = gbaText())
                            if (card.room.access != RoomMode.SOLO) Text("JUGADORES  ${card.players ?: "-"}", style = gbaText())
                            Text("MEDALLAS  ${card.badges ?: "-"}", style = gbaText())
                            Text("TIEMPO  ${card.time}", style = gbaText())
                        }
                    }
                }
            }
            GbaWindow(modifier = Modifier.fillMaxWidth()) {
                Column {
                    actions.forEachIndexed { j, (label, _) ->
                        val i = rooms.size + j
                        Entry(i == cursor, "action-$j", label, Modifier.fillMaxWidth().heightIn(min = 44.dp), { cursor = i; activate(i) }) {
                            Text(label, style = gbaText())
                        }
                    }
                }
            }
        }
        when (mode) {
            JOIN -> Entering(
                { GbaKeyboard(code, 6, { code = it }, { if (code.length == 6 && !busy) { onJoin(code); mode = NONE } },
                    alphabet = INVITE_ALPHABET, label = "Código") },
                "Introduce el código de invitación",
                oak = if (explanation == OakPath.JOIN) "Oak · Escribe los seis caracteres y pulsa FIN para entrar." else null) { mode = NONE }
            NAME -> Entering(
                { GbaKeyboard(name, 40, { name = it }, { if (name.isNotBlank()) mode = IDENTITY },
                    label = "Nombre de la sala", inlineDigits = true) },
                "Pon nombre a tu partida",
                step = "PASO 1/3 · NOMBRE DE LA SALA",
                oak = if (explanation == OakPath.CREATE) "Oak · Escribe el nombre y pulsa FIN. Luego elegirás la privacidad." else null) { mode = NONE }
        }
    }
}

/** Fila con cursor ▶ a la izquierda; tocarla (o A con el cursor encima) la activa. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Entry(
    active: Boolean, tag: String, description: String, modifier: Modifier, onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) bring.bringIntoView() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier.bringIntoViewRequester(bring).testTag(tag).semantics { contentDescription = description }
            .background(if (pressed) Color(0xFFFFF2C6) else Color.Transparent)
            .clickable(role = Role.Button, indication = null, interactionSource = interaction, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(14.dp, 16.dp).testTag(if (active) "cursor-$tag" else "nocursor-$tag")) {
            if (active) PixelArrow(GbaInk, down = false, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(8.dp))
        content()
    }
}

@Composable
private fun ColumnScope.Entering(keyboard: @Composable () -> Unit, hint: String, step: String? = null, oak: String? = null, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (step != null) Text(step, style = gbaText().copy(color = Color.Black))
        Text(hint, style = gbaText().copy(color = Color.Black))
        if (oak != null) Text(oak, style = gbaText().copy(color = Color.Black))
        Box(Modifier.weight(1f, fill = false).then(if (oak != null)
            Modifier.border(3.dp, Color(0xFFFFDA42)).padding(3.dp) else Modifier)) { keyboard() }
        Text("CANCELAR", style = gbaText().copy(color = Color.Black),
            modifier = Modifier.heightIn(min = 44.dp).wrapContentHeight(Alignment.CenterVertically)
                .clickable(role = Role.Button, onClick = onCancel).padding(horizontal = 8.dp))
    }
}
