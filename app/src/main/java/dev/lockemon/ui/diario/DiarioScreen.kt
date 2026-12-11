package dev.lockemon.ui.diario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.RoomMode
import dev.lockemon.data.access
import dev.lockemon.data.*
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.partida.DeathLine
import dev.lockemon.ui.partida.PokemonLine
import dev.lockemon.ui.partida.typeLabel
import dev.lockemon.ui.sala.prizeNames
import dev.lockemon.ui.sala.RoomTopBar
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.*

import dev.lockemon.game.ndsEdition
import dev.lockemon.nds.Gen4Game
import dev.lockemon.nds.Gen5Game
import dev.lockemon.nds.NdsGame

private val NdsGame.gymCaps: List<Int>
    get() = when (this) {
        Gen4Game.DP -> listOf(14, 22, 30, 30, 36, 39, 42, 49)
        Gen4Game.PT -> listOf(14, 22, 26, 32, 37, 41, 44, 50)
        Gen4Game.HGSS -> listOf(13, 17, 19, 25, 31, 35, 34, 41, 53, 55, 56, 54, 50, 54, 59, 60)
        Gen5Game.BW -> listOf(14, 20, 23, 27, 31, 35, 39, 43)
        Gen5Game.B2W2 -> listOf(13, 18, 24, 30, 33, 39, 48, 51)
    }

