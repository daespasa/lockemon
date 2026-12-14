package dev.lockemon.game

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.gen3.EmeraldRandomizer
import dev.lockemon.ui.ajustes.NdsBiosDialog
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.sala.RandomPreset
import dev.lockemon.ui.title.OakHelp
import dev.lockemon.ui.title.OakStop
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.security.SecureRandom

internal enum class AdventureStyle(val label: String, val summary: String) {
    CLASSIC("CLÁSICA", "Juega sin cambios"),
    NUZLOCKE("NUZLOCKE", "Juego original con reglas de captura y bajas"),
    RANDOM("RANDOMLOCKE", "Encuentros al azar y reglas Nuzlocke"),
    CUSTOM("PERSONALIZADA", "Combina reglas, perfiles y semilla"),
}

internal data class LocalGame(val file: File, val code: String) {
    val record get() = "${file.name}:$code"
    val classic get() = code == "gb" || code == "gbc"
    fun save(root: File) = File(root, "local-saves/${file.name}.sav")

    companion object {
        fun restore(root: File, record: String?): LocalGame? {
            val name = record?.substringBefore(':') ?: return null
            val code = record.substringAfter(':')
            if (!name.matches(Regex("[a-f0-9]{40}[.](gb|gbc|gba|nds)"))) return null
            val file = File(root, "roms/$name")
            val valid = when (file.extension) {
                "nds" -> ndsEdition(code) != null
                "gba" -> dev.lockemon.gen3.GameVersion.fromGameCode(code) != null
                else -> file.extension == code
            }
            return if (valid && file.isFile) LocalGame(file, code) else null
        }
    }
}

internal val localPresets = listOf(RandomPreset.ROUTES, RandomPreset.LEAGUE, RandomPreset.CHAOS)

internal fun classicSettings(preset: RandomPreset) = ZxSettings.blank().apply {
    require(preset in localPresets)
    setStartersMod(false, false, true, false)
    setWildPokemonMod(false, false, true, false)
    setBlockWildLegendaries(true)
    setChangeImpossibleEvolutions(true)
    if (preset == RandomPreset.CHAOS) setTypesMod(false, true, false)
    else setWildPokemonRestrictionMod(false, true, false, false)
    if (preset != RandomPreset.ROUTES) {
        setTrainersMod(false, true, false, false, false, false)
        setTrainersBlockLegendaries(true)
        setTrainersUsePokemonOfSimilarStrength(preset != RandomPreset.CHAOS)
    }
}

internal data class RecentGame(val game: LocalGame, val variant: String, val nuzlocke: Boolean = false) {
    val label get() = "${game.code.uppercase()} · ${game.file.name.take(6)}"
}

internal fun favorites(prefs: SharedPreferences) = prefs.getStringSet("favorites", emptySet()).orEmpty().toSet()

private fun retained(items: List<RecentGame>, favorites: Set<String>) =
    items.distinctBy { it.game.record }.filterIndexed { index, item -> index < 12 || item.game.record in favorites }

internal fun toggleFavorite(prefs: SharedPreferences, items: List<RecentGame>, record: String): List<RecentGame> {
    val old = favorites(prefs).intersect(items.map { it.game.record }.toSet())
    val updated = if (record in old) old - record else old + record
    // Keep an unpinned game accessible until the next launch so the choice can be undone.
    prefs.edit().putStringSet("favorites", updated).apply()
    return items
}

internal fun recentGames(root: File, prefs: SharedPreferences): List<RecentGame> =
    (listOfNotNull(prefs.getString("last", null)) + prefs.getString("recent", "").orEmpty().split('|'))
        .distinct().mapNotNull { record ->
            LocalGame.restore(root, record)?.let {
                RecentGame(it, prefs.getString("variant:$record", "").orEmpty(), prefs.getBoolean("locke:$record", false))
            }
        }

internal fun rememberGame(prefs: SharedPreferences, items: List<RecentGame>, new: RecentGame): List<RecentGame> {
    val pinned = favorites(prefs).intersect(items.map { it.game.record }.toSet())
    val next = retained(listOf(new) + items, pinned)
    prefs.edit().putStringSet("favorites", pinned).putString("last", new.game.record).putString("recent", next.joinToString("|") { it.game.record })
        .putBoolean("locke:${new.game.record}", new.nuzlocke)
        .putString("variant:${new.game.record}", new.variant).also { editor ->
            items.filterNot { old -> next.any { it.game.record == old.game.record } }
                .forEach { editor.remove("variant:${it.game.record}").remove("duration:${it.game.record}").remove("locke:${it.game.record}").remove("losses:${it.game.record}") }
        }.apply()
    return next
}

