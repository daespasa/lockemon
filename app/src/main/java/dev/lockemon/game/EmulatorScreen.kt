package dev.lockemon.game

import android.util.AtomicFile
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import dev.lockemon.data.LocalGameOptions
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first

// A configuration change can recreate the screen while the previous writer drains its pause reads.
private val pendingSaves = ConcurrentHashMap<File, Job>()

/** Each read runs on the GL thread between frames, including the final reads before pausing. */
private class GameSession(
    val view: GLRetroView,
    private val save: AtomicFile,
    initial: ByteArray?,
    private val onSave: suspend (ByteArray) -> Unit,
    private val reportError: (String) -> Unit,
) : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)
    private var ready = false
    private var poll: Job? = null
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private data class Capture(val bytes: Deferred<ByteArray?>, val periodic: Boolean)
    private val pollInFlight = AtomicBoolean(false)
    private val queue = Channel<Capture>(Channel.UNLIMITED)
    private val writer = CoroutineScope(Dispatchers.IO).launch {
        // Consume results in the same order as native reads, even across a pause/resume.
        var captured: ByteArray? = null
        val watcher = SaveWatcher(read = { captured }, seed = initial)
        var pending: ByteArray? = null
        var sizeLogged = false
        for (request in queue) {
            captured = withTimeoutOrNull(2_000) { request.bytes.await() }
            if (request.periodic) pollInFlight.set(false)
            if (!sizeLogged) captured?.let { Log.i("SaveWatcher", "SRAM de ${it.size} bytes"); sizeLogged = true }
            watcher.sample()?.let { pending = it }
            val stable = pending ?: continue
            try {
                persistSram(stable, { writeSave(save, it) }, onSave)
                pending = null
                Log.i("SaveWatcher", "emitida")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { reportError("No se pudo conservar la partida") }
            }
        }
    }

    init {
        pendingSaves[save.baseFile] = writer
        writer.invokeOnCompletion { pendingSaves.remove(save.baseFile, writer) }
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        lifecycle.addObserver(view)
        lifecycle.currentState = Lifecycle.State.CREATED
        main.launch {
            view.getGLRetroEvents().first { it == GLRetroView.GLRetroEvents.FrameRendered }
            ready = true
        }
        main.launch {
            view.getGLRetroErrors().first()
            reportError("No se pudo ejecutar el juego con mGBA")
        }
    }

    fun resume() {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED || poll != null) return
        lifecycle.currentState = Lifecycle.State.RESUMED
        GamepadInput.target = view
        view.requestFocus()
        poll = main.launch {
            while (isActive) {
                capture(periodic = true)
                delay(2_000)
            }
        }
    }

    fun pause() {
        if (lifecycle.currentState != Lifecycle.State.RESUMED) return
        poll?.cancel()
        poll = null
        if (GamepadInput.target === view) GamepadInput.target = null
        // Both reads are queued before the render observer pauses the native core.
        capture()
        capture()
        lifecycle.currentState = Lifecycle.State.CREATED
    }

    private fun capture(periodic: Boolean = false) {
        if (!ready || !view.isAttachedToWindow) return
        if (periodic && !pollInFlight.compareAndSet(false, true)) return
        val result = CompletableDeferred<ByteArray?>()
        queue.trySend(Capture(result, periodic))
        view.queueEvent {
            result.complete(runCatching { view.serializeSRAM(useEmulationThread = false) }.getOrNull())
        }
    }

    fun close(why: String = "close") {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED) return
        Log.i("EmulatorScreen", "GameSession cerrada: $why")
        pause()
        lifecycle.currentState = Lifecycle.State.DESTROYED
        main.cancel()
        queue.close()
    }

    suspend fun awaitWrites() = writer.join()
}

private fun writeSave(file: AtomicFile, bytes: ByteArray) {
    val current = try {
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) file.readFully() else null
    } catch (e: IOException) { null }
    keepReadableBackup(file.baseFile, current, bytes)
    val stream = file.startWrite()
    try {
        stream.write(bytes)
        file.finishWrite(stream)
    } catch (e: IOException) {
        file.failWrite(stream)
        throw e
    }
}

