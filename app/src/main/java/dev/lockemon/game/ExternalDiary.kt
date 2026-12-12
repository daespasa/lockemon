package dev.lockemon.game

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.*
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val generations = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX")

@Composable
private fun Announcement(message: String) {
    Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText())
}

@Composable
internal fun ExternalDiary(document: ConsoleDocument? = null, exit: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = remember { context.getSharedPreferences("external_diaries", Context.MODE_PRIVATE) }
    var gen by rememberSaveable { mutableIntStateOf(if (document == null) 8 else (document.generation ?: 0) - 1) }
    var title by rememberSaveable { mutableStateOf(document?.title.orEmpty()) }
    var seed by rememberSaveable { mutableStateOf(kotlin.random.Random.nextInt(1, Int.MAX_VALUE).toString()) }
    var active by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf("") }
    val id = active
    val modifier = Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding().imePadding().padding(12.dp)
    if (id == null) {
        BackHandler(onBack = exit)
        val existing = remember { prefs.all.keys.filter { it.startsWith("run/") }.sorted() }
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                GbaWindow {
                    Column {
                        Text("DIARIO EXTERNO", style = gbaText())
                        Text("Apunta lo que pasa en tu consola. El sorteo elige entre tus candidatos. No abre ni modifica la ROM.", style = gbaText())
                        GbaTextField(title, { if (it.length <= 32) title = it }, placeholder = "Nombre de partida", contentDescription = "Nombre de partida")
                        Text("Semilla del sorteo", style = gbaText())
                        GbaTextField(seed, { if (it.length <= 10 && it.all(Char::isDigit)) seed = it },
                            contentDescription = "Semilla del sorteo", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        if (error.isNotBlank()) Announcement(error)
                    }
                }
            }
            item {
                MenuWindow(listOf(
                    MenuOption("GENERACIÓN · ${generations.getOrNull(gen) ?: "ELEGIR"}", "generation") {
                        gen = when (document?.platform) {
                            "3DS" -> if (gen == 5) 6 else 5
                            "Switch" -> if (gen in 6..7) gen + 1 else 6
                            else -> (gen + 1) % generations.size
                        }
                    },
                    MenuOption("NUEVA PARTIDA", "create-run") {
                        val key = "run/${generations.getOrNull(gen)} · ${title.trim()}"
                        val number = seed.toIntOrNull()
                        error = when {
                            gen < 0 -> "Elige la generación de tu partida."
                            title.isBlank() || number == null || number <= 0 -> "Escribe un nombre y una semilla positiva."
                            prefs.contains(key) -> "Ya existe ese diario. Ábrelo en la lista."
                            else -> {
                                prefs.edit().putString(key, Json.encodeToString(ExternalRun(number))).apply()
                                active = key
                                ""
                            }
                        }
                    },
                    MenuOption("VOLVER", "diary-back", exit),
                ))
            }
            itemsIndexed(existing) { i, key ->
                MenuWindow(listOf(MenuOption("ABRIR · ${key.removePrefix("run/")}", "open-$i") { active = key }))
            }
        }
        return
    }
    BackHandler { active = null }
    fun load(key: String) = try {
        prefs.getString(key, null)?.let { Json.decodeFromString<ExternalRun>(it) }
    } catch (_: SerializationException) { null }
    var run by remember(id) { mutableStateOf(load(id)) }
    var previous by remember(id) { mutableStateOf(load("undo/$id")) }
    val current = run
    if (current == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            MenuWindow(buildList {
                previous?.let { backup ->
                    add(MenuOption("RECUPERAR COPIA", "restore-run") {
                        prefs.edit().putString(id, Json.encodeToString(backup)).remove("undo/$id").apply()
                        run = backup
                        previous = null
                    })
                }
                add(MenuOption("ARCHIVAR DIARIO ILEGIBLE", "archive") {
                    prefs.edit().putString("archive/${System.currentTimeMillis()}/$id", prefs.getString(id, null))
                        .remove(id).remove("undo/$id").apply()
                    active = null
                })
                add(MenuOption("VOLVER", "close-run") { active = null })
            })
        }
        return
    }
    var area by rememberSaveable(id) { mutableStateOf("") }
    var names by rememberSaveable(id) { mutableStateOf("") }
    var result by rememberSaveable(id) { mutableStateOf("") }
    var notice by rememberSaveable(id) { mutableStateOf("") }
    fun update(next: ExternalRun, undo: Boolean = false) {
        prefs.edit().putString(id, Json.encodeToString(next))
            .putString("undo/$id", if (undo) null else Json.encodeToString(current)).apply()
        previous = if (undo) null else current
        run = next
        notice = ""
    }
    fun record(value: String) {
        try {
            update(current.record(area, value))
            area = ""
            names = ""
            result = ""
        } catch (e: IllegalArgumentException) {
            notice = e.message ?: "Revisa los datos del encuentro."
        }
    }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            GbaWindow {
                Column {
                    Text(id.removePrefix("run/"), style = gbaText())
                    Text("Semilla ${current.seed} · Hitos ${current.milestones}", style = gbaText())
                    Text(Position.entries.joinToString(" · ") { p -> "${p.title} ${current.encounters.count { it.place == p }}" }, style = gbaText())
                    if (current.achievements.isNotEmpty()) {
                        Text("Logros · " + current.achievements.joinToString(" · "), style = gbaText())
                    }
                    RoomAction(if (current.uniqueNames) "NOMBRES ÚNICOS · SÍ" else "NOMBRES ÚNICOS · NO",
                        "unique-names", {
                            result = ""
                            update(current.copy(uniqueNames = !current.uniqueNames))
                        }, Modifier.fillMaxWidth(), detail = "Incluye caja y cementerio")
                    GbaTextField(area, { if (it.length <= 36) { area = it; result = "" } }, placeholder = "Zona", contentDescription = "Zona")
                    GbaTextField(names, { if (it.length <= 512) { names = it; result = "" } },
                        placeholder = "Nombre o lista con comas", contentDescription = "Captura o candidatos")
                    if (result.isNotEmpty()) Announcement("Sorteo · $result")
                    if (notice.isNotEmpty()) Announcement(notice)
                }
            }
        }
        item {
            MenuWindow(buildList {
                add(MenuOption("SORTEAR", "draw") {
                    try {
                        result = current.draw(area, names)
                        notice = ""
                    } catch (e: IllegalArgumentException) {
                        notice = e.message ?: "Revisa los candidatos."
                    }
                })
                add(MenuOption("CAPTURA", "capture") {
                    val value = result.ifBlank { names }
                    if (value.isBlank() || ',' in value) notice = "Escribe un nombre o sortea la lista."
                    else record(value)
                })
                add(MenuOption("INTENTO FALLIDO", "miss") { record("") })
                add(MenuOption("SUMAR HITO", "milestone") { update(current.copy(milestones = current.milestones + 1)) })
                previous?.let { add(MenuOption("DESHACER", "undo") { result = ""; update(it, undo = true) }) }
                add(MenuOption("VOLVER", "close-run") { active = null })
            })
        }
        itemsIndexed(current.encounters) { i, encounter ->
            GbaWindow {
                Column {
                    Text("${encounter.area} · ${encounter.place.title}", style = gbaText())
                    if (encounter.name.isNotBlank()) Text(encounter.name, style = gbaText())
                    if (encounter.place == Position.TEAM || encounter.place == Position.BOX) {
                        MenuWindow(buildList {
                            if (encounter.place == Position.TEAM) add(MenuOption("A LA CAJA", "box-$i") { update(current.move(i, Position.BOX)) })
                            else if (current.space) add(MenuOption("AL EQUIPO", "team-$i") { update(current.move(i, Position.TEAM)) })
                            add(MenuOption("AL CEMENTERIO", "dead-$i") { update(current.move(i, Position.DEAD)) })
                        })
                    }
                }
            }
        }
    }
}
