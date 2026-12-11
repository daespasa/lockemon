package dev.lockemon.game.assist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.lockemon.data.GameOptions
import dev.lockemon.gen3.Stats
import dev.lockemon.ui.gba.GbaDivider
import dev.lockemon.ui.gba.GbaTextField
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.theme.Ink
import dev.lockemon.ui.gba.RoomAction
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.SmallTabs
import dev.lockemon.ui.gba.gbaText
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class AssistPage { MENU, TYPES, ROUTE, SPECIES }

internal data class RouteDisplay(val name: String, val live: Boolean)

@Composable
internal fun GameAssistantDialog(
    page: AssistPage,
    assistant: GameAssistantData,
    options: GameOptions,
    liveSupported: Boolean,
    route: RouteDisplay?,
    snapshot: RouteSave,
    onPage: (AssistPage) -> Unit,
    onChange: ((GameOptions) -> GameOptions) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose) {
        GbaWindow(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val title = when (page) {
                    AssistPage.MENU -> "ASISTENTE"
                    AssistPage.TYPES -> "TABLA DE TIPOS"
                    AssistPage.ROUTE -> "FICHA DE RUTA"
                    AssistPage.SPECIES -> "CONSULTAR POKÉMON"
                }
                Text(title, style = gbaText(), modifier = Modifier.semantics { heading() })
                val scroll = key(page) { rememberScrollState() }
                Column(Modifier.weight(1f, fill = false).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (page) {
                        AssistPage.MENU -> {
                            RoomAction("TABLA DE TIPOS", "assist-types", { onPage(AssistPage.TYPES) }, Modifier.fillMaxWidth())
                            RoomAction("FICHA DE RUTA", "assist-route", { onPage(AssistPage.ROUTE) }, Modifier.fillMaxWidth())
                            RoomAction("CONSULTAR POKÉMON", "assist-species", { onPage(AssistPage.SPECIES) }, Modifier.fillMaxWidth())
                            if (liveSupported) {
                                AssistToggle("Ficha en combate", options.battleAssist, "assist-battle") {
                                    onChange { it.copy(battleAssist = !it.battleAssist) }
                                }
                                if (options.battleAssist) {
                                    AssistToggle("Valores de combate", options.battleValues, "assist-values") {
                                        onChange { it.copy(battleValues = !it.battleValues) }
                                    }
                                }
                            } else {
                                Text("La ficha en vivo está disponible para Esmeralda en inglés (BPEE).",
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                            AssistToggle("Zona en pantalla", options.routeAssist, "assist-overlay-route") {
                                onChange { it.copy(routeAssist = !it.routeAssist) }
                            }
                        }
                        AssistPage.TYPES -> TypeChartPane()
                        AssistPage.ROUTE -> RoutePane(assistant, options, route, snapshot, onChange)
                        AssistPage.SPECIES -> SpeciesPane(assistant)
                    }
                }
                RoomAction(if (page == AssistPage.MENU) "CERRAR" else "VOLVER", "assist-back",
                    { if (page == AssistPage.MENU) onClose() else onPage(AssistPage.MENU) }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AssistToggle(label: String, value: Boolean, tag: String, onClick: () -> Unit) {
    Text("$label · ${if (value) "Sí" else "No"}", style = gbaText(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
            .toggleable(value = value, role = Role.Switch, onValueChange = { onClick() })
            .wrapContentHeight(Alignment.CenterVertically))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChartPane() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var primary by rememberSaveable { mutableStateOf(BattleType.FIRE) }
    var secondary by rememberSaveable { mutableStateOf<BattleType?>(null) }
    Text("Generaciones III a V. Multiplicadores por tipo.", style = MaterialTheme.typography.bodyMedium)
    SmallTabs(listOf("ATAQUE", "DEFENSA"), mode, Section.PARTIDA.color, { "assist-mode-$it" }) { mode = it }
    Text(if (mode == 0) "Tipo del ataque" else "Primer tipo del defensor", style = gbaText())
    TypeChoices(primary, "primary") {
        primary = requireNotNull(it)
        if (secondary == it) secondary = null
    }
    if (mode == 1) {
        Text("Segundo tipo del defensor", style = gbaText())
        TypeChoices(secondary, "secondary", listOf(null) + BattleType.entries.filter { it != primary }) { secondary = it }
    }
    GbaDivider()
    val results = BattleType.entries.groupBy { type ->
        if (mode == 0) TypeChart.quarters(primary, listOf(type)) else TypeChart.quarters(type, listOfNotNull(primary, secondary))
    }
    Text(if (mode == 0) "Daño según el tipo rival" else "Daño que recibe cada ataque", style = gbaText())
    for ((value, types) in results.toSortedMap(compareByDescending { it })) {
        Text("${TypeChart.label(value)}  ${types.joinToString { it.label }}",
            color = Ink.inkSoft, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("assist-effectiveness-$value"))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChoices(
    selected: BattleType?,
    section: String,
    entries: List<BattleType?> = BattleType.entries,
    onChoose: (BattleType?) -> Unit,
) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (type in entries) {
            Text((type?.label ?: "Sin segundo tipo") + if (selected == type) " ✓" else "", style = gbaText(),
                modifier = Modifier.testTag(type?.let { "assist-$section-${it.name.lowercase()}" } ?: "assist-single-type")
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .selectable(selected = selected == type, role = Role.RadioButton, onClick = { onChoose(type) })
                    .wrapContentHeight(Alignment.CenterVertically))
        }
    }
}

@Composable
private fun SpeciesPane(assistant: GameAssistantData) {
    var search by rememberSaveable { mutableStateOf("") }
    val entries = remember(assistant.catalog) { assistant.catalog.allSpecies().sortedBy { it.nationalId } }
    val key = placeKey(search)
    val matches = remember(key, entries) {
        if (key.isEmpty()) emptyList() else entries.asSequence().filter {
            placeKey(it.nameEs).contains(key) || placeKey(it.nameEn).contains(key) || it.nationalId.toString() == key
        }.take(12).toList()
    }
    GbaTextField(search, { search = it.take(30) }, Modifier.fillMaxWidth().testTag("assist-species-name"),
        placeholder = "Nombre o número", contentDescription = "Buscar Pokémon", singleLine = true)
    if (key.isNotEmpty() && matches.isEmpty()) Text("Sin coincidencias", style = MaterialTheme.typography.bodyMedium)
    for (species in matches) {
        val types = species.types.mapNotNull(BattleType::fromGameName)
        GbaDivider()
        Text("${species.nameEs} · ${types.joinToString("/") { it.label }}", style = gbaText())
        species.base?.let { Text("Base: ${statsText(it)}", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun RoutePane(
    assistant: GameAssistantData,
    options: GameOptions,
    route: RouteDisplay?,
    snapshot: RouteSave,
    onChange: ((GameOptions) -> GameOptions) -> Unit,
) {
    var manualRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var chooseRoute by rememberSaveable { mutableStateOf(false) }
    var zoneQuery by rememberSaveable { mutableStateOf("") }
    val version = assistant.encounterEdition
    val context = LocalContext.current
    val guideResult by key(version, options.encounterSpoilers) {
        produceState<Result<EncounterGuide>?>(null) {
            if (version != null && options.encounterSpoilers) {
                value = withContext(Dispatchers.IO) {
                    try {
                        Result.success(context.assets.open("gamedata/encounters.tsv").bufferedReader().useLines {
                            EncounterGuide.read(it, version)
                        })
                    } catch (e: IOException) {
                        Result.failure(e)
                    }
                }
            }
        }
    }
    val place = manualRoute ?: route?.name
    Text(place ?: "Zona sin identificar", style = gbaText())
    if (manualRoute == null && route != null) {
        Text(if (route.live) "Zona actual" else "Zona del último guardado", style = MaterialTheme.typography.bodyMedium)
    }
    val caught = place?.let { assistant.captured(it, snapshot) }
    val status = when {
        !assistant.hasCaptureRule -> "La sala permite más de una captura por ruta."
        caught == true -> "Captura registrada"
        caught == false -> "Sin captura registrada"
        else -> "Sin estado de captura para esta zona"
    }
    Text(status, style = MaterialTheme.typography.bodyMedium)
    if (version == null) {
        Text("Sin catálogo de encuentros para esta variante.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    AssistToggle("Encuentros posibles", options.encounterSpoilers, "assist-spoilers") {
        onChange { it.copy(encounterSpoilers = !it.encounterSpoilers) }
    }
    if (!options.encounterSpoilers) return
    val guide = guideResult?.getOrNull()
    if (guide == null) {
        Text(if (guideResult == null) "Cargando encuentros…" else "No se pudo leer el catálogo.",
            style = MaterialTheme.typography.bodyMedium)
        return
    }
    if (guide.hasZones) {
        RoomAction(if (chooseRoute) "OCULTAR LISTA DE ZONAS" else "ELEGIR ZONA", "assist-pick-route",
            { chooseRoute = !chooseRoute }, Modifier.fillMaxWidth())
        if (chooseRoute) {
            if (route != null) RoomAction("VOLVER A MI ZONA", "assist-use-current", {
                manualRoute = null
                chooseRoute = false
            }, Modifier.fillMaxWidth())
            GbaTextField(zoneQuery, { zoneQuery = it.take(50) }, Modifier.fillMaxWidth(),
                placeholder = "Buscar zona", contentDescription = "Buscar zona", singleLine = true)
            val places = remember(guide, zoneQuery) { guide.matchingZones(zoneQuery) }
            if (places.isEmpty()) Text("Sin coincidencias", style = MaterialTheme.typography.bodyMedium)
            for (name in places) {
                RoomAction(name, "assist-pick-${placeKey(name).replace(' ', '-')}", {
                    manualRoute = name
                    chooseRoute = false
                }, Modifier.fillMaxWidth())
            }
        }
    }
    val groups = place?.let(guide::at).orEmpty()
    if (groups.isEmpty() && place != null) Text("Sin encuentros en el catálogo para esta zona.", style = MaterialTheme.typography.bodyMedium)
    val species = remember(assistant.catalog) { assistant.catalog.allSpecies().associateBy { it.nationalId } }
    for (group in groups) {
        GbaDivider()
        Text(methodLabel(group.method), style = gbaText())
        for (entry in group.pokemon) {
            val name = species[entry.species]?.nameEs ?: "Pokémon ${entry.species}"
            val level = if (entry.minLevel == entry.maxLevel) "${entry.minLevel}" else "${entry.minLevel}–${entry.maxLevel}"
            Text("$name · Nv $level", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun methodLabel(method: String): String = when (method) {
    "walk" -> "Hierba y suelo"
    "surf" -> "Surf"
    "old-rod" -> "Caña vieja"
    "good-rod" -> "Caña buena"
    "super-rod" -> "Supercaña"
    "dark-grass" -> "Hierba oscura"
    "shaking-grass" -> "Hierba que se agita"
    "rippling-surf" -> "Remolinos al usar Surf"
    "rippling-fishing" -> "Pesca en remolinos"
    "rock-smash" -> "Golpe Roca"
    "gift" -> "Regalo"
    else -> method.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
internal fun GameAssistantStrip(
    assistant: GameAssistantData,
    battle: LiveGameInfo?,
    route: RouteDisplay?,
    options: GameOptions,
) {
    val opponents = if (options.battleAssist) battle?.opponents.orEmpty().mapNotNull { opponent ->
        assistant.catalog.species(opponent.species)?.let { opponent to it }
    } else emptyList()
    val showRoute = options.routeAssist && route != null
    if (opponents.isEmpty() && !showRoute) return
    GbaWindow(modifier = Modifier.fillMaxWidth().windowInsetsPadding(
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ).padding(horizontal = 8.dp).testTag("assist-overlay")) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (showRoute && route != null) Text(
                if (route.live) route.name else "${route.name} · Último guardado",
                style = MaterialTheme.typography.bodySmall,
            )
            for ((opponent, species) in opponents) {
                val origin = if (battle?.trainerBattle == true) "Rival" else "Salvaje"
                Text("$origin · ${species.nameEs} · Nv ${opponent.level} · ${opponent.types.joinToString("/") { it.label }}",
                    style = MaterialTheme.typography.bodyMedium)
                species.base?.let { Text("Base: ${statsText(it)}", style = MaterialTheme.typography.bodySmall) }
                if (options.battleValues) Text("PS ${opponent.currentHp}/${opponent.stats.hp} · Sin modificadores: ${statsText(opponent.stats)}",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun statsText(stats: Stats) =
    "PS ${stats.hp} · Atq ${stats.atk} · Def ${stats.def} · Vel ${stats.spe} · At. Esp. ${stats.spa} · Def. Esp. ${stats.spd}"