@Composable
fun EmulatorScreen(
    romFile: File,
    sramFile: File,
    onExit: () -> Unit,
    onSave: suspend (ByteArray) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val host = LocalLifecycleOwner.current
    val saveCallback by rememberUpdatedState(onSave)
    val exitCallback by rememberUpdatedState(onExit)
    val scope = rememberCoroutineScope()
    var session by remember(romFile, sramFile) { mutableStateOf<GameSession?>(null) }
    var error by remember(romFile, sramFile) { mutableStateOf<String?>(null) }
    var exiting by remember(romFile, sramFile) { mutableStateOf(false) }
    var paused by rememberSaveable(romFile, sramFile) { mutableStateOf(false) }
    var notice by remember(romFile, sramFile) { mutableStateOf<String?>(null) }
    val pausedNow by rememberUpdatedState(paused)

    LaunchedEffect(romFile, sramFile) {
        val file = AtomicFile(sramFile)
        try {
            pendingSaves[sramFile]?.join()
            val initial = withContext(Dispatchers.IO) {
                if (file.baseFile.exists() || File(sramFile.path + ".bak").exists()) file.readFully() else null
            }
            val config = GLRetroViewData(context).apply {
                coreFilePath = "libmgba_libretro_android.so"
                gameFilePath = romFile.absolutePath
                saveRAMState = initial
                shader = ShaderConfig.Sharp
            }
            session = GameSession(GLRetroView(context, config), file, initial, { saveCallback(it) }, { error = it })
        } catch (e: IOException) {
            error = "No se pudo abrir la partida guardada"
        } catch (e: UnsatisfiedLinkError) {
            error = "El núcleo del emulador no está disponible"
        }
    }

    val game = session
    if (game != null) {
        DisposableEffect(host, game) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> if (!pausedNow) game.resume()
                    Lifecycle.Event.ON_PAUSE -> { Log.i("EmulatorScreen", "ON_PAUSE del anfitrión"); game.pause() }
                    Lifecycle.Event.ON_DESTROY -> game.close("ON_DESTROY del anfitrión")
                    else -> Unit
                }
            }
            host.lifecycle.addObserver(observer)
            onDispose {
                host.lifecycle.removeObserver(observer)
                game.close("la pantalla salió de la composición")
            }
        }
    }

    val leave: (String) -> Unit = { motivo ->
        if (!exiting) {
            Log.i("EmulatorScreen", "salir: $motivo")
            exiting = true
            scope.leaveGame({ game?.close(motivo) }, { game?.awaitWrites() }, exitCallback)
        }
    }
    // Atrás y el botón de menú del mando pausan; se sale desde el menú.
    BackHandler { if (!exiting) { paused = !paused; notice = null } }
    DisposableEffect(Unit) {
        GamepadInput.onMenu = { paused = true }
        onDispose { GamepadInput.onMenu = null }
    }
    val sound = LocalGameOptions.current.sound
    LaunchedEffect(game, sound) { game?.view?.audioEnabled = sound }
    LaunchedEffect(game, paused) {
        val g = game ?: return@LaunchedEffect
        if (paused) g.pause() else if (host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) g.resume()
    }
    Box(Modifier.fillMaxSize()) {
        ConsoleShell({ key, down -> game?.view?.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, key) },
            { if (!exiting) paused = true }) {
            if (game != null) AndroidView(factory = { game.view }, modifier = Modifier.fillMaxSize())
        }
        error?.let { Text(it, color = Color.White, modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()
            .background(Color(0xFF07211F)).padding(8.dp)) }
        if (paused || exiting) PauseMenu(exiting, notice, { notice = null; paused = false }, {
            val g = game
            if (g == null) notice = "No se pudo guardar el estado." else scope.launch {
                notice = if (saveState(g.view, stateFile(sramFile))) "Estado guardado." else "No se pudo guardar el estado."
            }
        }, { notice = null; onSettings() }, { leave("menú Salir del juego") })
    }
}

/** «Salir del juego»: cierra la sesión (último volcado de SRAM) y sale solo cuando está escrita. */
internal fun CoroutineScope.leaveGame(close: () -> Unit, awaitWrites: suspend () -> Unit, exit: () -> Unit): Job {
    close()
    return launch {
        awaitWrites()
        exit()
    }
}

/** Una sola ranura de estado junto a la partida, en el almacenamiento privado de la app. */
private fun stateFile(sram: File) = File(sram.parentFile, sram.nameWithoutExtension + ".state")

/** Lee el estado en el hilo GL, entre fotogramas, y lo escribe de forma atómica. */
private suspend fun saveState(view: GLRetroView, file: File): Boolean {
    val bytes = CompletableDeferred<ByteArray?>()
    view.queueEvent { bytes.complete(runCatching { view.serializeState(useEmulationThread = false) }.getOrNull()) }
    val data = withTimeoutOrNull(2_000) { bytes.await() } ?: return false
    return withContext(Dispatchers.IO) {
        val atomic = AtomicFile(file)
        val stream = try { atomic.startWrite() } catch (e: IOException) { return@withContext false }
        try {
            stream.write(data)
            atomic.finishWrite(stream)
            true
        } catch (e: IOException) {
            atomic.failWrite(stream)
            false
        }
    }
}
