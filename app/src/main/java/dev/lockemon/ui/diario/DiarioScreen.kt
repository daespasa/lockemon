package dev.lockemon.ui.diario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.partida.DeathLine
import dev.lockemon.ui.partida.PokemonLine
import dev.lockemon.ui.partida.typeLabel
import dev.lockemon.ui.sala.prizeNames
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.*

private val caps = listOf(15, 19, 24, 29, 31, 33, 42, 46)
private fun localTime(created: String) = runCatching {
    Instant.parse(created.replace(' ', 'T')).atZone(ZoneId.systemDefault())
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiarioScreen(
    state: RoomState, data: GameData,
    onRooms: () -> Unit = {}, onOptions: () -> Unit = {}, onShareCode: () -> Unit = {},
    /** Solo para admins: manda una recompensa a la partida de un jugador. */
    onGift: ((memberId: String, edit: SaveEdit) -> Unit)? = null,
    onProfile: ((String) -> Unit)? = null,
    onRoulette: (() -> Unit)? = null,
    onPlay: () -> Unit,
) {
    val mine = state.members.firstOrNull { it.isMe }
    var selected by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var routesFor by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    var givingTo by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    val member = state.members.firstOrNull { it.memberId == selected }
    val routeTrainer = state.members.firstOrNull { it.memberId == routesFor }
    val recipient = state.members.firstOrNull { it.memberId == givingTo }?.takeIf { onGift != null }
    val today = LocalDate.now()
    // La creación de la sala inserta el primer evento joined en la misma transacción.
    val start = remember(state.events) { state.events.filter { it.kind == "joined" }.minOfOrNull { it.created }?.let(::localTime)?.toLocalDate() }
    val location = mine?.summary?.let { data.locationName(it.mapGroup, it.mapNum) }
    val feed = remember(state.events, today) { state.events.partition { localTime(it.created)?.toLocalDate() == today } }
    LazyColumn(Modifier.fillMaxSize().background(GbaMenuSky), contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item("header") {
            SignWindow(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(state.room.name, style = gbaText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(start?.let { "Día ${ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) + 1}" } ?: "Diario",
                                style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        InfoTag(state.room.inviteCode, Modifier.testTag("tag-code")
                            .semantics { contentDescription = "Invitar con el código ${state.room.inviteCode}" },
                            icon = { ShareGlyph() }, onClick = onShareCode)
                    }
                    HoennMap(state.members, data, { selected = it.memberId })
                }
            }
        }
        state.room.result?.takeIf { state.room.finished }?.let { result -> item("result") { LockeResult(result, state.members) } }
        item("menu") {
            val leader = caps.getOrNull(mine?.badges ?: 0)?.let { "Próximo líder Nv $it" } ?: "8 medallas"
            val status = when {
                mine?.eliminated == true -> listOf("Has sido eliminado.")
                mine?.summary == null -> listOf("Aún no has guardado.", leader)
                else -> listOf(location?.let { "Estás en $it" } ?: "Ubicación desconocida", leader)
            }
            val menu = @Composable { m: Modifier ->
                MenuWindow(buildList {
                    add(MenuOption("JUGAR", "play", onPlay))
                    if (mine != null) add(MenuOption("VER RUTAS", "routes") { routesFor = mine.memberId })
                    if (onRoulette != null) {
                        val count = state.roulette.count { it.result == null }
                        add(MenuOption(if (count > 0) "RULETA · $count" else "RULETA", "roulette", onRoulette))
                    }
                    add(MenuOption("MIS SALAS", "rooms", onRooms))
                    add(MenuOption("OPCIONES", "options", onOptions))
                }, m)
            }
            val box = @Composable { m: Modifier -> TextBox(m.testTag("status")) { Column { status.forEach { Text(it, style = gbaText()) } } } }
            BoxWithConstraints {
                if (maxWidth < 380.dp || LocalDensity.current.fontScale > 1.15f) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    menu(Modifier); box(Modifier.fillMaxWidth())
                } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { menu(Modifier); box(Modifier.weight(1f)) }
            }
        }
        item("trainers") { Trainers(state) { selected = it } }
        // ponytail: cada ficha es un solo elemento; si el historial crece a cientos de eventos, partirlo en elementos perezosos.
        item("today") {
            TabCard("HOY EN EL GRUPO", Section.DIARIO.color, Modifier.fillMaxWidth()) {
                if (feed.first.isEmpty()) Text("Sin actividad hoy", style = gbaText())
                feed.first.forEach { EventLine(it, state.members, data) }
            }
        }
        if (feed.second.isNotEmpty()) item("earlier") {
            TabCard("DÍAS ANTERIORES", Section.DIARIO.color, Modifier.fillMaxWidth()) {
                feed.second.forEach { EventLine(it, state.members, data, showDate = true) }
            }
        }
    }
    if (member != null && recipient == null) {
        ModalBottomSheet(onDismissRequest = { selected = null }, containerColor = Color.Transparent, dragHandle = null,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            GbaWindow(modifier = Modifier.fillMaxWidth().padding(8.dp)) { LazyColumn(Modifier.testTag("playerSheet"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                item("profile") {
                    Text(member.name, style = gbaText())
                    member.summary?.let { save ->
                        data.locationName(save.mapGroup, save.mapNum)?.let { Text(it, style = gbaText()) }
                    }
                    Text("${member.badges} de 8 medallas", style = gbaText())
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(8) { i -> MedalBadge(i, got = i < member.badges, Modifier.size(30.dp)) }
                    }
                }
                item("routes") {
                    MenuWindow(buildList {
                        add(MenuOption("VER RUTAS", "member-routes") {
                            selected = null
                            routesFor = member.memberId
                        })
                        if (onProfile != null && member.userId.isNotBlank()) {
                            add(MenuOption("VER FICHA DE ENTRENADOR", "trainer-profile") {
                                selected = null
                                onProfile(member.userId)
                            })
                        }
                    })
                }
                if (onGift != null) item("gift") {
                    MenuWindow(listOf(MenuOption("DAR RECOMPENSA", "gift") { givingTo = member.memberId }),
                        Modifier.padding(bottom = 8.dp))
                }
                item("party") {
                    val party = member.summary?.party.orEmpty()
                    TabCard("EQUIPO", Section.DIARIO.color, Modifier.fillMaxWidth()) {
                        if (party.isEmpty()) Text("Partida sin empezar", style = gbaText())
                        var viewing by remember { mutableStateOf<dev.lockemon.gen3.Pokemon?>(null) }
                        viewing?.let { dev.lockemon.ui.partida.MonDialog(it, data) { viewing = null } }
                        party.forEach { PokemonLine(it, data) { viewing = it } }
                    }
                }
                item("losses") {
                    TabCard("BAJAS · ${member.deadPids.size}", Section.PARTIDA.color, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        member.deadPids.forEach { DeathLine(it, state.events, member, data) }
                    }
                }
            } }
        }
    }
    if (recipient != null && onGift != null) {
        GiftSheet(data, recipient.name.ifBlank { "Entrenador" }, { onGift(recipient.memberId, it) }, { givingTo = null })
    }
    if (routeTrainer != null) RoutesDialog(routeTrainer, data) { routesFor = null }
}

