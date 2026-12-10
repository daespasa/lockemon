package dev.lockemon.ui.entrenador

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.TrainerHistory
import dev.lockemon.data.TrainerProfile
import dev.lockemon.gen3.GameData
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.partida.typeLabel
import dev.lockemon.ui.theme.TrainerSprite
import java.time.LocalDate
import java.util.Locale
import kotlin.math.sqrt

private val TrainerColor = Color(0xFF7880A0)
private val Avatars = linkedMapOf(
    "boy" to "Bruno", "girl" to "Aura", "oak" to "Profesor Oak", "birch" to "Profesor Abedul",
    "youngster" to "Joven", "lass" to "Chica", "bugcatcher" to "Cazabichos", "hiker" to "Montañero",
    "fisherman" to "Pescador", "birdkeeper" to "Ornitólogo", "camper" to "Dominguero", "lady" to "Señorita",
    "battlegirl" to "Luchadora", "blackbelt" to "Karateka", "aromalady" to "Aromaterapeuta", "hexmaniac" to "Médium",
    "acetrainer" to "Entrenador Guay", "acetrainerf" to "Entrenadora Guay", "collector" to "Coleccionista",
    "dragontamer" to "Domadragones", "beauty" to "Modelo", "gentleman" to "Caballero",
)
private data class Scene(val name: String, val sky: Color, val horizon: Color, val ground: Color, val light: Color)
private val Banners = linkedMapOf(
    "grass" to Scene("Hierba alta", Color(0xFF72B8AF), Color(0xFF397E65), Color(0xFF204D39), Color(0xFFF9E58A)),
    "beach" to Scene("Costa", Color(0xFF7FC8D6), Color(0xFF3887B4), Color(0xFFBD9459), Color(0xFFFFEDB6)),
    "cave" to Scene("Cueva", Color(0xFF62536E), Color(0xFF403A5C), Color(0xFF302B44), Color(0xFFDEAA79)),
    "ash" to Scene("Sendero de ceniza", Color(0xFFD8B6AA), Color(0xFF947F91), Color(0xFF60576D), Color(0xFFF7D6AE)),
    "snow" to Scene("Nieve", Color(0xFF91ADCF), Color(0xFF668CAE), Color(0xFF406477), Color(0xFFE0F0FA)),
    "desert" to Scene("Desierto", Color(0xFFF0BE81), Color(0xFFB78857), Color(0xFF805741), Color(0xFFFFE6A3)),
    "night" to Scene("Noche", Color(0xFF313459), Color(0xFF45426F), Color(0xFF23243D), Color(0xFFDCD7AA)),
)
private val Classes = listOf("Joven", "Dominguero", "Entrenador", "Explorador", "Montañero", "Karateka", "Ninja",
    "Marinero", "Escolar", "Pokéfan", "Músico", "Científico", "Criapokémon", "Domadragones",
    "Entrenador Guay", "As del Frente", "Líder de Gimnasio",
    "Alto Mando", "Campeón")
private val Spanish = Locale.forLanguageTag("es-ES")

private fun titles(profile: TrainerProfile, data: GameData): Map<String, String> = buildMap {
    put("default", Classes[((trainerLevel(profile.points) - 1) / 2).coerceIn(Classes.indices)])
    fun count(type: String) = profile.captureSpecies.entries.sumOf { (species, count) ->
        if (type in data.species(species)?.types.orEmpty()) count else 0
    }
    if (count("bug") >= 10) put("bug", "Cazabichos")
    if (count("flying") >= 10) put("bird", "Ornitólogo")
    if (count("water") >= 10) put("water", "Pescador")
    if (profile.fullBox) put("collector", "Coleccionista")
    if (profile.deaths >= 20) put("medium", "Médium")
    if (profile.history.any { it.deaths == 0 }) put("survivor", "Superviviente")
}

internal fun trainerLevel(points: Int) = sqrt(points.coerceAtLeast(0) / 40.0).toInt() + 1