private val emeraldCaps = listOf(15, 19, 24, 29, 31, 33, 42, 46)
private val rubySapphireCaps = listOf(15, 18, 23, 28, 31, 33, 42, 43)
private val kantoCaps = listOf(14, 21, 24, 29, 43, 43, 47, 50)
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
    avatar: String = "boy",
    onMyProfile: (() -> Unit)? = null,
    onRewards: (() -> Unit)? = null,
    onReact: ((EventDto, ReactionKind, Boolean) -> Unit)? = null,
    onPlay: () -> Unit,
) {
    val reactionsByEvent = remember(state.reactions) { state.reactions?.groupBy(EventReaction::event) }
    val viewer = state.members.firstOrNull { it.isMe }?.userId
    val line: @Composable (EventDto, Boolean) -> Unit = { event, showDate ->
        EventLine(event, state.members, data, showDate)
        if (event.kind in REACTION_EVENTS && reactionsByEvent != null && viewer != null && onReact != null) {
            ReactionRow(event, reactionsByEvent[event.id].orEmpty(), viewer, onReact)
        }
    }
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
    val nds = ndsEdition(state.room.game)?.game
    val hasEmeraldMap = nds == null && state.room.gameVersion in setOf(GameVersion.EMERALD_ES, GameVersion.EMERALD_EN, GameVersion.EMERALD)
    val caps = nds?.gymCaps ?: when (state.room.gameVersion) {
        GameVersion.RUBY, GameVersion.SAPPHIRE -> rubySapphireCaps
        GameVersion.FIRE_RED, GameVersion.LEAF_GREEN -> kantoCaps
        else -> emeraldCaps
    }
    val maxBadges = caps.size
    val location = mine?.summary?.takeIf { hasEmeraldMap || nds != null }?.let { data.locationName(it.mapGroup, it.mapNum) }
    val feed = remember(state.events, today) { state.events.partition { localTime(it.created)?.toLocalDate() == today } }
    val positions = remember(state.room.id) { mutableMapOf<String, Pair<Float, Float>>() }
    SideEffect {
        state.members.forEach { trainer ->
            pinTile(trainer.summary, data, positions[trainer.memberId])?.let { positions[trainer.memberId] = it }
        }
    }
    var mapOpen by rememberSaveable(state.room.id) { mutableStateOf(true) }
    var trainersOpen by rememberSaveable(state.room.id) { mutableStateOf(false) }
    var todayOpen by rememberSaveable(state.room.id) { mutableStateOf(true) }
    var historyOpen by rememberSaveable(state.room.id) { mutableStateOf(false) }
    var fullFeed by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    val day = start?.let { "Día ${ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) + 1}" }
    Column(Modifier.fillMaxSize().background(GbaMenuSky)) {
        RoomTopBar(state.room, avatar, onRooms, onOptions, onMyProfile,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), detail = day) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomAction("JUGAR", "menu-play", onPlay, Modifier.weight(1f).fillMaxHeight(),
                    tone = if (state.room.finished) Color.White else Color(0xFFA8D68E),
                    icon = { PixelArrow(GbaInk, down = false, Modifier.size(10.dp, 12.dp)) })
                if (state.room.access == RoomMode.PRIVATE && state.room.inviteCode.isNotBlank()) {
                    RoomAction("COMPARTIR", "tag-code", onShareCode, Modifier.weight(1f).fillMaxHeight(),
                        tone = Color(0xFFF8D030), detail = state.room.inviteCode,
                        icon = { ShareGlyph() })
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize().testTag("diario-content"), contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.room.result?.takeIf { state.room.finished }?.let { result ->
                item("result") { LockeResult(result, state.members) }
            }
            item("menu") {
                val cap = state.room.rules?.levelCap
                val leader = when {
                    state.room.finished -> "Locke terminado"
                    cap?.mode == "free" -> "Sin límite de nivel"
                    cap?.mode == "fixed" -> "Nivel máximo Nv ${cap.level}"
                    else -> caps.getOrNull(mine?.badges ?: 0)?.let {
                        if (nds == Gen4Game.HGSS && (mine?.badges ?: 0) >= 8) "Tope orientativo de Kanto Nv $it"
                        else "Próximo líder Nv $it"
                    } ?: "$maxBadges medallas"
                }
                val here = when {
                    mine?.eliminated == true -> "Has sido eliminado."
                    mine?.summary == null -> "Aún no has guardado."
                    location != null -> "Estás en $location"
                    else -> "Ubicación desconocida"
                }
                Column(Modifier.fillMaxWidth().background(Color(0xFFF5FAE9)).border(2.dp, GbaInk)
                    .padding(horizontal = 10.dp, vertical = 8.dp).testTag("status")) {
                    Text(here, style = gbaText())
                    Text(leader, style = MaterialTheme.typography.bodyMedium)
                }
                val spins = state.roulette.count { it.result == null }
                val gifts = mine?.pendingEdits ?: 0
                if (onRewards != null && (spins > 0 || gifts > 0)) {
                    Spacer(Modifier.height(6.dp))
                    val text = when {
                        spins > 0 && gifts > 0 -> "TIRADAS ($spins) Y RECOMPENSAS ($gifts)"
                        spins > 0 -> "TIRADAS PENDIENTES · $spins"
                        else -> "RECOMPENSAS PENDIENTES · $gifts"
                    }
                    RoomAction(text, "menu-roulette", onRewards, Modifier.fillMaxWidth(), tone = Color(0xFFF8DE85))
                }
            }
            item("today") {
                DiaryFold("HOY EN EL GRUPO", "today", todayOpen, { todayOpen = !todayOpen }, feed.first.size) {
                    if (feed.first.isEmpty()) Text("Sin actividad hoy", style = gbaText())
                    feed.first.take(3).forEach { line(it, false) }
                    if (feed.first.size > 3) RoomAction("VER TODA LA ACTIVIDAD", "full-today", { fullFeed = "today" })
                }
            }
            if (nds != null && mine != null) item("nds-routes") {
                RoomAction("VER RUTAS", "menu-routes", { routesFor = mine.memberId }, Modifier.fillMaxWidth())
            }
            if (hasEmeraldMap) item("map") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoomAction("MAPA DE HOENN", "toggle-map", { mapOpen = !mapOpen },
                        Modifier.weight(1f).semantics { stateDescription = if (mapOpen) "Abierto" else "Cerrado" },
                        icon = { PixelArrow(GbaInk, mapOpen, Modifier.size(9.dp, 12.dp)) })
                    if (mine != null) RoomAction("VER RUTAS", "menu-routes", { routesFor = mine.memberId }, Modifier.weight(1f))
                }
                if (mapOpen) SignWindow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    HoennMap(state.members, data, { selected = it.memberId }, lastPositions = positions)
                }
            }
            item("trainers") {
                DiaryFold("ENTRENADORES", "trainers", trainersOpen, { trainersOpen = !trainersOpen }, state.members.size) {
                    Trainers(state) { selected = it }
                }
            }
            if (feed.second.isNotEmpty()) item("earlier") {
                DiaryFold("DÍAS ANTERIORES", "earlier", historyOpen, { historyOpen = !historyOpen }, feed.second.size) {
                    feed.second.take(3).forEach { line(it, true) }
                    if (feed.second.size > 3) RoomAction("VER HISTORIAL", "full-earlier", { fullFeed = "earlier" })
                }
            }
        }
    }
    fullFeed?.let { section ->
        val earlier = section == "earlier"
        val events = if (earlier) feed.second else feed.first
        Dialog(onDismissRequest = { fullFeed = null }) {
            GbaWindow(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (earlier) "DÍAS ANTERIORES" else "ACTIVIDAD DE HOY", style = gbaText())
                    LazyColumn(Modifier.weight(1f, fill = false).testTag("activity-feed")) {
                        items(events, key = { it.id }) { line(it, earlier) }
                    }
                    RoomAction("CERRAR", "close-activity", { fullFeed = null })
                }
            }
        }
    }
    if (member != null && recipient == null) {
        ModalBottomSheet(onDismissRequest = { selected = null }, containerColor = Color.Transparent, dragHandle = null,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            GbaWindow(modifier = Modifier.fillMaxWidth().padding(8.dp)) { LazyColumn(Modifier.testTag("playerSheet"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                item("profile") {
                    Text(member.name, style = gbaText())
                    member.summary?.takeIf { hasEmeraldMap || nds != null }?.let { save ->
                        data.locationName(save.mapGroup, save.mapNum)?.let { Text(it, style = gbaText()) }
                    }
                    Text("${member.badges} de $maxBadges medallas", style = gbaText())
                    repeat(maxBadges / 8) { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            repeat(8) { i -> MedalBadge(i, got = row * 8 + i < member.badges, Modifier.size(30.dp)) }
                        }
                    }
                }
                item("routes") {
                    MenuWindow(buildList {
                        if (hasEmeraldMap || nds != null) add(MenuOption("VER RUTAS", "member-routes") {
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
                    TabCard("MUERTOS · ${member.deadPids.size}", Section.PARTIDA.color, Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        if (member.deadPids.isEmpty()) Text("Sin muertos registrados.", style = gbaText())
                        else member.deadPids.forEach { DeathLine(it, state.events, member, data) }
                    }
                }
            } }
        }
    }
    if (recipient != null && onGift != null) {
        GiftSheet(data, recipient.name.ifBlank { "Entrenador" }, { onGift(recipient.memberId, it) }, { givingTo = null })
    }
    if ((hasEmeraldMap || nds != null) && routeTrainer != null) RoutesDialog(routeTrainer, data) { routesFor = null }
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
        "duel_win" -> PixelIcons.cup to "$name ganó un duelo del torneo."
        "tournament_end" -> PixelIcons.cup to "$name ganó el torneo."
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

private val REACTION_EVENTS = setOf("capture", "death", "badge")

@Composable
private fun ReactionRow(
    event: EventDto,
    reactions: List<EventReaction>,
    viewer: String,
    onReact: (EventDto, ReactionKind, Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ReactionKind.entries.forEach { kind ->
            val sameKind = reactions.filter { it.kind == kind }
            val checked = sameKind.any { it.user == viewer }
            val count = sameKind.size
            RoomAction(
                "${kind.symbol} $count",
                "reaction-${event.id}-${kind.wire}",
                { onReact(event, kind, !checked) },
                Modifier.weight(1f).widthIn(min = 44.dp)
                    .drawWithContent {
                        drawContent()
                        if (checked) {
                            val y = size.height - 5.dp.toPx()
                            drawLine(GbaInk, Offset(8.dp.toPx(), y), Offset(size.width - 8.dp.toPx(), y), 2.dp.toPx())
                        }
                    }
                    .semantics {
                        stateDescription = "$count · ${if (checked) "Tu reacción" else "Sin tu reacción"}"
                    },
                tone = if (checked) Color(0xFFF8DE85) else Color.White,
                description = kind.label,
            )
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
    val maxBadges = ndsEdition(state.room.game)?.game?.gymCaps?.size ?: 8
    if (rules?.lives?.mode == "group") state.room.groupLives?.let {
        Text("Vidas del grupo: $it", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
    }
    state.members.forEach { m ->
        val color = runCatching { Color(android.graphics.Color.parseColor(m.color)) }.getOrDefault(Ink.route)
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("trainer-${m.memberId}")
            .clickable(onClickLabel = "Ver partida de ${m.name}", role = Role.Button) { onPlayer(m.memberId) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(color, CircleShape).border(1.5.dp, GbaInk, CircleShape))
            Text(m.name.ifBlank { "Entrenador" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text("${m.badges}/$maxBadges", style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { contentDescription = "${m.badges} de $maxBadges medallas" })
            m.lives?.takeIf { rules?.lives?.mode != "group" }?.let { left ->
                val total = maxOf(rules?.lives?.count ?: left, left)
                Text("♥".repeat(left) + "♡".repeat(total - left), color = Ink.alert,
                    modifier = Modifier.semantics { contentDescription = "$left vidas" })
            }
            if (m.eliminated) Text("Eliminado", color = Ink.alert,
                style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DiaryFold(
    title: String, tag: String, expanded: Boolean, toggle: () -> Unit, count: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Color(0xFFFAFAED)).border(2.dp, GbaInk).testTag("card-$title")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color(0xFFDCEAC0)).testTag("fold-$tag")
            .semantics { stateDescription = if (expanded) "Abierto" else "Cerrado" }
            .clickable(role = Role.Button, onClick = toggle).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelArrow(GbaInk, expanded, Modifier.size(10.dp, 13.dp))
            Text(title, style = gbaText(), modifier = Modifier.weight(1f))
            if (count > 0) Text(count.toString(), style = MaterialTheme.typography.bodyMedium)
        }
        if (expanded) Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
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