@Composable
private fun EventLine(event: EventDto, members: List<MemberView>, data: GameData, showDate: Boolean = false) {
    val name = members.firstOrNull { it.memberId == event.member }?.name?.ifBlank { null } ?: "Un entrenador"
    val species = event.payload["species"]?.jsonPrimitive?.intOrNull?.let(data::species)
    val speciesName = species?.nameEs ?: "Pokémon"
    val nickname = event.payload["nickname"]?.jsonPrimitive?.contentOrNull?.ifBlank { null } ?: speciesName
    val (icon, message) = when (event.kind) {
        "badge" -> PixelIcons.star to "$name consiguió la medalla ${event.payload["badge"]?.jsonPrimitive?.intOrNull ?: "?"}."
        "death" -> PixelIcons.grave to "$name perdió a $nickname ($speciesName)."
        "capture" -> PixelIcons.team to "$name capturó a $speciesName."
        "roulette" -> PixelIcons.star to "$name giró la ruleta: ${prizeNames[event.payload["prize"]?.jsonPrimitive?.contentOrNull] ?: "premio resuelto"}."
        "joined" -> PixelIcons.sala to "$name se unió a la sala."
        "life_lost" -> PixelIcons.minus to "$name pierde una vida. Le quedan ${event.payload["lives"]?.jsonPrimitive?.intOrNull ?: 0}."
        "eliminated" -> PixelIcons.close to "$name está fuera del locke."
        "hall_of_fame" -> PixelIcons.cup to "$name entra en el Salón de la Fama."
        "locke_end" -> PixelIcons.cup to (event.payload["winner"]?.jsonPrimitive?.contentOrNull?.ifBlank { null }
            ?.let { w -> members.firstOrNull { it.memberId == w }?.name?.ifBlank { null } }
            ?.let { "Se acabó el locke. Gana $it." } ?: "Se acabó el locke.")
        else -> return
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        val time = localTime(event.created)
        Text(time?.format(DateTimeFormatter.ofPattern(if (showDate) "dd/MM" else "HH:mm")).orEmpty(),
            Modifier.width(45.dp), style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
        Icon(icon, null, Modifier.size(21.dp), tint = if (event.kind in ALERT_KINDS) Ink.alert else Ink.route)
        Column(Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp)) {
            Text(message, style = gbaText())
            if (event.kind == "death") species?.types?.firstOrNull()?.let {
                Text(typeLabel(it), Modifier.background(Ink.note).padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private val ALERT_KINDS = setOf("death", "life_lost", "eliminated")

/** Locke terminado: ganador y clasificación, arriba del Diario. */
@Composable
private fun LockeResult(result: RoomResult, members: List<MemberView>) {
    fun name(id: String) = members.firstOrNull { it.memberId == id }?.name?.ifBlank { null } ?: "Un entrenador"
    GbaWindow(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("lockeResult")) {
        Column {
            Text(if (result.winner.isBlank()) "LOCKE TERMINADO" else "LOCKE TERMINADO · Gana ${name(result.winner)}", style = gbaText())
            result.ranking.sortedBy { it.place }.forEach { r ->
                Text("${r.place}. ${name(r.member)} · ${r.badges} medallas · ${r.deaths} muertos",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Una línea por entrenador con sus vidas (♥ quedan, ♡ perdidas) o «Eliminado». */
@Composable
private fun Trainers(state: RoomState, onPlayer: (String) -> Unit) {
    val rules = state.room.rules
    TabCard("ENTRENADORES", Section.DIARIO.color, Modifier.fillMaxWidth()) {
        if (rules?.lives?.mode == "group") state.room.groupLives?.let {
            Text("Vidas del grupo: $it", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
        state.members.forEach { m ->
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("trainer-${m.memberId}")
                .clickable(onClickLabel = "Ver partida de ${m.name}", role = Role.Button) { onPlayer(m.memberId) },
                verticalAlignment = Alignment.CenterVertically) {
                Text(m.name.ifBlank { "Entrenador" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                m.lives?.takeIf { rules?.lives?.mode != "group" }?.let { left ->
                    val total = maxOf(rules?.lives?.count ?: left, left)
                    Text("♥".repeat(left) + "♡".repeat(total - left), color = Ink.alert,
                        modifier = Modifier.semantics { contentDescription = "$left vidas" })
                }
                if (m.eliminated) Text("Eliminado", Modifier.padding(start = 8.dp), color = Ink.alert,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Icono de compartir en píxeles: tres nodos unidos. */
@Composable
private fun ShareGlyph() = Canvas(Modifier.size(18.dp)) {
    val c = Color(0xFF383838); val r = size.minDimension / 7
    val a = Offset(size.width - r, r); val b = Offset(r, size.height / 2); val d = Offset(size.width - r, size.height - r)
    drawLine(c, a, b, r * 0.8f); drawLine(c, b, d, r * 0.8f)
    listOf(a, b, d).forEach { drawCircle(c, r, it) }
}