@Composable
fun TrainerScreen(
    profile: TrainerProfile?, data: GameData?, editable: Boolean, busy: Boolean, failed: Boolean,
    onRetry: () -> Unit, onSave: (String, String, String, () -> Unit) -> Unit, onClose: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var wrapped by rememberSaveable { mutableStateOf(false) }
    var year by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }
    val back = { if (editing) editing = false else if (wrapped) wrapped = false else onClose() }
    BackHandler(onBack = back)
    if (profile == null || data == null) {
        Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextBox(Modifier.fillMaxWidth()) { Text(if (failed) "No se pudo cargar la ficha." else "Cargando ficha…", style = gbaText()) }
            MenuWindow(buildList {
                if (failed) add(MenuOption("REINTENTAR", "retry-trainer", onRetry))
                add(MenuOption("VOLVER", "close-trainer", onClose))
            })
        }
        return
    }

    val titles = remember(profile, data) { titles(profile, data) }
    val activeAvatar = profile.avatar.takeIf(Avatars::containsKey) ?: "boy"
    val activeBanner = profile.banner.takeIf(Banners::containsKey) ?: "grass"
    val activeTitle = profile.title.takeIf(titles::containsKey) ?: "default"
    var avatar by rememberSaveable { mutableStateOf(activeAvatar) }
    var banner by rememberSaveable { mutableStateOf(activeBanner) }
    var title by rememberSaveable { mutableStateOf(activeTitle) }

    LazyColumn(Modifier.fillMaxSize().background(GbaMenuSky).padding(horizontal = 12.dp).testTag("trainer-card"),
        contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item("card") {
            SignWindow(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth().height(104.dp), contentAlignment = Alignment.BottomStart) {
                        Banner(if (editing) banner else activeBanner, Modifier.fillMaxSize())
                        TrainerSprite(if (editing) avatar else activeAvatar, sizeDp = 90)
                    }
                    Text(profile.name, style = gbaText())
                    Text("${titles.getValue(if (editing) title else activeTitle)} · Nv. ${trainerLevel(profile.points)}", style = gbaText())
                }
            }
        }
        if (editing) {
            item("edit") {
                GbaWindow(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pick("avatar", "AVATAR", Avatars, avatar) { avatar = it }
                        Pick("banner", "BANNER", Banners.mapValues { it.value.name }, banner) { banner = it }
                        Pick("title", "TÍTULO", titles, title) { title = it }
                        Text("BANNER", style = gbaText())
                        BannerPickerGrid(banner) { banner = it }
                        Text("AVATAR", style = gbaText())
                        AvatarPickerGrid(avatar) { avatar = it }
                    }
                }
            }
        } else if (wrapped) {
            val rows = profile.history.filter { it.finished.startsWith(year.toString()) }
            item("wrapped") {
                TabCard("RESUMEN DEL AÑO · $year", TrainerColor, Modifier.fillMaxWidth()) {
                    val years = (listOf(LocalDate.now().year) + profile.history.mapNotNull { it.finished.take(4).toIntOrNull() })
                        .distinct().sortedDescending().associate { it.toString() to it.toString() }
                    Pick("year", "AÑO", years, year.toString()) { year = it.toInt() }
                    if (rows.isEmpty()) Text("Todavía no hay lockes terminados este año.", style = gbaText())
                    else Wrapped(rows, data)
                }
            }
        } else {
            item("stats") {
                TabCard("ESTADÍSTICAS", TrainerColor, Modifier.fillMaxWidth()) {
                    Text("Lockes jugados · ${profile.history.size}", style = gbaText())
                    Text("Ganados · ${profile.won}", style = gbaText())
                    Text("Muertos de media · ${averageDeaths(profile.history)}", style = gbaText())
                    Text("Medallas totales · ${profile.badges}", style = gbaText())
                }
            }
        }
        item("actions") {
            MenuWindow(buildList {
                if (editing && !busy) add(MenuOption("GUARDAR FICHA", "save-trainer") {
                    onSave(avatar, banner, title) { editing = false }
                })
                if (!editing && !wrapped) {
                    if (editable) add(MenuOption("EDITAR FICHA", "edit-trainer") {
                        avatar = activeAvatar; banner = activeBanner; title = activeTitle; editing = true
                    })
                    add(MenuOption("RESUMEN ANUAL", "wrapped") { wrapped = true })
                }
                add(MenuOption("VOLVER", "close-trainer", back))
            })
        }
        if (!editing && !wrapped) {
            item("history") {
                if (profile.history.isEmpty()) TextBox(Modifier.fillMaxWidth()) {
                    Text("El historial se abre al terminar tu primer locke.", style = gbaText())
                } else Text("HISTORIAL", style = gbaText())
            }
            items(profile.history, key = { it.room }) { row ->
                TabCard(row.name, TrainerColor, Modifier.fillMaxWidth()) {
                    Text(if (row.winner) "Ganador" else "Puesto ${row.place}", style = gbaText())
                    Text("${row.badges} medallas · ${row.deaths} muertos · ${row.captures} capturas", style = gbaText())
                    if (row.team.isNotEmpty()) Text(row.team.mapNotNull { data.species(it)?.nameEs }.joinToString(", "), style = gbaText())
                }
            }
        }
    }
}

