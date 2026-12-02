package dev.lockemon.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.game.*
import dev.lockemon.gen3.GrowthRate
import dev.lockemon.ui.ajustes.OptionsScreen
import dev.lockemon.ui.ajustes.ProvideGameOptions
import dev.lockemon.ui.ajustes.CreditsScreen
import dev.lockemon.ui.diario.DiarioScreen
import dev.lockemon.ui.gba.BattleSwirl
import dev.lockemon.ui.gba.FadeTransition
import dev.lockemon.ui.partida.PartidaScreen
import dev.lockemon.ui.sala.RoomCard
import dev.lockemon.ui.sala.SalaPickerScreen
import dev.lockemon.ui.theme.*
import dev.lockemon.ui.title.TitleGate
import dev.lockemon.ui.welcome.WelcomeScreen
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import kotlinx.coroutines.*

@Composable
fun AppNav() {
    val context = LocalContext.current.applicationContext
    val store = remember { OptionsStore(context.optionsDataStore) }
    val options by store.options.collectAsState(GameOptions())
    val scope = rememberCoroutineScope()
    ProvideGameOptions(options) { AppBody(options) { change -> scope.launch { store.update(change) } } }
}

@Composable
private fun AppBody(options: GameOptions, saveOptions: ((GameOptions) -> GameOptions) -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = remember { context.getSharedPreferences("connection", 0) }
    val debug = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    val isEmulator = android.os.Build.FINGERPRINT.startsWith("generic") || android.os.Build.MODEL.contains("sdk_gphone")
    val localUrl = if (isEmulator) "http://10.0.2.2:8090" else "http://127.0.0.1:8090"
    val defaultUrl = prefs.getString("server", if (debug) localUrl else "")!!
    var pb by remember { mutableStateOf(PocketBaseClient(defaultUrl, OkHttp.create())) }
    val auth = remember(pb) { AuthRepository(pb, context) }
    val db = remember { LocalDb.open(context) }
    val repo = remember(pb) { RoomRepository(pb, db) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<Session?>(null) }
    // Sesión iniciada en la bienvenida; pasa a `session` al acabar la despedida del profesor.
    var welcomed by remember { mutableStateOf<Session?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var roomId by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable(roomId) { mutableIntStateOf(0) }
    var credits by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var listFailed by remember(pb, session, roomId) { mutableStateOf(false) }
    var rooms by remember(pb, session) { mutableStateOf(emptyList<RoomCard>()) }
    var state by remember(roomId, pb, session) { mutableStateOf<RoomState?>(null) }
    val data by produceState<AssetGameData?>(null, roomId != null) {
        if (roomId != null && value == null) value = withContext(Dispatchers.IO) { AssetGameData(context) }
    }
    val importer = remember { RomImporter(context) }

    fun expire() {
        session = null
        playing = false
        scope.launch { runCatching { auth.logout() } }
    }
    fun fail(e: Exception) {
        if (e is CancellationException) throw e
        error = when (e) {
            is SessionExpiredException -> { expire(); SESSION_EXPIRED_MESSAGE }
            is PocketBaseException -> when (e.status) {
                401 -> { expire(); SESSION_EXPIRED_MESSAGE }
                403 -> "Comprueba tus permisos en la sala."
                400 -> "Revisa los datos introducidos."
                404 -> "La sala o el código no existe."
                else -> "El servidor respondió con el código ${e.status}."
            }
            is java.io.IOException -> "No se pudo conectar o leer el archivo."
            else -> e.localizedMessage ?: "No se pudo completar la operación."
        }
    }
    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try { block() } catch (e: Exception) { fail(e) } finally { busy = false }
        }
    }
    fun checkedFile(result: ImportResult): File = when (result) {
        is ImportResult.Ok -> result.file
        is ImportResult.WrongRom -> throw IllegalArgumentException("Esta ROM no es la de la sala (Esmeralda en español)")
        ImportResult.NotGba -> throw IllegalArgumentException("Elige una ROM de Game Boy Advance")
    }
    DisposableEffect(pb) { onDispose { pb.close() } }
    LaunchedEffect(Unit) {
        try {
            session = auth.restore()
            if (session != null && roomId == null) roomId = prefs.getString("last/${pb.endpoint}/${session!!.userId}", null)
        } catch (e: Exception) { fail(e) } finally { initialized = true }
    }
    LaunchedEffect(pb, session) {
        if (session != null) try { SnapshotUploader.resume(context, pb, db) } catch (e: Exception) { fail(e) }
    }
    LaunchedEffect(pb, session) {
        val user = session ?: return@LaunchedEffect
        db.pendingSnapshots().conflicts(pb.endpoint, user.userId).collect { count ->
            if (count > 0) {
                error = UPLOAD_CONFLICT_MESSAGE
                db.pendingSnapshots().clearConflicts(pb.endpoint, user.userId)
            }
        }
    }
    LaunchedEffect(pb, session, roomId, playing, reload) {
        val user = session ?: return@LaunchedEffect
        val id = roomId
        prefs.edit().putString("last/${pb.endpoint}/${user.userId}", id).apply()
        if (!playing) try {
            if (id == null) {
                rooms = pb.list("rooms", "", RoomDto.serializer(), sort = "name").map { RoomCard.of(it, runCatching { repo.cached(it.id) }.getOrNull()) }
                listFailed = false
            } else repo.room(id).collect { state = it }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (id == null) listFailed = true
            else if (e is NoSuchElementException || e is PocketBaseException && e.status in setOf(401, 403, 404)) {
                state = null
                roomId = null
            }
            fail(e)
        }
    }
    val roomPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val sha1 = state?.room?.romSha1
        if (uri != null && sha1 != null) act { checkedFile(importer.import(uri, sha1)); playing = true }
    }
    BackHandler(enabled = !playing && (credits || settings || roomId != null)) {
        if (credits) credits = false else if (settings) settings = false else roomId = null
    }
    val logout = { act { auth.logout(); session = null; playing = false; settings = false; credits = false } }
    // Acción que espera a que el emulador guarde y salga (cerrar sesión o cambiar de servidor en partida).
    var afterGame by remember { mutableStateOf<(() -> Unit)?>(null) }
    var emulatorShown by remember { mutableStateOf(false) }
    fun leavingGame(block: () -> Unit) {
        if (!emulatorShown) return block()
        afterGame = block
        settings = false
        credits = false
    }
    val current = state
    val gameData = data
    TitleGate(if (initialized) session != null else null, welcome = { exit ->
        // Cliente para la dirección elegida en la bienvenida; uno nuevo si no es la actual.
        suspend fun <T> withServer(url: String, block: suspend (PocketBaseClient, AuthRepository) -> T): T {
            val client = if (url == pb.endpoint) pb else PocketBaseClient(url, OkHttp.create())
            try {
                return block(client, if (client === pb) auth else AuthRepository(client, context))
            } finally { if (client !== pb) client.close() }
        }
        WelcomeScreen(
            pb.endpoint,
            register = { url, email, password, name, avatar ->
                withServer(url) { _, accounts -> accounts.register(email, password, name, avatar.id) }
            },
            login = { url, email, password ->
                withServer(url) { client, accounts ->
                    welcomed = accounts.login(email, password)
                    prefs.edit().putString("server", url).apply()
                    pb = client
                }
            },
            onDone = { session = welcomed; roomId = null },
            onExit = exit,
        )
    }) { AppPage(busy) {
        val me = current?.members?.firstOrNull { it.isMe }
        val inGame = playing && me != null && current != null && gameData != null && roomId != null
        SideEffect { emulatorShown = inGame }
        // En partida, OPCIONES y créditos se abren encima del emulador, que sigue en pausa debajo.
        Box(Modifier.fillMaxSize()) {
            if (inGame) {
                // El remolino se abre sobre el emulador, que arranca a la vez.
                Box(Modifier.fillMaxSize()) {
                    val uploader = remember(pb, me!!.memberId) {
                        SnapshotUploader.forMember(context, pb, db, me.memberId) { gameData!!.species(it)?.growthRate ?: GrowthRate.MEDIUM_FAST }
                    }
                    val serverKey = java.util.UUID.nameUUIDFromBytes(pb.endpoint.toByteArray())
                    EmulatorScreen(File(context.filesDir, "roms/${current!!.room.romSha1}.gba"),
                        File(context.filesDir, "saves/$serverKey/${me.memberId}.sav"), {
                            playing = false
                            afterGame?.let { afterGame = null; it() }
                        }, uploader::enqueue,
                        onSettings = { settings = true }, covered = settings || credits, leaveNow = afterGame != null)
                    var swirling by rememberSaveable { mutableStateOf(true) }
                    if (swirling) BattleSwirl({ swirling = false })
                }
                // Compuesto después del emulador, así atrás cierra la página y no el menú de pausa.
                BackHandler(enabled = credits || settings) { if (credits) credits = false else settings = false }
            }
            if (!inGame || credits || settings) {
                val page = when {
                    credits -> "credits"
                    settings -> "settings"
                    roomId == null -> "picker"
                    current == null || gameData == null -> "loading"
                    else -> "room"
                }
                // Sin esto, tocar el fondo de OPCIONES llegaría al menú de pausa que queda debajo.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
                    FadeTransition(page) { when (it) {
                        "credits" -> CreditsScreen { credits = false }
                        "settings" -> OptionsScreen(options, saveOptions, pb.endpoint, { url -> leavingGame {
                            act {
                                auth.logout()
                                prefs.edit().putString("server", url).apply()
                                session = null; playing = false; settings = false; credits = false; roomId = null
                                pb = PocketBaseClient(url, OkHttp.create())
                            }
                        } }, { credits = true }, { leavingGame(logout) }) { settings = false }
                        "picker" -> SalaPickerScreen(rooms, busy, { roomId = it }, { act { roomId = repo.join(it) } },
                            { name, uri -> act { roomId = repo.create(name, checkedFile(importer.import(uri, null)).nameWithoutExtension) } },
                            { settings = true },
                            onRetry = if (listFailed) ({ reload++ }) else null)
                        "loading" -> Column(Modifier.fillMaxSize().background(Ink.paper).padding(20.dp)) {
                            if (error == null) CircularProgressIndicator()
                            InkButton("Actualizar la sala", { reload++ })
                            InkButton("Volver a mis salas", { roomId = null })
                        }
                        else -> if (current != null && gameData != null) Column(Modifier.fillMaxSize().background(Ink.paper)) {
                            val rom = File(context.filesDir, "roms/${current.room.romSha1}.gba")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                InkButton("Abrir mis salas", { roomId = null })
                                Text("Código ${current.room.inviteCode}", modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
                                InkIconButton(PixelIcons.gear, "OPCIONES", { settings = true })
                            }
                            Box(Modifier.weight(1f)) {
                                if (tab == 0) DiarioScreen(current, gameData) {
                                    if (me == null) {
                                        error = "Actualiza la sala para cargar tu jugador"
                                        reload++
                                    } else if (rom.isFile) playing = true else roomPicker.launch(arrayOf("*/*"))
                                } else PartidaScreen(current, gameData)
                            }
                            Bookmarks(listOf(Bookmark("Diario", Ink.diario, PixelIcons.map),
                                Bookmark("Partida", Ink.partida, PixelIcons.team)), tab) { tab = it }
                        }
                    } }
                }
            }
        }
    } }
    error?.let { message -> AlertDialog(onDismissRequest = { error = null }, text = { Text(message) },
        confirmButton = { InkButton("Entendido", { error = null }) }) }
}

/** Página de la app bajo las barras del sistema, con la barra de progreso mientras hay una operación en curso. */
@Composable
private fun AppPage(busy: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        content()
    }
}
