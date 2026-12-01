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
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.partida.DeathLine
import dev.lockemon.ui.partida.PokemonLine
import dev.lockemon.ui.partida.typeLabel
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
fun DiarioScreen(state: RoomState, data: GameData, onPlay: () -> Unit) {
    val mine = state.members.firstOrNull { it.isMe }
    var selected by rememberSaveable(state.room.id) { mutableStateOf<String?>(null) }
    val member = state.members.firstOrNull { it.memberId == selected }
    val today = LocalDate.now()
    // La creación de la sala inserta el primer evento joined en la misma transacción.
    val start = remember(state.events) { state.events.filter { it.kind == "joined" }.minOfOrNull { it.created }?.let(::localTime)?.toLocalDate() }
    val location = mine?.summary?.let { data.locationName(it.mapGroup, it.mapNum) }
    val feed = remember(state.events, today) { state.events.partition { localTime(it.created)?.toLocalDate() == today } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item("header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(state.room.name, style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
                    Text(start?.let { "Día ${ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) + 1}" } ?: "Diario",
                        style = MaterialTheme.typography.headlineLarge)
                }
                InkButton("Jugar", onPlay, primary = true)
            }
        }
        item("map") {
            ProgressMap(state.members) { selected = it.memberId }
            Row(Modifier.fillMaxWidth().background(Ink.ink).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(PixelIcons.map, null, Modifier.size(20.dp), tint = Ink.marker)
                Text(location?.let { "Estás en $it" } ?: if (mine?.summary == null) "Partida sin empezar" else "Ubicación desconocida",
                    Modifier.weight(1f).padding(horizontal = 8.dp), color = Ink.surface, style = MaterialTheme.typography.bodySmall)
                Text(caps.getOrNull(mine?.badges ?: 0)?.let { "Próximo líder Nv $it" } ?: "8 medallas",
                    color = Ink.marker, style = MaterialTheme.typography.labelSmall)
            }
        }
        item("today") { Text("Hoy en el grupo", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleLarge) }
        if (feed.first.isEmpty()) item("quiet") { Text("Sin actividad hoy", Modifier.padding(vertical = 10.dp), color = Ink.inkSoft) }
        items(feed.first, key = { "event-${it.id}" }) { EventLine(it, state.members, data) }
        if (feed.second.isNotEmpty()) item("earlier") { Text("Días anteriores", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium) }
        items(feed.second, key = { "event-${it.id}" }) { EventLine(it, state.members, data, showDate = true) }
    }
    if (member != null) {
        ModalBottomSheet(onDismissRequest = { selected = null }, containerColor = Ink.surface) {
            LazyColumn(Modifier.testTag("playerSheet"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                item("profile") {
                    Text(member.name, style = MaterialTheme.typography.headlineLarge)
                    Text("${member.badges} de 8 medallas", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(8) { i -> MedalBadge(i, got = i < member.badges, Modifier.size(30.dp)) }
                    }
                    Text("Equipo", style = MaterialTheme.typography.titleLarge)
                }
                val party = member.summary?.party.orEmpty()
                if (party.isEmpty()) item("empty") { Text("Partida sin empezar") }
                itemsIndexed(party, key = { i, m -> "party-$i-${m.pid}" }) { _, m -> PokemonLine(m, data) }
                item("losses") { Text("Bajas · ${member.deadPids.size}", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge) }
                itemsIndexed(member.deadPids, key = { i, pid -> "death-$i-$pid" }) { _, pid -> DeathLine(pid, state.events, member, data) }
            }
        }
    }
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
        "joined" -> PixelIcons.sala to "$name se unió a la sala."
        else -> return
    }
    Line {
        val time = localTime(event.created)
        Text(time?.format(DateTimeFormatter.ofPattern(if (showDate) "dd/MM" else "HH:mm")).orEmpty(),
            Modifier.width(45.dp), style = MaterialTheme.typography.bodySmall, color = Ink.inkSoft)
        Icon(icon, null, Modifier.size(21.dp), tint = if (event.kind == "death") Ink.alert else Ink.route)
        Column(Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp)) {
            Text(message)
            if (event.kind == "death") species?.types?.firstOrNull()?.let {
                Text(typeLabel(it), Modifier.background(Ink.note).padding(horizontal = 4.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