@Composable
private fun Pick(tag: String, label: String, options: Map<String, String>, value: String, onChange: (String) -> Unit) {
    val keys = options.keys.toList()
    val move: (Int) -> Unit = { step -> onChange(keys[(keys.indexOf(value).coerceAtLeast(0) + step).mod(keys.size)]) }
    OptionLine(OptionRow(tag, label, options[value] ?: "—", step = move, act = {}), false) { move(1) }
}

private fun averageDeaths(rows: List<TrainerHistory>) =
    if (rows.isEmpty()) "—" else String.format(Spanish, "%.1f", rows.map { it.deaths }.average())

@Composable
private fun Wrapped(rows: List<TrainerHistory>, data: GameData) {
    val usage = mutableMapOf<Int, Int>()
    rows.forEach { row -> row.usage.forEach { (species, count) -> usage[species] = (usage[species] ?: 0) + count } }
    val preferred = usage.maxByOrNull { it.value }?.key?.let(data::species)?.nameEs
    val moves = mutableMapOf<Int, Int>()
    rows.forEach { row -> row.moveUsage.forEach { (move, count) -> moves[move] = (moves[move] ?: 0) + count } }
    val mostLearned = moves.maxByOrNull { it.value }?.key?.let(data::move)?.nameEs
    val types = mutableMapOf<String, Int>()
    usage.forEach { (species, count) -> data.species(species)?.types.orEmpty().forEach { types[it] = (types[it] ?: 0) + count } }
    Text("Lockes · ${rows.size} · ${rows.count { it.winner }} ganados", style = gbaText())
    Text("Medallas · ${rows.sumOf { it.badges }}", style = gbaText())
    Text("Muertos · ${rows.sumOf { it.deaths }} · media ${averageDeaths(rows)}", style = gbaText())
    Text("Mejor racha sin muertos · ${rows.maxOf { it.bestStreak }} medallas", style = gbaText())
    if (preferred != null) Text("Más usado · $preferred", style = gbaText())
    if (mostLearned != null) Text("Movimiento más aprendido · $mostLearned", style = gbaText())
    types.maxByOrNull { it.value }?.let { Text("Tipo más usado · ${typeLabel(it.key)}", style = gbaText()) }
}

