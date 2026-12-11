package dev.lockemon.game

import dev.lockemon.data.CloudSave
import dev.lockemon.nds.Gen4Edition

import androidx.compose.ui.platform.testTag
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.gba.GbaWindow
import android.util.AtomicFile
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.ui.gba.EmeraldFont
import dev.lockemon.ui.gba.GbaInk
import dev.lockemon.ui.motion.rememberReducedMotion
import androidx.compose.ui.text.TextStyle
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first

/** Crea la vista de mGBA. Las pruebas, sin el núcleo nativo, la sustituyen por una que falla al crearse. */
internal val LocalGameView = staticCompositionLocalOf<(android.content.Context, GLRetroViewData) -> GLRetroView> {
    { context, data -> GLRetroView(context, data) }
}

// A configuration change can recreate the screen while the previous writer drains its pause reads.
internal val pendingSaves = ConcurrentHashMap<File, Job>()

/** Each read runs on the GL thread between frames, including the final reads before pausing. */
private class GameSession(
    val view: GLRetroView,
    private val save: AtomicFile,
    initial: ByteArray?,
    private val edition: Gen4Edition?,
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
            watcher.sample(trustSingle = edition != null && !request.periodic)?.let { pending = it }
            val stable = pending ?: continue
            try {
                persistSram(stable, { writeSave(save, it, edition = edition) }, onSave, edition)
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
            reportError(if (edition == null) "No se pudo ejecutar el juego con mGBA" else
                "No se pudo ejecutar el juego con melonDS DS. Si está cifrado, configura BIOS NDS en Opciones.")
        }
    }

    fun resume() {
        if (lifecycle.currentState == Lifecycle.State.DESTROYED || poll != null || !view.isAttachedToWindow) return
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
        if (edition == null) capture()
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

internal fun restoreCloudSave(file: AtomicFile, backup: CloudSave, edition: Gen4Edition? = null) {
    require(saveIndex(backup.bytes, edition) == backup.saveIndex) {
        "El guardado de la nube no es válido. Tu partida local sigue disponible."
    }
    writeSave(file, backup.bytes, replacing = true, edition = edition)
}

internal fun hasLocalSave(file: File): Boolean = file.exists() || File(file.path + ".bak").exists()

internal fun writeSave(file: AtomicFile, bytes: ByteArray, replacing: Boolean = false, edition: Gen4Edition? = null) {
    val current = try {
        if (hasLocalSave(file.baseFile)) file.readFully() else null
    } catch (e: IOException) {
        if (replacing) throw e
        null
    }
    keepReadableBackup(file.baseFile, current, bytes, replacing, edition)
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
    covered: Boolean = false,
    leaveNow: Boolean = false,
    /** Aplica las recompensas pendientes a la partida antes de cargarla; un fallo no impide jugar. */
    prepareSave: suspend (AtomicFile) -> Unit = {},
    /** Recompensas que han llegado con el juego abierto: se aplican al volver a entrar. */
    pendingRewards: Int = 0,
    /** ⏩ y R2 del mando: pasa a la siguiente velocidad (lo guarda OPCIONES). */
    onSpeed: () -> Unit = {},
    edition: Gen4Edition? = null,
) {
    val context = LocalContext.current
    val host = LocalLifecycleOwner.current
    val saveCallback by rememberUpdatedState(onSave)
    val exitCallback by rememberUpdatedState(onExit)
    val scope = rememberCoroutineScope()
    val createView = LocalGameView.current
    var session by remember(romFile, sramFile) { mutableStateOf<GameSession?>(null) }
    var error by remember(romFile, sramFile) { mutableStateOf<String?>(null) }
    var exiting by remember(romFile, sramFile) { mutableStateOf(false) }
    var paused by rememberSaveable(romFile, sramFile) { mutableStateOf(false) }
    var dismissedRewards by rememberSaveable(romFile, sramFile) { mutableStateOf(false) }
    var savedSeq by remember(romFile, sramFile) { mutableIntStateOf(0) }
    var showSaved by remember(romFile, sramFile) { mutableStateOf(false) }
    val pausedNow by rememberUpdatedState(paused)

    LaunchedEffect(savedSeq) {
        if (savedSeq > 0) {
            showSaved = true
            delay(2_500L)
            showSaved = false
        }
    }

    LaunchedEffect(romFile, sramFile) {
        val file = AtomicFile(sramFile)
        try {
            pendingSaves[sramFile]?.join()
            // Se sale sin arrancar si OPCIONES pidió salir mientras se recreaba la pantalla.
            if (exiting) return@LaunchedEffect
            preparingSave { prepareSave(file) }
            val initial = withContext(Dispatchers.IO) {
                if (hasLocalSave(sramFile)) file.readFully() else null
            }
            val nds = withContext(Dispatchers.IO) {
                if (edition == null) null else NdsSystem(context).let { system ->
                    if (!system.directory.isDirectory && !system.directory.mkdirs()) throw IOException("BIOS NDS")
                    system.directory.absolutePath to system.ready()
                }
            }
            val config = GLRetroViewData(context).apply {
                coreFilePath = if (nds == null) "libmgba_libretro_android.so" else "libmelondsds_libretro_android.so"
                if (nds != null) {
                    systemDirectory = nds.first
                    savesDirectory = context.noBackupFilesDir.absolutePath
                    preferLowLatencyAudio = false
                    enableMicrophone = false
                    variables = ndsVariables(nds.second)
                }
                gameFilePath = romFile.absolutePath
                saveRAMState = initial
                shader = ShaderConfig.Sharp
            }
            session = GameSession(createView(context, config), file, initial, edition, { bytes ->
                saveCallback(bytes)
                withContext(Dispatchers.Main) { savedSeq++ }
            }, { error = it })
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
            // También espera a la escritura de una pantalla anterior (girar el móvil en «Guardando…»).
            scope.leaveGame({ game?.close(motivo) }, { game?.awaitWrites(); pendingSaves[sramFile]?.join() }, exitCallback)
        }
    }
    // Atrás y el botón MODE del mando abren y cierran la pausa; se sale desde el menú.
    val togglePause by rememberUpdatedState { if (!exiting && !covered) paused = !paused }
    BackHandler { togglePause() }
    DisposableEffect(Unit) {
        val open = { togglePause() }
        GamepadInput.onMenu = open
        onDispose { if (GamepadInput.onMenu === open) GamepadInput.onMenu = null }
    }
    val speedUp by rememberUpdatedState(onSpeed)
    DisposableEffect(Unit) {
        val next = { speedUp() }
        GamepadInput.onSpeed = next
        onDispose { if (GamepadInput.onSpeed === next) GamepadInput.onSpeed = null }
    }
    // Cerrar sesión o cambiar de servidor desde OPCIONES en partida: guardar primero, como «Salir».
    LaunchedEffect(leaveNow) { if (leaveNow) leave("OPCIONES en partida") }
    val sound = LocalGameOptions.current.sound
    val speed = LocalGameOptions.current.speed
    // Por encima de 1× el sonido se silencia (se oiría acelerado y a saltos).
    LaunchedEffect(game, sound, speed) { game?.view?.apply { frameSpeed = speed; audioEnabled = sound && speed == 1 } }
    LaunchedEffect(game, paused) {
        val g = game ?: return@LaunchedEffect
        // En pausa la vista no puede quedarse el foco: la cruceta del mando debe llegar al menú.
        g.view.isFocusable = !paused
        g.view.isFocusableInTouchMode = !paused
        if (paused) g.pause() else if (host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) g.resume()
    }
    Box(Modifier.fillMaxSize()) {
        val button: (Int, Boolean) -> Unit = { key, down ->
            game?.view?.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, key)
        }
        val openPause = { if (!exiting) paused = true }
        val screen: @Composable () -> Unit = {
            if (game != null) AndroidView(factory = {
                game.view.apply {
                    if (edition != null) installNdsTouch()
                    // GLSurfaceView creates its render thread when attached, after composition.
                    doOnAttach { attached ->
                        attached.post {
                            if (!pausedNow && host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) game.resume()
                        }
                    }
                }
            }, modifier = Modifier.fillMaxSize())
        }
        if (edition == null) ConsoleShell(button, openPause, onSpeed, screen)
        else NdsConsoleShell(button, openPause, onSpeed, screen)
        EmulatorNotices(
            error = error,
            pendingRewards = pendingRewards,
            dismissedRewards = dismissedRewards,
            onDismissRewards = { dismissedRewards = true },
            showSaved = showSaved,
        )
        if (paused || exiting) PauseMenu(exiting, covered, { paused = false }, onSettings, { leave("menú Salir del juego") })
    }
}