private suspend fun openLocal(context: Context, uri: Uri, preset: RandomPreset, seed: Int): LocalGame {
    val importer = RomImporter(context)
    val source = when (val result = importer.import(uri, null, local = true)) {
        is ImportResult.Ok -> LocalGame(result.file, result.gameCode)
        ImportResult.NdsBiosRequired -> throw IllegalArgumentException("Configura tus BIOS de DS o usa un volcado sin cifrar.")
        else -> throw IllegalArgumentException("Elige un volcado original compatible de GB, GBC, GBA o DS.")
    }
    if (preset == RandomPreset.OFF) return source
    require(source.code != "boundless-b2") { "Para Boundless Black 2 elige Clásica." }
    val output = if (source.classic) {
        val settings = classicSettings(preset)
        importer.randomizeClassic(source.file, seed, settings.toString())
    } else {
        val hash = source.file.nameWithoutExtension
        val version = if (hash == EmeraldRandomizer.BASE_SHA1) 2 else 3
        importer.randomize(source.file, RoomRandomizer(seed, version = version, sourceSha1 = hash,
            settings = preset.settings().toString()))
    }
    return source.copy(file = output)
}

@Composable
internal fun LocalPlay(change: ((GameOptions) -> GameOptions) -> Unit, exit: () -> Unit, resume: Boolean = false, openLibrary: Boolean = false) {
    val context = LocalContext.current.applicationContext
    val prefs = remember { context.getSharedPreferences("local_play", Context.MODE_PRIVATE) }
    val options = LocalGameOptions.current
    val scope = rememberCoroutineScope()
    var recent by remember { mutableStateOf<List<RecentGame>?>(null) }
    LaunchedEffect(prefs) {
        recent = withContext(Dispatchers.IO) { recentGames(context.filesDir, prefs) }
    }
    var library by rememberSaveable { mutableStateOf(openLibrary) }
    var preset by rememberSaveable { mutableStateOf(RandomPreset.ROUTES) }
    var playing by rememberSaveable { mutableStateOf(resume) }
    var controls by remember { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var soundPanel by rememberSaveable { mutableStateOf(false) }
    var consoles by rememberSaveable { mutableStateOf(false) }
    var diary by rememberSaveable { mutableStateOf(false) }
    var bios by remember { mutableStateOf(false) }
    var style by rememberSaveable { mutableStateOf(AdventureStyle.CLASSIC) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val stop = dev.lockemon.ui.title.LocalOak.current?.stop
    LaunchedEffect(stop) {
        if (stop != null) {
            if (stop == OakStop.SEED || stop == OakStop.ADVANCED) style = AdventureStyle.RANDOM
            advanced = stop == OakStop.SEED
        }
    }
    var randomChoice by rememberSaveable { mutableStateOf(true) }
    var rulesChoice by rememberSaveable { mutableStateOf(false) }
    val random = style == AdventureStyle.RANDOM || style == AdventureStyle.CUSTOM && randomChoice
    val rules = style == AdventureStyle.NUZLOCKE || style == AdventureStyle.RANDOM || style == AdventureStyle.CUSTOM && rulesChoice
    var seed by rememberSaveable { mutableStateOf((SecureRandom().nextInt(Int.MAX_VALUE - 1) + 1).toString()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) scope.launch {
            busy = true
            error = ""
            try {
                val selected = if (random) preset else RandomPreset.OFF
                val number = if (random) requireNotNull(seed.toIntOrNull()) else 1
                val game = openLocal(context, uri, selected, number)
                val base = if (random) "${selected.title} $number" else "Original"
                val variant = if (rules) "Nuzlocke · $base" else base
                recent = rememberGame(prefs, recent.orEmpty(), RecentGame(game, variant, rules))
                playing = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error = "No se pudo leer o guardar el juego. Comprueba el espacio disponible."
            } catch (e: IllegalArgumentException) {
                error = e.message ?: "Edición incompatible."
            } catch (_: RuntimeException) {
                error = "No se pudo preparar esta edición. Prueba el modo Clásica."
            } finally {
                busy = false
            }
        }
    }
    val game = recent?.firstOrNull()?.game
    val editor = controls
    when {
        recent == null -> Box(Modifier.fillMaxSize().background(GbaMenuSky), contentAlignment = Alignment.Center) {
            GbaWindow { Text("Leyendo partidas…", style = gbaText()) }
        }
        library -> {
            fun closeLibrary() { if (openLibrary) exit() else library = false }
            BackHandler { closeLibrary() }
            val entries = recent.orEmpty()
            var pinned by remember { mutableStateOf(favorites(prefs)) }
            Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RoomAction("VOLVER", "library-back", ::closeLibrary, Modifier.fillMaxWidth())
                for (entry in entries.sortedByDescending { it.game.record in pinned }) {
                    val record = entry.game.record
                    val favorite = record in pinned
                    val system = entry.game.file.extension.uppercase()
                    key(record) {
                        TabCard(if (favorite) "$system · FAVORITA" else "$system · RECIENTE",
                            if (favorite) Section.PREMIOS.color else Section.TORNEOS.color, Modifier.fillMaxWidth()) {
                            RoomAction(entry.label, "open-$record", {
                                recent = rememberGame(prefs, entries, entry)
                                library = false
                                playing = true
                            }, Modifier.fillMaxWidth())
                            val elapsed = prefs.getLong("duration:$record", 0) / 60000
                            if (elapsed > 0) Text("Sesiones · ${elapsed / 60} h ${elapsed % 60} min", style = gbaText())
                            if (entry.variant.isNotBlank()) Text(entry.variant, style = gbaText())
                            if (entry.nuzlocke) Text("Bajas · ${prefs.getInt("losses:$record", 0)}", style = gbaText())
                            RoomAction(if (favorite) "QUITAR DE FAVORITOS" else "AÑADIR A FAVORITOS",
                                "favorite-$record", {
                                    recent = toggleFavorite(prefs, entries, record)
                                    pinned = favorites(prefs)
                                }, Modifier.fillMaxWidth(), description = (if (favorite) "Quitar de favoritos " else "Añadir a favoritos ") + entry.label)
                        }
                    }
                }
            }
        }
        consoles -> ConsoleLibrary { consoles = false }
        diary -> ExternalDiary { diary = false }
        editor != null -> {
            BackHandler { controls = null }
            PlayerConsole(editor == "nds", true, { controls = null }, change,
                { _, _ -> }, {}, {}, {}, {}, gb = editor == "gb") {}
        }
        playing && game != null -> Box(Modifier.fillMaxSize()) {
            if (!settings) SessionDuration(prefs, game.record)
            EmulatorScreen(game.file, game.save(context.filesDir), {
                if (resume) exit() else {
                    playing = false
                    library = openLibrary
                }
            },
                onSettings = { settings = true }, covered = settings, edition = ndsEdition(game.code),
                onSpeed = { change { it.copy(speed = nextSpeed(it.speed)) } }, onAssistOptions = change)
            if (settings && soundPanel) {
                dev.lockemon.ui.ajustes.SoundOptions(options, change) { soundPanel = false }
            } else if (settings) {
                BackHandler { settings = false }
                Box(Modifier.fillMaxSize().background(ConsoleBody), contentAlignment = Alignment.Center) {
                    val locke = recent?.firstOrNull()?.nuzlocke == true
                    var losses by remember(game.record) { mutableIntStateOf(prefs.getInt("losses:${game.record}", 0)) }
                    fun recordLoss(delta: Int) {
                        losses = (losses + delta).coerceIn(0, 9999)
                        prefs.edit().putInt("losses:${game.record}", losses).apply()
                    }
                    val tracking = if (locke) listOf(
                        MenuOption("BAJAS · $losses  (+1)", "loss") { recordLoss(1) },
                        MenuOption("CORREGIR BAJA", "undo-loss") { recordLoss(-1) },
                    ) else emptyList()
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
                        MenuWindow(tracking + listOf(
                            MenuOption("SONIDO", "sound") { soundPanel = true },
                            MenuOption("VIBRACIÓN · ${if (options.vibration) "SÍ" else "NO"}", "vibration") { change { it.copy(vibration = !it.vibration) } },
                            MenuOption("VELOCIDAD · ${options.speed}×", "speed") { change { it.copy(speed = nextSpeed(it.speed)) } },
                            MenuOption("VOLVER", "back") { settings = false },
                        ), requestFocusOnStart = true)
                    }
                }
            }
        }
        else -> {
            BackHandler { if (!busy) exit() }
            if (bios) NdsBiosDialog { bios = false }
            Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val wide = Modifier.fillMaxWidth()
                val focus = remember { FocusRequester() }
                LaunchedEffect(busy) { if (!busy && stop == null) focus.requestFocus() }
                TabCard("NUEVA AVENTURA", Section.TORNEOS.color, wide) {
                    Text("GB, GBC, GBA o DS. La misma ROM conserva su partida local.", style = gbaText())
                    AdventureStyle.entries.forEach { option ->
                        val active = option == style
                        RoomAction(option.label, "style-${option.name}", {
                            style = option
                            if (option == AdventureStyle.CUSTOM) advanced = true
                            error = ""
                        }, wide.padding(top = 5.dp).then(if (active) Modifier.focusRequester(focus) else Modifier)
                            .semantics { selected = active },
                            tone = if (active) Section.PREMIOS.color else androidx.compose.ui.graphics.Color.White,
                            detail = if (active) "Elegida · ${option.summary}" else null, enabled = !busy)
                    }
                    if (style == AdventureStyle.CUSTOM) {
                        RoomAction("AZAR · ${if (random) "SÍ" else "NO"}", "custom-random",
                            { randomChoice = !randomChoice }, wide, checked = random, enabled = !busy)
                        RoomAction("NUZLOCKE · ${if (rules) "SÍ" else "NO"}", "custom-rules",
                            { rulesChoice = !rulesChoice }, wide, checked = rules, enabled = !busy)
                    }
                    if (random) Text("${preset.title} · Semilla ${seed.ifEmpty { "pendiente" }}", style = gbaText())
                    if (rules) Text("Primer encuentro por zona. Retira a los debilitados. Anota las bajas en Pausa → Opciones. Reglas manuales.", style = gbaText())
                    if (!busy) RoomAction("ELEGIR ROM", "menu-rom", {
                        if (random && seed.isBlank()) {
                            advanced = true
                            error = "Escribe una semilla positiva."
                        } else picker.launch(arrayOf("*/*"))
                    }, wide.padding(top = 8.dp), tone = Section.TORNEOS.color,
                        detail = "Archivo de juego o ZIP con una sola ROM")
                }
                if (error.isNotEmpty() || busy) GbaWindow {
                    Text(if (busy) "Preparando el juego…" else error, Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }, style = gbaText())
                }
                if (!busy) {
                    OakHelp("rom", "¿QUÉ ARCHIVO ELIJO?", if (random)
                        "Usa la ROM original. La semilla es el número que decide los cambios. Repite juego, perfil y semilla para compartir el mismo reto."
                    else "Una ROM es una copia de tu juego. Elige un archivo GB, GBC, GBA o NDS. Para jugar en DS, si te pide la BIOS, abre Opciones avanzadas y busca BIOS DS.")
                    RoomAction(if (advanced) "OCULTAR OPCIONES" else "OPCIONES AVANZADAS", "advanced-local",
                        { advanced = !advanced }, wide)
                    if (advanced && random) {
                        GbaWindow {
                            Column {
                                RoomAction("PERFIL · ${preset.title.uppercase()}", "menu-preset", {
                                    preset = localPresets[(localPresets.indexOf(preset) + 1) % localPresets.size]
                                }, wide)
                                Text(when (preset) {
                                    RandomPreset.LEAGUE -> "Iniciales, encuentros y entrenadores. En GBA y DS también líderes temáticos, habilidades, movimientos, MT y objetos."
                                    RandomPreset.CHAOS -> "Iniciales, tipos, encuentros y entrenadores al azar. En GBA y DS también habilidades, evoluciones y tiendas compatibles."
                                    else -> "Iniciales y encuentros de fuerza similar. En GBA y DS cambian también los entrenadores, con evoluciones finales desde el nivel 40."
                                }, style = gbaText())
                                Text("Semilla", style = gbaText())
                                GbaTextField(seed, { next ->
                                    if (next.isEmpty() || next.length <= 10 && next.toIntOrNull()?.let { it > 0 } == true) seed = next
                                }, contentDescription = "Semilla", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                if (!busy) ChallengePanel(preset, seed) {
                                    preset = it.preset
                                    seed = it.seed.toString()
                                    error = ""
                                }
                            }
                        }
                    }
                    key(advanced) {
                        MenuWindow(buildList {
                            if (game != null) add(MenuOption("CONTINUAR · ${game.code.uppercase()}", "resume") { playing = true })
                            if (!recent.isNullOrEmpty()) add(MenuOption("RECIENTES", "recent") { library = true })
                            add(MenuOption("3DS Y SWITCH", "consoles") { consoles = true })
                            if (advanced) {
                                for (platform in listOf("gb", "gba", "nds")) {
                                    add(MenuOption("DISEÑO · ${platform.uppercase()}", platform) { controls = platform })
                                }
                                add(MenuOption("DIARIO EXTERNO", "diary") { diary = true })
                                add(MenuOption("BIOS DS", "bios") { bios = true })
                            }
                            add(MenuOption("VOLVER", "back", exit))
                        })
                    }
                }
            }
        }
    }
}

/** Foreground session duration, including the pause menu. */
@Composable
internal fun SessionDuration(prefs: SharedPreferences, record: String) {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, record) {
        var started: Long? = null
        fun save() {
            val start = started ?: return
            started = null
            val key = "duration:$record"
            val duration = android.os.SystemClock.elapsedRealtime() - start
            prefs.edit().putLong(key, prefs.getLong(key, 0) + duration).apply()
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> started = android.os.SystemClock.elapsedRealtime()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> save()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            save()
        }
    }
}