@Composable
private fun BannerPickerGrid(selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Banners.entries.toList().chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (id, scene) ->
                    val isSelected = id == selected
                    Box(
                        Modifier.weight(1f).height(44.dp)
                            .border(if (isSelected) 3.dp else 2.dp, if (isSelected) Color(0xFF176B57) else GbaInk)
                            .testTag("banner-pick-$id")
                            .semantics { contentDescription = scene.name }
                            .selectable(isSelected, role = Role.RadioButton) { onSelect(id) },
                    ) {
                        Banner(id, Modifier.fillMaxSize())
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AvatarPickerGrid(selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Avatars.entries.toList().chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (id, name) ->
                    val isSelected = id == selected
                    Box(
                        Modifier.weight(1f).heightIn(min = 52.dp)
                            .background(if (isSelected) Color(0xFFFFF2C6) else Color.White)
                            .border(if (isSelected) 3.dp else 2.dp, if (isSelected) Color(0xFF176B57) else GbaInk)
                            .testTag("avatar-pick-$id")
                            .semantics { contentDescription = name }
                            .selectable(isSelected, role = Role.RadioButton) { onSelect(id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        TrainerSprite(id, sizeDp = 44)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Miniaturas originales en una cuadrícula de 64 × 24. */
@Composable
private fun Banner(id: String, modifier: Modifier) {
    val scene = Banners.getValue(id)
    Canvas(modifier.clipToBounds()) {
        val x = size.width / 64f
        val y = size.height / 24f
        fun block(color: Color, left: Int, top: Int, width: Int, height: Int) {
            drawRect(color, Offset(left * x, top * y), Size(width * x, height * y))
        }
        fun peak(center: Int, top: Int, steps: Int, color: Color) {
            repeat(steps) { step -> block(color, center - step * 2, top + step * 2, 1 + step * 4, 2) }
        }
        drawRect(scene.sky)
        when (id) {
            "beach" -> {
                block(scene.light, 49, 3, 5, 6)
                block(scene.horizon, 0, 10, 64, 14)
                block(scene.ground, 0, 19, 64, 5)
                for (i in 0..7) block(scene.light, i * 8, 15 + i % 3, 5, 1)
            }
            "cave" -> {
                block(scene.ground, 0, 0, 64, 7)
                block(scene.ground, 0, 19, 64, 5)
                for (i in 0..9) {
                    block(scene.horizon, i * 7, 5, 3, 3 + i % 5)
                    block(scene.light, i * 7 + 4, 15 + i % 3, 2, 3)
                }
            }
            "snow", "ash" -> {
                peak(13, 9, 7, scene.horizon)
                peak(49, 4, 9, scene.ground)
                peak(49, 4, 4, scene.light)
                block(scene.horizon, 0, 21, 64, 3)
                for (i in 0..8) block(scene.light, i * 7 + 1, 2 + i * 3 % 16, 1, 1)
            }
            "night" -> {
                block(scene.light, 52, 4, 4, 4)
                for (i in 0..8) block(scene.light, i * 7 + 1, 2 + i * 7 % 10, 1, 1)
                block(scene.ground, 0, 18, 64, 6)
                block(scene.horizon, 31, 12, 16, 9)
                block(scene.ground, 30, 11, 18, 2)
                block(scene.light, 35, 15, 3, 3)
                block(scene.light, 42, 15, 3, 3)
            }
            "desert" -> {
                block(scene.light, 53, 3, 6, 6)
                peak(33, 12, 6, scene.horizon)
                block(scene.ground, 0, 20, 64, 4)
                block(scene.ground, 48, 12, 2, 10)
                block(scene.ground, 45, 16, 6, 2)
            }
            else -> {
                block(scene.light, 50, 3, 6, 6)
                peak(39, 8, 8, scene.horizon)
                block(scene.ground, 0, 18, 64, 6)
                for (i in 0..15) {
                    block(scene.ground, i * 4 + 1, 16 + i % 2, 2, 3)
                    block(scene.light.copy(alpha = 0.4f), i * 4 + 2, 19 + i % 4, 2, 1)
                }
            }
        }
    }
}