@Composable
internal fun BoxScope.EmulatorNotices(
    error: String?,
    pendingRewards: Int,
    dismissedRewards: Boolean,
    onDismissRewards: () -> Unit,
    showSaved: Boolean,
) {
    error?.let {
        Text(
            it,
            color = Color.White,
            style = TextStyle(fontFamily = EmeraldFont),
            modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()
                .background(Color(0xFF07211F)).padding(8.dp),
        )
    }
    if (pendingRewards > 0 && !dismissedRewards && error == null) {
        GbaWindow(
            modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()
                .padding(8.dp).testTag("pendingRewards")
                .clickable(role = Role.Button, onClick = onDismissRewards),
        ) {
            Text("Tienes recompensas pendientes. Guarda y vuelve a entrar. Toca para ocultar.", style = gbaText())
        }
    }
    val reducedMotion = rememberReducedMotion()
    val savedBadgeModifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp)
    if (reducedMotion) {
        if (showSaved) SavedBadge(savedBadgeModifier)
    } else {
        AnimatedVisibility(
            visible = showSaved,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250)),
            modifier = savedBadgeModifier,
        ) {
            SavedBadge()
        }
    }
}

@Composable
private fun SavedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.background(Color(0xFFF5FAE9)).border(2.dp, GbaInk)
            .padding(horizontal = 8.dp, vertical = 4.dp).testTag("saved-notice"),
    ) {
        Text("Guardado", style = MaterialTheme.typography.bodyMedium)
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
