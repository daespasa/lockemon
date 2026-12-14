package dev.lockemon.game

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.ajustes.EmulatorPicker
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.ui.gba.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION

private const val threeDsPreview = dev.lockemon.BuildConfig.THREE_DS_PREVIEW
private val canRunNro get() = dev.lockemon.BuildConfig.SWITCH_PREVIEW && android.os.Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

internal fun Context.inspect(uri: Uri): ConsoleDocument {
    require(uri.scheme == "content" && !uri.authority.isNullOrBlank() && uri.authority != "$packageName.roms")
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    val (name, size) = requireNotNull(contentResolver.query(uri, columns, null, null, null)).use {
        require(it.moveToFirst())
        val name = requireNotNull(it.getString(0))
        require(name.length in 1..255 && name.none { c -> c.isISOControl() || c in '\u202a'..'\u202e' })
        name to if (it.isNull(1)) null else it.getLong(1).takeIf { n -> n >= 0 }
    }
    return requireNotNull(contentResolver.openInputStream(uri)).use { inspectConsole(uri.toString(), name, size, it, allowNro = canRunNro) }
}

@Composable
internal fun ConsoleLibrary(exit: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val options = LocalGameOptions.current
    val prefs = remember { context.getSharedPreferences("console_documents", Context.MODE_PRIVATE) }
    val bridge = remember { ExternalEmulators(context) }
    val scope = rememberCoroutineScope()
    var documents by remember {
        mutableStateOf(Json.decodeFromString<List<ConsoleDocument>>(prefs.getString("library", null) ?: "[]"))
    }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var paldea by rememberSaveable { mutableStateOf(false) }
    var galar by rememberSaveable { mutableStateOf(false) }
    var mod by rememberSaveable { mutableStateOf(false) }
    var diary by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val current = documents.find { it.uri == selected }
    var output by remember(current) { mutableStateOf("") }
    val uri = current?.let { Uri.parse(it.uri) }
    var destination by remember(current) { mutableStateOf(current?.let { prefs.getString(it.platform, null) }) }
    fun save(items: List<ConsoleDocument>) {
        prefs.edit().putString("library", Json.encodeToString(items)).apply()
        documents = items
    }
    fun perform(message: String, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = message
            } finally {
                busy = false
            }
        }
    }
    val player = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_CANCELED) {
            error = if (clearCitraImage(context.cacheDir)) {
                "3DS se cerró inesperadamente. Puedes probar con un emulador externo."
            } else {
                "3DS se cerró y no pudo borrar la copia temporal. Limpia solo la caché de Lockemon."
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { result ->
        if (result != null) perform("Comprueba el formato y elige un archivo local que permita conservar el acceso.") {
            val item = withContext(Dispatchers.IO) { context.inspect(result) }
            context.contentResolver.takePersistableUriPermission(result, READ)
            save(listOf(item) + documents.filterNot { it.uri == item.uri })
            selected = item.uri
        }
    }
    if (current != null && uri != null && choosing) {
        EmulatorPicker(destination, {
            prefs.edit().putString(current.platform, it).apply()
            destination = it
            choosing = false
            error = ""
        }, uri) { choosing = false }
        return
    }
    if (galar || paldea) {
        SwitchModScreen(current?.galar, paldea) { galar = false; paldea = false }
        return
    }
    if (current != null && mod) {
        ThreeDsScreen(current) { mod = false }
        return
    }
    if (current != null && diary) {
        ExternalDiary(current) { diary = false }
        return
    }
    fun back() {
        if (busy) return
        error = ""
        if (current == null) exit() else selected = null
    }
    BackHandler { back() }
    key(current) {
        Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (canRunNro && (current == null || current.extension == "nro")) {
                TabCard("SWITCH · LABORATORIO", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
                    Text("NRO de consola hasta 192 KiB, sin recursos adjuntos. Aún sin juegos comerciales ni gráficos.", style = gbaText())
                    Text(current?.name ?: "Prueba de CPU · 3 + 2 + 1", style = gbaText())
                    RoomAction(if (current == null) "PROBAR SWITCH" else "EJECUTAR NRO", "run-nro", {
                        output = ""
                        perform("No se pudo leer o ejecutar el NRO. Comprueba el archivo.") {
                            val image = if (current == null) switchDemo() else withContext(Dispatchers.IO) {
                                require(current.matchesLink(context.inspect(requireNotNull(uri))))
                                requireNotNull(context.contentResolver.openInputStream(uri)).use { readNro(it, null) }
                            }
                            output = context.runSwitch(image, diagnostic = current == null)
                        }
                    }, Modifier.fillMaxWidth(), enabled = !busy)
                    if (output.isNotEmpty()) Text(output, Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                    }, style = gbaText())
                }
            }
            if (current == null || uri == null) {
                TabCard("3DS Y SWITCH", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
                    Text(if (threeDsPreview) "3DS en Lockemon está en pruebas en ARM64 con OpenGL ES 3.2. También puedes usar otra app para 3DS y Switch."
                        else "Para jugar a 3DS o Switch, vincula tu archivo y elige un emulador externo.", style = gbaText())
                    Text("3DS · CIA, 3DS, CCI, CXI\nSwitch · NSP, NSZ, XCI", style = gbaText())
                }
                RoomAction("VINCULAR ARCHIVO", "link", { picker.launch(arrayOf("*/*")) },
                    Modifier.fillMaxWidth(), enabled = !busy && documents.size < 32)
                if (documents.size >= 32) Text("Desvincula un archivo para añadir otro.", style = gbaText())
                ConsoleHelp()
                RoomAction("RANDOM SWITCH", "galar", { galar = true }, Modifier.fillMaxWidth(),
                    detail = "Espada y Escudo · iniciales", enabled = !busy)
                RoomAction("ENCUENTROS DE PALDEA", "paldea", { paldea = true }, Modifier.fillMaxWidth(),
                    detail = "Escarlata y Púrpura · tabla externa", enabled = !busy)
                documents.forEach { item ->
                    RoomAction(item.name, item.uri, { selected = item.uri; error = "" }, Modifier.fillMaxWidth(),
                        detail = "${item.platform} · ${item.kind}", enabled = !busy)
                }
            } else {
                val pkg = destination
                var target by remember(pkg, uri) { mutableStateOf<ExternalEmulators.Target?>(null) }
                var resolving by remember(pkg, uri) { mutableStateOf(pkg != null) }
                LaunchedEffect(pkg, uri) {
                    try {
                        target = pkg?.let { withContext(Dispatchers.IO) { bridge.target(it, uri) } }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: RuntimeException) {
                        error = "No se pudo consultar la app. Vuelve a elegir el emulador."
                    } finally {
                        resolving = false
                    }
                }
                if (threeDsPreview && current.playable3ds) {
                    val compatible = remember { context.canRunCitra() }
                    TabCard("3DS · EN PRUEBAS", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
                        Text(if (compatible) "Usa tu copia sin cifrar. Se prepara una imagen temporal. Guarda dentro del juego antes de salir. La partida queda en este móvil."
                            else "Para jugar dentro de Lockemon necesitas ARM64 y OpenGL ES 3.2. Puedes elegir otro emulador abajo.", style = gbaText())
                        if (compatible) RoomAction("JUGAR EN LOCKEMON", "play-3ds", {
                            perform("No se pudo abrir la copia. Vuelve a vincular el juego.") {
                                require(current.matchesLink(withContext(Dispatchers.IO) { context.inspect(uri) }))
                                player.launch(Intent(context, ThreeDsActivity::class.java).apply {
                                    data = uri
                                    putExtra("extension", current.extension)
                                    putExtra("sound", options.sound && options.gameSound)
                                    putExtra("vibration", options.vibration)
                                })
                            }
                        }, Modifier.fillMaxWidth(), enabled = !busy)
                    }
                }
                TabCard("${current.platform} · ${current.kind}", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
                    Text(current.name, style = gbaText())
                    if (current.extension == "cia") Text("Puede requerir instalación en el emulador.", style = gbaText())
                    if (current.extension == "nsz") Text("NSZ comprimido. Lockemon no lo ejecuta. Comprueba si tu emulador admite NSZ.", style = gbaText())
                    if (pkg != null) Text(pkg, style = gbaText())
                    Text(when {
                        pkg == null -> "Para jugar fuera de Lockemon, elige una app instalada."
                        resolving -> "Buscando emulador…"
                        target == null -> "Destino no disponible. Elige otra app."
                        target?.opensRom == true -> "Al abrir, esta app recibirá acceso de lectura al archivo."
                        else -> "Se abrirá la app sin el archivo. Selecciónalo allí."
                    }, style = gbaText())
                }
                val handler = target
                if (handler != null && handler.component.packageName == pkg) {
                    RoomAction(if (handler.opensRom) "ABRIR ARCHIVO" else "ABRIR EMULADOR", "launch", {
                        perform("No se pudo abrir. Vuelve a vincular el archivo o cambia de emulador.") {
                            if (handler.opensRom) {
                                val checked = withContext(Dispatchers.IO) { context.inspect(uri) }
                                require(current.matchesLink(checked))
                            }
                            context.startActivity(bridge.documentIntent(handler, uri))
                        }
                    }, Modifier.fillMaxWidth(), tone = Section.TORNEOS.color, enabled = !busy)
                }
                RoomAction(if (pkg == null) "ELEGIR EMULADOR" else "CAMBIAR EMULADOR", "pick", { choosing = true },
                    Modifier.fillMaxWidth(), enabled = !busy)
                ConsoleHelp()
                if (current.extension == "cia" && current.kind == "Juego" && current.generation in listOf(6, 7)) {
                    RoomAction("RANDOM 3DS", "random-3ds", { mod = true }, Modifier.fillMaxWidth(), enabled = !busy)
                }
                if (current.platform == "Switch" && current.generation == 9 && current.kind !in listOf("Actualización", "DLC")) {
                    RoomAction("ENCUENTROS DE PALDEA", "paldea", { paldea = true }, Modifier.fillMaxWidth(),
                        detail = "Tabla externa", enabled = !busy)
                }
                if (current.galar != null) {
                    RoomAction("RANDOM SWITCH", "galar", { galar = true }, Modifier.fillMaxWidth(),
                        detail = "Solo Espada y Escudo", enabled = !busy)
                }
                if (current.kind !in listOf("Actualización", "DLC", "Homebrew")) {
                    RoomAction("DIARIO Y SORTEO", "diary", { diary = true }, Modifier.fillMaxWidth(), enabled = !busy)
                }
                RoomAction("DESVINCULAR", "forget", {
                    perform("No se pudo retirar el permiso de lectura.") {
                        val resolver = context.contentResolver
                        if (resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }) {
                            resolver.releasePersistableUriPermission(uri, READ)
                        }
                        save(documents - current)
                        selected = null
                    }
                }, Modifier.fillMaxWidth(), detail = "Conserva el archivo y el diario", enabled = !busy)
            }
            if (busy || error.isNotBlank()) GbaWindow {
                Text(if (busy) "Comprobando…" else error,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText())
            }
            RoomAction("VOLVER", "back", ::back, Modifier.fillMaxWidth(), enabled = !busy)
        }
    }
}

@Composable
private fun ConsoleHelp() {
    dev.lockemon.ui.title.OakHelp("consoles", "¿PUEDO JUGAR AQUÍ?",
        if (threeDsPreview) "Para 3DS necesitas un móvil ARM64 compatible y una copia sin cifrar. Para los juegos comerciales de Switch elige un emulador externo."
        else "Para 3DS y Switch necesitas un emulador externo compatible. Puedes seleccionarlo al vincular el archivo.")
}
