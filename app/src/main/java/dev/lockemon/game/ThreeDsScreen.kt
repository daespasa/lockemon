package dev.lockemon.game

import android.content.Context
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.sala.RandomPreset
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.UUID

private val processing = Mutex()
private val processId = UUID.randomUUID().toString()

internal suspend fun cleanOldMods(cache: File) = processing.withLock {
    val pattern = Regex("zx-3ds-[a-f0-9-]{36}")
    cache.listFiles().orEmpty().filter {
        it.name.matches(pattern) && it.name != "zx-3ds-$processId" && it.isDirectory
    }.forEach {
        if (!it.deleteRecursively()) android.util.Log.w("ThreeDsMod", "No se pudo limpiar una sesión anterior")
    }
}

private const val MIB = 1024L * 1024

private suspend fun generateMod(context: Context, source: Uri, seed: Int, archive: File, report: (String) -> Unit) =
    processing.withLock {
        val root = File(archive.parentFile, "working")
        if (root.exists() && !root.deleteRecursively()) throw IOException("No se pudo limpiar la caché.")
        if (!root.mkdirs()) throw IOException("No se pudo crear el directorio temporal.")
        try {
            val resolver = context.contentResolver
            val length = resolver.openAssetFileDescriptor(source, "r")?.use { it.length }
            val base = ThreeDsBase.entries.firstOrNull { it.size == length }
            if (length != null && length >= 0 && base == null) throw IllegalArgumentException()
            val required = (base?.size ?: ThreeDsBase.MOON.size) + if (base == ThreeDsBase.ALPHA) 384 * MIB else 2600 * MIB
            if (root.usableSpace < required) throw IOException("Libera al menos ${required / MIB} MiB para los archivos temporales.")
            val input = File(root, "base.cia")
            val job = currentCoroutineContext()
            var last = 0L
            val game = requireNotNull(resolver.openInputStream(source)).use { stream ->
                ThreeDsMod.prepare(stream, input) { bytes ->
                    job.ensureActive()
                    if (bytes - last >= 8 * MIB) {
                        last = bytes
                        report("Verificando · ${bytes / MIB} MiB")
                    }
                }
            }
            report("Randomizando · semilla $seed")
            val mod = File(root, "mod")
            ThreeDsMod.generate(game, input, mod, seed, RandomPreset.ROUTES)
            job.ensureActive()
            report("Preparando ZIP…")
            archive.outputStream().use { ThreeDsMod.pack(game, mod, it) }
        } finally {
            if (!root.deleteRecursively()) android.util.Log.w("ThreeDsMod", "Quedan temporales por limpiar")
        }
    }

@Composable
internal fun ThreeDsScreen(document: ConsoleDocument, exit: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var seed by rememberSaveable { mutableStateOf(kotlin.random.Random.nextInt(1, Int.MAX_VALUE).toString()) }
    var running by remember { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf("") }
    var ready by rememberSaveable { mutableStateOf(false) }
    val session = rememberSaveable { UUID.randomUUID().toString() }
    val archive = File(context.cacheDir, "zx-3ds-$processId/mod-$session.zip")
    LaunchedEffect(archive) {
        if (ready && !archive.isFile) {
            notice = "El ZIP temporal ya no está disponible. Genera el mod de nuevo."
            ready = false
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { target ->
        if (target != null && !running && ready) scope.launch {
            running = true
            try {
                withContext(Dispatchers.IO) {
                    require(target.scheme == "content" && target != Uri.parse(document.uri))
                    archive.inputStream().use { input ->
                        val resolver = context.contentResolver
                        val output = resolver.openOutputStream(target, "wt") ?: throw IOException()
                        try {
                            output.use { input.copyTo(it) }
                        } catch (e: IOException) {
                            // Only the new document returned by CreateDocument, never the source.
                            try {
                                android.provider.DocumentsContract.deleteDocument(resolver, target)
                            } catch (failure: Exception) {
                                e.addSuppressed(failure)
                            }
                            throw e
                        }
                    }
                }
                ready = false
                notice = "ZIP guardado. Extrae la carpeta del título en los mods del emulador. Usa el juego base sin actualización."
                archive.delete()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ready = archive.isFile
                notice = "No se pudo guardar. Descarta cualquier ZIP incompleto y elige otro destino."
            } finally {
                running = false
            }
        }
    }
    fun close() {
        if (!running) {
            archive.delete()
            exit()
        }
    }
    BackHandler { close() }
    Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TabCard("RANDOM 3DS · EN PRUEBAS", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
            Text(document.name, style = gbaText())
            Text("Iniciales y encuentros por semilla. Solo las revisiones CIA sin cifrar verificadas de Zafiro Alfa y Ultraluna.", style = gbaText())
            Text("Genera un mod LayeredFS para uso personal. Conserva el original. No compartas el ZIP.", style = gbaText())
            if (running || ready) Text("Semilla · $seed", style = gbaText())
            else GbaTextField(seed, { if (it.length <= 10 && it.all(Char::isDigit)) seed = it },
                placeholder = "Semilla", contentDescription = "Semilla de 3DS", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        if (notice.isNotBlank()) GbaWindow {
            Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText())
        }
        if (ready) {
            RoomAction("GUARDAR ZIP", "save-mod", { export.launch("Lockemon-3DS-$seed.zip") },
                Modifier.fillMaxWidth(), enabled = !running)
        } else {
            val number = seed.toIntOrNull()
            RoomAction("GENERAR MOD", "generate-mod", {
                if (running || number == null || number <= 0) return@RoomAction
                running = true
                notice = "Comprobando la copia…"
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            generateMod(context, Uri.parse(document.uri), number, archive) { notice = it }
                        }
                        ready = true
                        notice = "ZIP preparado · ${archive.length() / MIB} MiB. Guárdalo antes de salir."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: IllegalArgumentException) {
                        notice = "La copia no coincide con una revisión verificada."
                    } catch (_: OutOfMemoryError) {
                        notice = "Memoria insuficiente para generar este mod."
                    } catch (e: IOException) {
                        notice = e.message?.takeIf { it.startsWith("Libera") } ?: "Comprueba el archivo y el espacio disponible."
                    } catch (_: Exception) {
                        notice = "No se pudo crear el mod con esta copia."
                    } finally {
                        if (!ready) archive.delete()
                        running = false
                    }
                }
            }, Modifier.fillMaxWidth(), tone = Section.TORNEOS.color, enabled = !running && number != null && number > 0)
        }
        RoomAction(if (ready) "DESCARTAR Y VOLVER" else "VOLVER", "back", ::close, Modifier.fillMaxWidth(), enabled = !running)
    }
}
