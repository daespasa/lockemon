package dev.lockemon.game

import android.util.AtomicFile
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import dev.lockemon.ui.theme.Ink
import dev.lockemon.ui.theme.InkButton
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
) {
    val context = LocalContext.current
    val host = LocalLifecycleOwner.current
    val saveCallback by rememberUpdatedState(onSave)
    val exitCallback by rememberUpdatedState(onExit)
    val scope = rememberCoroutineScope()
    var session by remember(romFile, sramFile) { mutableStateOf<GameSession?>(null) }
    var error by remember(romFile, sramFile) { mutableStateOf<String?>(null) }
    var exiting by remember(romFile, sramFile) { mutableStateOf(false) }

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
                    Lifecycle.Event.ON_RESUME -> game.resume()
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
            game?.close(motivo)
            scope.launch {
                game?.awaitWrites()
                exitCallback()
            }
        }
    }
    BackHandler { leave("BackHandler") }
    Column(
        Modifier.fillMaxSize().background(Ink.paper).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black), contentAlignment = Alignment.Center) {
            if (game != null) {
                AndroidView(factory = { game.view }, modifier = Modifier.aspectRatio(1.5f))
            }
        }
        error?.let { Text(it, color = Ink.ink, modifier = Modifier.padding(8.dp)) }
        if (game != null && !exiting) GameControls(game.view)
        InkButton("Salir del juego", { leave("botón Salir del juego") }, enabled = !exiting)
    }
}

@Composable
private fun GameControls(view: GLRetroView) {
    Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            GameKey("L", "Gatillo izquierdo", KeyEvent.KEYCODE_BUTTON_L1, view)
            GameKey("R", "Gatillo derecho", KeyEvent.KEYCODE_BUTTON_R1, view)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GameKey("↑", "Arriba", KeyEvent.KEYCODE_DPAD_UP, view)
                Row {
                    GameKey("←", "Izquierda", KeyEvent.KEYCODE_DPAD_LEFT, view)
                    Spacer(Modifier.width(20.dp))
                    GameKey("→", "Derecha", KeyEvent.KEYCODE_DPAD_RIGHT, view)
                }
                GameKey("↓", "Abajo", KeyEvent.KEYCODE_DPAD_DOWN, view)
            }
            GameKey("B", "Botón B", KeyEvent.KEYCODE_BUTTON_B, view)
            GameKey("A", "Botón A", KeyEvent.KEYCODE_BUTTON_A, view)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GameKey("Select", "Select", KeyEvent.KEYCODE_BUTTON_SELECT, view)
            GameKey("Start", "Start", KeyEvent.KEYCODE_BUTTON_START, view)
        }
    }
}

@Composable
private fun GameKey(label: String, description: String, key: Int, view: GLRetroView) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.padding(2.dp).heightIn(min = 44.dp).widthIn(min = 44.dp)
            .background(Ink.surface, shape).border(2.dp, Ink.ink, shape)
            .semantics {
                role = Role.Button
                contentDescription = description
                onClick {
                    view.sendKeyEvent(KeyEvent.ACTION_DOWN, key)
                    view.postDelayed({ view.sendKeyEvent(KeyEvent.ACTION_UP, key) }, 100)
                    true
                }
            }.pointerInput(view, key) {
                detectTapGestures(onPress = {
                    view.sendKeyEvent(KeyEvent.ACTION_DOWN, key)
                    try { tryAwaitRelease() } finally { view.sendKeyEvent(KeyEvent.ACTION_UP, key) }
                })
            }.padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Ink.ink)
    }
}
