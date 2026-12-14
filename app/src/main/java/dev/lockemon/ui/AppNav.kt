package dev.lockemon.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.lockemon.data.gameVersion
import dev.lockemon.gen3.GameVersion
import dev.lockemon.data.TournamentRepository
import dev.lockemon.gen3.ShowdownExport
import dev.lockemon.ui.torneos.TournamentsScreen
import dev.lockemon.share.inviteText
import dev.lockemon.share.shareIntent
import dev.lockemon.share.PendingInvite
import dev.lockemon.share.codeFromLink
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import dev.lockemon.ui.sala.InviteWindow
import dev.lockemon.ui.sala.ReglamentoScreen
import dev.lockemon.ui.sala.AdminScreen
import dev.lockemon.ui.sala.RewardsScreen
import dev.lockemon.ui.sala.RoomTopBar
import dev.lockemon.ui.entrenador.TrainerScreen
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.util.AtomicFile
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.lockemon.data.*
import dev.lockemon.push.*
import dev.lockemon.gen3.EmeraldRandomizer
import dev.lockemon.game.originalHash
import dev.lockemon.gen3.GameData
import dev.lockemon.game.assist.GameAssistantData
import dev.lockemon.game.ZxGameData
import dev.lockemon.gen3.EditResult
import dev.lockemon.game.*
import dev.lockemon.gen3.GrowthRate
import dev.lockemon.ui.ajustes.CreditsScreen
import dev.lockemon.ui.ajustes.LegalScreen
import dev.lockemon.ui.ajustes.VersionScreen
import dev.lockemon.ui.gba.ChoiceMenu
import dev.lockemon.ui.gba.DialogBox
import dev.lockemon.ui.gba.LocalTextSpeed
import dev.lockemon.ui.ajustes.TermsGate
import dev.lockemon.ui.ajustes.OptionsScreen
import dev.lockemon.ui.ajustes.ProvideGameOptions
import dev.lockemon.ui.diario.DiarioScreen
import dev.lockemon.ui.gba.SectionTabs
import dev.lockemon.ui.gba.TextBox
import dev.lockemon.ui.gba.MenuWindow
import dev.lockemon.ui.gba.MenuOption
import dev.lockemon.ui.gba.gbaText
import androidx.compose.ui.window.Dialog
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.gba.BattleSwirl
import dev.lockemon.ui.gba.FadeTransition
import dev.lockemon.ui.gba.GbaLoadingBar
import dev.lockemon.ui.gba.GbaLoadingDots
import dev.lockemon.ui.gba.GbaMenuSky
import dev.lockemon.ui.partida.PartidaScreen
import dev.lockemon.ui.sala.RoomCard
import dev.lockemon.ui.sala.RoomIdentityScreen
import dev.lockemon.ui.sala.WorldScreen
import dev.lockemon.ui.sala.SalaPickerScreen
import dev.lockemon.ui.theme.*
import dev.lockemon.ui.title.TitleGate
import dev.lockemon.ui.title.AdventureHome
import dev.lockemon.ui.title.LocalEntry
import dev.lockemon.ui.title.OakPath
import dev.lockemon.data.MusicChoice
import dev.lockemon.ui.welcome.WelcomeScreen
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock

/** [engine] y [accounts] se sustituyen en las pruebas por un servidor y unas credenciales falsos. */
@Composable
fun AppNav(
    engine: () -> HttpClientEngine = { OkHttp.create() },
    accounts: (PocketBaseClient, Context) -> AuthRepository = ::AuthRepository,
    pushDevice: ((Context) -> PushDevice)? = null,
) {
    val context = LocalContext.current.applicationContext
    val store = remember { OptionsStore(context.optionsDataStore) }
    val storedOptions by store.options.collectAsState(initial = null)
    val options = storedOptions ?: GameOptions()
    val push = remember(context, pushDevice) { pushDevice?.invoke(context) ?: FirebasePushDevice(context) }
    val audio = dev.lockemon.ui.gba.LocalMenuAudio.current
    if (audio != null) androidx.compose.runtime.LaunchedEffect(audio, storedOptions) { audio.configure(storedOptions) }
    ProvideGameOptions(options) { AppBody(options, storedOptions != null, store, engine, accounts, push) }
}


@Composable
private fun AppBody(
    options: GameOptions, optionsLoaded: Boolean, store: OptionsStore,
    engine: () -> HttpClientEngine, accounts: (PocketBaseClient, Context) -> AuthRepository, push: PushDevice,
) {
    val context = LocalContext.current.applicationContext
    val prefs = remember { context.getSharedPreferences("connection", 0) }
    val defaultUrl = prefs.getString("server", PUBLIC_SERVER)!!
    var pb by remember { mutableStateOf(PocketBaseClient(defaultUrl, engine())) }
    val auth = remember(pb) { accounts(pb, context) }
    val db = remember { LocalDb.open(context) }
    val repo = remember(pb) { RoomRepository(pb, db) }
    val scope = rememberCoroutineScope()
    fun saveOptions(change: (GameOptions) -> GameOptions) { scope.launch { store.update(change) } }
    var session by remember { mutableStateOf<Session?>(null) }
    val externalEmulators = remember(context) { ExternalEmulators(context) }
    // Sesión iniciada en la bienvenida; pasa a `session` al acabar la despedida del profesor.
    var welcomed by remember { mutableStateOf<Session?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var rulesOpen by rememberSaveable { mutableStateOf(false) }
    var rulesEdit by rememberSaveable { mutableStateOf(false) }
    var profileId by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var roomHelp by rememberSaveable { mutableStateOf<dev.lockemon.ui.title.OakRoom?>(null) }
    var guidedRoom by rememberSaveable { mutableStateOf<OakPath?>(null) }
    var roomId by rememberSaveable { mutableStateOf<String?>(null) }
    var worldOpen by remember(pb, session) { mutableStateOf(false) }
    var worldPage by remember(pb, session) { mutableStateOf<WorldPage?>(null) }
    var worldTrail by remember(pb, session) { mutableStateOf(listOf<String?>(null)) }
    var identityOpen by rememberSaveable(roomId) { mutableStateOf(false) }
    var editedEmblem by rememberSaveable(roomId) { mutableStateOf(RoomEmblem.LEAF) }
    var tab by rememberSaveable(roomId) { mutableIntStateOf(0) }
    var credits by rememberSaveable { mutableStateOf(false) }
    var legal by rememberSaveable { mutableStateOf(false) }
    var versionOpen by rememberSaveable { mutableStateOf(false) }
    val installed = remember { installedVersion(context) }
    val updates = remember(pb) { UpdateChecker(pb, prefs, System::currentTimeMillis, installed.first) }
    // Versión nueva ya descargada y verificada, pendiente de que el jugador acepte instalarla.
    var update by rememberSaveable(pb.endpoint) { mutableStateOf<Pair<Release, File>?>(null) }
    suspend fun findUpdate(force: Boolean): Release? {
        val release = updates.check(force) ?: return null
        val file = UpdateWorker.download(context, pb.endpoint, release) ?: throw java.io.IOException("Descarga fallida")
        update = release to file
        return release
    }
    // Condiciones aceptadas por la cuenta; null mientras no se sabe (sin red no se pide nada).
    var terms by remember { mutableStateOf<String?>(null) }
    // Partida en curso (SHA-1 de la ROM, miembro). Se guarda para seguir en el juego al girar el móvil.
    var playing by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    var playingNds by rememberSaveable { mutableStateOf<dev.lockemon.nds.NdsEdition?>(null) }
    var playingVersion by rememberSaveable { mutableStateOf(GameVersion.EMERALD_ES) }
    var playingZx by rememberSaveable { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var leavingRoomId by remember(pb, session) { mutableStateOf<String?>(null) }
    var listFailed by remember(pb, session, roomId) { mutableStateOf(false) }
    var rooms by remember(pb, session) { mutableStateOf(emptyList<RoomCard>()) }
    var state by remember(roomId, pb, session) { mutableStateOf<RoomState?>(null) }
    val needData = roomId != null || profileId != null
    val ndsDataGame = (playingNds ?: state?.room?.game?.let(::ndsEdition))?.game
    var data by remember(ndsDataGame) { mutableStateOf<AssetGameData?>(null) }
    LaunchedEffect(ndsDataGame, needData || playing != null) {
        if ((needData || playing != null) && data == null) {
            data = withContext(Dispatchers.IO) { AssetGameData(context, ndsGame = ndsDataGame) }
        }
    }
    val pilot = remember(pb) { PilotRepository(pb) }
    var accountAvatar by remember(pb, session?.userId) { mutableStateOf("boy") }
    var trainer by remember(pb, profileId, session) { mutableStateOf<TrainerProfile?>(null) }
    var profileFailed by remember(pb, profileId, session) { mutableStateOf(false) }
    var retryTrainer by remember { mutableIntStateOf(0) }
    val economy = remember(pb) { EconomyRepository(pb) }
    var lastEconomy by remember(roomId, pb, session) { mutableStateOf<EconomyResult?>(null) }
    var lastSpin by remember(roomId, pb, session) { mutableStateOf<Pair<String, RouletteResult>?>(null) }
    val importer = remember { RomImporter(context) }
    val memberId = state?.members?.firstOrNull { it.isMe }?.memberId
    val activeUserId = session?.userId
    var uploadConflict by remember(pb, activeUserId, roomId, memberId) { mutableStateOf(false) }
    var dismissedConflict by rememberSaveable(pb.endpoint, roomId, activeUserId) { mutableStateOf(false) }
    var showRestore by rememberSaveable(pb.endpoint, roomId, activeUserId) { mutableStateOf(false) }
    var restoreRom by rememberSaveable(pb.endpoint, roomId, activeUserId) { mutableStateOf<String?>(null) }
    var notice by remember(pb.endpoint, roomId, activeUserId) { mutableStateOf<String?>(null) }

    fun savePath(member: String): File {
        require(member.matches(Regex("[a-z0-9]{1,15}")))
        val serverKey = java.util.UUID.nameUUIDFromBytes(pb.endpoint.toByteArray())
        return File(context.filesDir, "saves/$serverKey/$member.sav")
    }

    fun expire() {
        session = null
        terms = null
        update = null
        playing = null
        profileId = null
        rulesOpen = false
        scope.launch {
            pushRegistrationLock.withLock {
                try {
                    auth.logout()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    android.util.Log.w("LockemonPush", "No se pudo limpiar la sesión caducada")
                } finally {
                    push.scheduleRefresh()
                }
            }
        }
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
                409 -> e.serverMessage ?: "El estado de la sala ha cambiado. Actualiza e inténtalo de nuevo."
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
    fun loadWorld(trail: List<String?>) = act {
        val page = repo.world(trail.last())
        worldTrail = trail
        worldPage = page
    }
    LaunchedEffect(pilot, session?.userId) {
        val id = session?.userId ?: return@LaunchedEffect
        try {
            accountAvatar = pilot.avatar(id)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
    }
    LaunchedEffect(profileId, session, pilot, retryTrainer) {
        val id = profileId ?: return@LaunchedEffect
        if (session == null) return@LaunchedEffect
        profileFailed = false
        try {
            trainer = pilot.trainer(id)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (e is SessionExpiredException) fail(e) else profileFailed = true
        }
    }
    // Enlace o QR de invitación: se pregunta en cuanto hay sesión y no hay partida abierta (no se corta el juego).
    val invite by PendingInvite.code.collectAsState()
    fun requireRom(result: ImportResult): ImportResult.Ok = when (result) {
        is ImportResult.Ok -> result
        is ImportResult.WrongRom -> throw IllegalArgumentException("Elige una edición compatible de Pokémon que coincida con la de la sala")
        ImportResult.NdsBiosRequired -> throw IllegalArgumentException(
            "El área segura está cifrada. Usa un volcado descifrado o importa tus BIOS en OPCIONES → BIOS NDS.",
        )
        ImportResult.NotGba -> throw IllegalArgumentException("Elige una ROM compatible de Game Boy Advance o Nintendo DS")
    }
    val activePb = pb
    DisposableEffect(activePb) { onDispose { activePb.close() } }
    LaunchedEffect(Unit) {
        // La sesión guardada basta para entrar; se renueva después sin hacer esperar a la pantalla.
        try {
            session = auth.stored()
            if (session != null && roomId == null && guidedRoom == null && roomHelp == null) roomId = prefs.getString("last/${pb.endpoint}/${session!!.userId}", null)
        } catch (e: Exception) { fail(e) } finally { initialized = true }
        if (session != null) try { auth.refresh(); terms = auth.termsVersion.value } catch (e: Exception) { fail(e) }
    }
    // Tras aceptar las condiciones; sin red o sin servidor de versiones se calla y se reintenta en 12 h.
    LaunchedEffect(pb, session, terms) {
        if (session == null || terms != Legal.TERMS_VERSION) return@LaunchedEffect
        try { findUpdate(force = false) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    LaunchedEffect(pb, session) {
        if (session != null) try { SnapshotUploader.resume(context, pb, db) } catch (e: Exception) { fail(e) }
    }
    LaunchedEffect(pb, activeUserId, memberId) {
        if (activeUserId != null && memberId != null) {
            db.pendingSnapshots().hasConflict(pb.endpoint, activeUserId, memberId).collect { uploadConflict = it }
        }
    }
    LaunchedEffect(uploadConflict, playing) {
        if (uploadConflict && playing == null && !dismissedConflict) showRestore = true
        if (!uploadConflict) dismissedConflict = false
    }
    val pushRoom by PendingPushRoom.room.collectAsState()
    LaunchedEffect(pushRoom, session, terms, playing) {
        val requested = pushRoom ?: return@LaunchedEffect
        if (session != null && terms == Legal.TERMS_VERSION && playing == null) {
            profileId = null
            settings = false
            rulesOpen = false
            identityOpen = false
            credits = false
            legal = false
            versionOpen = false
            worldOpen = false
            roomHelp = null
            guidedRoom = null
            roomId = requested
            tab = Section.DIARIO.ordinal
            PendingPushRoom.room.compareAndSet(requested, null)
        }
    }

    var pushAllowed by remember { mutableStateOf(pushPermissionGranted(context)) }
    var askPush by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                pushAllowed = pushPermissionGranted(context)
                if (pushAllowed) askPush = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val pushPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pushAllowed = granted
    }
    LaunchedEffect(memberId, optionsLoaded, options.notifications, pushAllowed, push.available) {
        if (memberId != null && optionsLoaded && options.notifications && push.available && !pushAllowed &&
            !prefs.getBoolean("asked-push-permission", false)) {
            prefs.edit().putBoolean("asked-push-permission", true).apply()
            askPush = true
        }
    }
    LaunchedEffect(pb, session?.userId, terms, optionsLoaded, options.notifications, pushAllowed, push.available) {
        if (session == null || terms != Legal.TERMS_VERSION || !optionsLoaded || !push.available) return@LaunchedEffect
        try {
            withTimeout(10_000) {
                pushRegistrationLock.withLock {
                    if (options.notifications && pushAllowed) syncPushDevice(pb, push, enabled = true)
                    else revokePushDevice(pb, push)
                }
            }
        } catch (_: TimeoutCancellationException) {
            push.scheduleRefresh()
            android.util.Log.w("LockemonPush", "No se pudo sincronizar el dispositivo a tiempo")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            push.scheduleRefresh()
            android.util.Log.w("LockemonPush", "No se pudo sincronizar el dispositivo")
        }
    }
    LaunchedEffect(pb, session, roomId, playing, reload) {
        val user = session ?: return@LaunchedEffect
        val id = roomId
        prefs.edit().putString("last/${pb.endpoint}/${user.userId}", id).apply()
        if (playing == null) try {
            if (id == null) {
                rooms = pb.list("rooms", "", RoomDto.serializer(), sort = "name").map { RoomCard.of(it, runCatching { repo.cached(it.id) }.getOrNull()) }
                listFailed = false
            } else repo.room(id).collect { state = it }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val roomUnavailable = e is NoSuchElementException || e is PocketBaseException && e.status in setOf(403, 404)
            // El colector puede terminar antes de que Compose procese la cancelación al salir de la sala.
            if (id != null && (id != roomId || (id == leavingRoomId && roomUnavailable))) return@LaunchedEffect
            if (id == null) listFailed = true
            else if (roomUnavailable || e is PocketBaseException && e.status == 401) {
                state = null
                roomId = null
            }
            fail(e)
        }
    }
    suspend fun externalTarget(): ExternalEmulators.Target? {
        val user = checkNotNull(session)
        val packageName = store.emulator(pb.endpoint, user.userId).first() ?: return null
        return externalEmulators.target(packageName)
            ?: throw IllegalStateException("El emulador elegido ya no está disponible. Cámbialo en Opciones.")
    }
    fun openExternal(target: ExternalEmulators.Target, rom: File? = null) {
        try {
            context.startActivity(externalEmulators.intent(target, rom))
        } catch (_: ActivityNotFoundException) {
            throw IllegalStateException("El emulador elegido ya no está disponible. Cámbialo en Opciones.")
        } catch (_: SecurityException) {
            throw IllegalStateException("Android no permitió abrir el emulador elegido. Prueba otra app en Opciones.")
        }
    }
    fun openIntegrated(romHash: String, member: String) {
        playingNds = state?.room?.game?.let(::ndsEdition)
        check(state?.room?.platform != Platform.NDS || playingNds != null) { "Esta edición de Nintendo DS aún no está disponible." }
        playingZx = state?.room?.rules?.randomizer?.version in 2..3
        playingVersion = state?.room?.gameVersion ?: GameVersion.EMERALD_ES
        playing = romHash to member
    }
    suspend fun startWithRom(rom: File, member: MemberView, target: ExternalEmulators.Target?) {
        if (target != null) {
            openExternal(target, if (target.opensRom) rom else null)
            return
        }
        val id = checkNotNull(roomId)
        val file = savePath(member.memberId)
        // El emulador espera las escrituras locales al arrancar, incluso mientras muestra el menú de pausa.
        val localExists = pendingSaves[file] != null || withContext(Dispatchers.IO) { hasLocalSave(file) }
        val shouldOfferRestore = uploadConflict || (!localExists && try {
            pb.backup(id, state?.room?.platform ?: Platform.GBA) != null
        } catch (e: java.io.IOException) {
            // Si aún no hay progreso conocido, se puede empezar una partida sin conexión.
            if (member.summary != null || !e.isRetryablePocketBaseFailure()) throw e
            false
        })
        if (roomId != id || memberId != member.memberId) return
        if (shouldOfferRestore) {
            restoreRom = rom.nameWithoutExtension
            showRestore = true
        } else {
            openIntegrated(rom.nameWithoutExtension, member.memberId)
        }
    }
    suspend fun prepareRoomRom(base: File, room: dev.lockemon.data.RoomDto, memberId: String): File {
        val options = room.rules?.randomizer ?: return base
        if (!options.personal) return importer.randomize(base, options, room.romSha1)
        require(room.romSha1 == options.recipeHash()) { "Los ajustes del randomizado difieren de los de la sala." }
        return importer.randomize(base, options, playerKey = "${room.id}:$memberId")
    }
    val roomPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val room = state?.room
        val me = state?.members?.firstOrNull { it.isMe }
        if (uri != null && room != null && me != null) act {
            val target = if (room.platform == Platform.NDS) null else externalTarget()
            val options = room.rules?.randomizer
            val imported = requireRom(importer.import(
                uri, options?.originalHash() ?: room.romSha1,
                legacyRoom = options == null && room.game == "emerald-es", platform = room.platform,
            ))
            require(room.platform != Platform.NDS || room.game == imported.gameCode) {
                "La edición de Nintendo DS debe coincidir con la sala."
            }
            val rom = prepareRoomRom(imported.file, room, me.memberId)
            startWithRom(rom, me, target)
        }
    }
    BackHandler(enabled = playing == null && (credits || settings || rulesOpen || identityOpen || profileId != null || worldOpen || roomId != null)) {
        when {
            profileId != null -> profileId = null
            identityOpen -> identityOpen = false
            rulesOpen -> rulesOpen = false
            credits -> credits = false
            settings -> settings = false
            worldOpen -> worldOpen = false
            else -> roomId = null
        }
    }
    // Cierra la sesión; con otra dirección, cambia también de servidor.
    fun signOut(url: String) = act {
        pushRegistrationLock.withLock {
            var retryRevocation = false
            try {
                revokePushDevice(pb, push)
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                retryRevocation = true
                android.util.Log.w("LockemonPush", "No se pudo retirar el dispositivo al cerrar sesión")
            }
            auth.logout()
            if (retryRevocation) push.scheduleRefresh()
        }
        session = null; terms = null; playing = null; settings = false; credits = false; legal = false; roomId = null
        profileId = null; rulesOpen = false; update = null
        versionOpen = false; worldOpen = false; identityOpen = false
        if (url != pb.endpoint) {
            prefs.edit().putString("server", url).apply()
            pb = PocketBaseClient(url, engine())
        }
    }
    // Cerrar sesión o cambiar de servidor en partida: el emulador guarda y sale primero. Se guarda,
    // así sigue pendiente si se gira el móvil mientras pone «Guardando…».
    var leavingTo by rememberSaveable { mutableStateOf<String?>(null) }
    fun leave(url: String) {
        if (playing == null) return signOut(url)
        leavingTo = url
        settings = false
        credits = false
        legal = false
    }
    // Sin partida (salió tras guardar o caducó la sesión) se hace lo pendiente.
    LaunchedEffect(playing, leavingTo) {
        val url = leavingTo
        if (playing == null && url != null) { leavingTo = null; signOut(url) }
    }
    val current = state
    val gameData = data
    var local by rememberSaveable { mutableStateOf<LocalEntry?>(null) }
    var online by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pushRoom, invite) {
        if (pushRoom != null || invite != null) online = true
    }
    val menuAudio = dev.lockemon.ui.gba.LocalMenuAudio.current
    val area = when {
        local != null -> MusicChoice.TRAIL
        !online -> MusicChoice.HOME
        roomId != null && tab == Section.TORNEOS.ordinal -> MusicChoice.ARENA
        else -> MusicChoice.PLAZA
    }
    LaunchedEffect(menuAudio, area) { menuAudio?.area(area) }
    LaunchedEffect(roomId, roomHelp) {
        if (roomId != null) roomHelp?.let { tab = it.section.ordinal }
    }
    val entry = local
    BackHandler(entry == null && online && session != null && playing == null && roomId == null && !settings && !credits &&
        !worldOpen && !legal && !versionOpen && !busy && profileId == null) { online = false }
    if (!online || entry != null) {
        val startRoom: (OakPath) -> Unit = {
            roomHelp = null
            guidedRoom = it
            roomId = null
            online = true
        }
        dev.lockemon.ui.title.OakHost({ local = it }, startRoom, { topic ->
            roomHelp = topic
            guidedRoom = null
            roomId = null
            online = true
        }) {
            if (entry != null) {
                AppPage(false, ConsoleBody) {
                    LocalPlay(::saveOptions, { local = null }, entry == LocalEntry.RESUME, entry == LocalEntry.LIBRARY)
                }
            } else {
                AdventureHome(accountAvatar, { local = it }, {
                    roomHelp = null
                    guidedRoom = null
                    online = true
                }, ::saveOptions, startRoom)
            }
        }
    } else TitleGate(if (initialized) session != null else null, welcome = {
        // Cliente para la dirección elegida en la bienvenida; uno nuevo si no es la actual.
        suspend fun <T> withServer(url: String, block: suspend (PocketBaseClient, AuthRepository) -> T): T {
            val client = if (url == pb.endpoint) pb else PocketBaseClient(url, engine())
            try {
                return block(client, if (client === pb) auth else accounts(client, context))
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
                    terms = accounts.termsVersion.value
                    prefs.edit().putString("server", url).apply()
                    pb = client
                }
            },
            resetPassword = { url, email ->
                withServer(url) { client, _ -> client.requestPasswordReset(email) }
            },
            onDone = { session = welcomed; roomId = null; playing = null },
            onExit = { roomHelp = null; guidedRoom = null; online = false },
        )
    }, startImmediately = true) { if (session != null && terms != null && terms != Legal.TERMS_VERSION) {
        AppPage(busy, GbaMenuSky) {
            TermsGate(onAccept = { act { pb.acceptTerms(); terms = Legal.TERMS_VERSION } }, onLogout = { leave(pb.endpoint) })
        }
    } else AppPage(busy, bars = when {
        credits -> Color.Black
        legal || versionOpen || settings -> GbaMenuSky
        playing != null && gameData != null -> ConsoleBody
        else -> GbaMenuSky
    }) {
        val me = current?.members?.firstOrNull { it.isMe }
        val game = playing
        // En partida, OPCIONES y créditos se abren encima del emulador, que sigue en pausa debajo.
        Box(Modifier.fillMaxSize()) {
            // Al volver a crear la pantalla (girar el móvil) el emulador espera a los datos del juego, no a la sala.
            if (game != null && gameData != null) {
                val (romSha1, memberId) = game
                val romFile = File(context.filesDir, "roms/$romSha1.${if (playingNds == null) "gba" else "nds"}")
                var randomData by remember(game, gameData, playingZx) { mutableStateOf<GameData?>(null) }
                LaunchedEffect(game, gameData, playingZx) {
                    if (playingZx) {
                        try {
                            randomData = withContext(Dispatchers.IO) { ZxGameData.read(romFile, gameData) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            playing = null
                            fail(e)
                        }
                    }
                }
                val saveData = if (playingZx) randomData else gameData
                // El remolino se abre sobre el emulador, que arranca a la vez.
                if (saveData != null) Box(Modifier.fillMaxSize()) {
                    val version = playingVersion
                    val uploader = remember(pb, memberId, saveData, version, playingNds) {
                        SnapshotUploader.forMember(context, pb, db, memberId, version, playingNds) { saveData.species(it)?.growthRate ?: GrowthRate.MEDIUM_FAST }
                    }
                    // La sala no se escucha en partida: se cuenta lo que sigue pendiente tras aplicar al arrancar.
                    var pendingRewards by remember(memberId) { mutableStateOf(0) }
                    val assistant = remember(saveData, version, playingNds, state) {
                        GameAssistantData(saveData, version, playingNds, state)
                    }
                    EmulatorScreen(romFile,
                        savePath(memberId), { playing = null }, uploader::enqueue,
                        onSettings = { settings = true }, covered = settings || credits, leaveNow = leavingTo != null,
                        prepareSave = { sav ->
                            val edits = PendingEditsRepository(pb)
                            syncPending(sav, { edits.pending(memberId) },
                                { id, result -> edits.ack(id, result == EditResult.Applied, (result as? EditResult.Failed)?.reason) },
                                saveData, version, playingNds) { writeSave(sav, it, edition = playingNds) }
                            pendingRewards = edits.pending(memberId).size
                        },
                        pendingRewards = pendingRewards, edition = playingNds,
                        assistant = assistant, onAssistOptions = ::saveOptions,
                        onSpeed = { saveOptions { it.copy(speed = nextSpeed(it.speed)) } })
                    var swirling by rememberSaveable { mutableStateOf(true) }
                    if (swirling) BattleSwirl({ swirling = false })
                }
                // Compuesto después del emulador, así atrás cierra la página y no el menú de pausa.
                BackHandler(enabled = credits || settings) { if (credits) credits = false else settings = false }
            }
            if (game == null || credits || settings) {
                val page = when {
                    credits -> "credits"
                    legal -> "legal"
                    versionOpen -> "version"
                    profileId != null -> "profile"
                    rulesOpen -> "rules"
                    identityOpen && current != null -> "identity"
                    settings -> "settings"
                    roomId == null && worldOpen -> "world"
                    roomId == null -> "picker"
                    current == null || gameData == null -> "loading"
                    else -> "room"
                }
                // Sin esto, tocar el fondo de OPCIONES llegaría al menú de pausa que queda debajo.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
                    FadeTransition(page) { when (it) {
                        "credits" -> CreditsScreen { credits = false }
                        "legal" -> LegalScreen(onDelete = { pb.deleteAccount(it) }, onDeleted = { leave(pb.endpoint) },
                            onBack = { legal = false })
                        "version" -> VersionScreen(installed.second, { updates.lastCheck }, { findUpdate(force = true) },
                            onBack = { versionOpen = false })
                        "profile" -> key(profileId) {
                            TrainerScreen(trainer, gameData, editable = session?.userId == profileId,
                                busy = busy, failed = profileFailed, onRetry = { retryTrainer++ },
                                onSave = { avatar, banner, title, done ->
                                    profileId?.let { id ->
                                        act {
                                            pilot.customize(id, avatar, banner, title)
                                            if (profileId == id) {
                                                trainer = trainer?.copy(avatar = avatar, banner = banner, title = title)
                                                done()
                                            }
                                            if (session?.userId == id) accountAvatar = avatar
                                        }
                                    }
                                }, onClose = { profileId = null })
                        }
                        "rules" -> current?.let { st ->
                            ReglamentoScreen(onChoose = { rules ->
                                act {
                                    val saved = repo.changeRules(st.room.id, rules)
                                    state?.takeIf { it.room.id == st.room.id }?.let {
                                        state = it.copy(room = it.room.copy(rules = saved))
                                    }
                                    rulesOpen = false
                                    reload++
                                }
                            }, onBack = { rulesOpen = false }, initial = st.room.rules ?: Rules(),
                                editable = rulesEdit && session?.userId in st.room.admins, busy = busy, nds = st.room.platform == Platform.NDS)
                        }
                        "identity" -> current?.room?.takeIf { it.owner == session?.userId }?.let { room ->
                            RoomIdentityScreen("IDENTIDAD DE LA SALA", room.name, room.access, editedEmblem,
                                onEmblem = { editedEmblem = it }, onBack = { identityOpen = false }, busy = busy,
                                onAccept = { name -> act {
                                    repo.changeIdentity(room.id, name, editedEmblem)
                                    state = state?.let { latest ->
                                        if (latest.room.id == room.id) latest.copy(room = latest.room.copy(name = name, emblem = editedEmblem.id))
                                        else latest
                                    }
                                    identityOpen = false
                                    reload++
                                } })
                        }
                        "world" -> WorldScreen(worldPage, busy, worldTrail.size > 1, rooms.map { card -> card.room.id }.toSet(),
                            onLoad = { loadWorld(worldTrail) },
                            onPrevious = { if (worldTrail.size > 1) loadWorld(worldTrail.dropLast(1)) },
                            onNext = { worldPage?.next?.let { cursor -> loadWorld(worldTrail + cursor) } },
                            onOpen = { room ->
                                if (rooms.any { card -> card.room.id == room.id }) {
                                    roomId = room.id
                                    worldOpen = false
                                } else act {
                                    roomId = repo.joinPublic(room.id)
                                    worldOpen = false
                                }
                            }, onBack = { worldOpen = false })
                        "settings" -> {
                            val accountId = session?.userId
                            val endpoint = pb.endpoint
                            val emulator = remember(endpoint, accountId) {
                                accountId?.let { store.emulator(endpoint, it) }
                            }
                            OptionsScreen(options, ::saveOptions, endpoint, ::leave, { credits = true },
                                { leave(endpoint) }, onBack = { settings = false }, onLegal = { legal = true }, onVersion = { versionOpen = true },
                                onEnableNotifications = {
                                    if (session != null && push.available && !pushPermissionGranted(context)) {
                                        prefs.edit().putBoolean("asked-push-permission", true).apply()
                                        askPush = true
                                    }
                                },
                                onClose = current?.takeIf { st -> game != null && !st.room.finished && session?.userId in st.room.admins }
                                    ?.let { st -> { act { repo.close(st.room.id); reload++ } } },
                                onRules = current?.let { { rulesEdit = game != null; rulesOpen = true } },
                                onLeaveRoom = if (current != null && game == null && me != null) ({
                                    act {
                                        val id = current.room.id
                                        leavingRoomId = id
                                        try {
                                            repo.leave(id, me.memberId)
                                            rooms = rooms.filterNot { it.room.id == id }
                                            settings = false
                                            roomId = null
                                        } finally {
                                            leavingRoomId = null
                                            if (roomId == id) reload++
                                        }
                                    }
                                }) else null,
                                emulatorPackage = emulator?.collectAsState(initial = null)?.value,
                                onEmulatorChange = accountId?.let { id ->
                                    { packageName, done ->
                                        act {
                                            store.setEmulator(endpoint, id, packageName)
                                            done()
                                        }
                                    }
                                })
                        }
                        "picker" -> SalaPickerScreen(rooms, busy, { roomId = it }, { act { roomId = repo.join(it) } },
                            { setup, uri, rules, platform -> act {
                                val imported = requireRom(importer.import(uri, null, platform = platform))
                                val base = imported.file
                                val options = rules.randomizer?.let {
                                    if (base.nameWithoutExtension == EmeraldRandomizer.BASE_SHA1) it
                                    else it.copy(version = 3, sourceSha1 = base.nameWithoutExtension)
                                }
                                val romHash = when {
                                    options == null -> base.nameWithoutExtension
                                    options.personal -> importer.preparePersonalRecipe(base, options)
                                    else -> importer.randomize(base, options).nameWithoutExtension
                                }
                                val code = imported.gameCode
                                roomId = repo.create(setup, romHash, rules.copy(randomizer = options), if (code == "BPES") "emerald-es" else code)
                            } },
                            { settings = true },
                            helpSection = roomHelp?.section?.label, closeHelp = { roomHelp = null },
                            guidedRoom = guidedRoom, onGuidanceUsed = { guidedRoom = null },
                            onRetry = if (listFailed) ({ reload++ }) else null,
                            onProfile = { profileId = session?.userId },
                            avatar = accountAvatar,
                            onWorld = {
                                worldTrail = listOf(null)
                                worldPage = null
                                worldOpen = true
                                loadWorld(worldTrail)
                            },
                            onScan = if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) null
                            else ({
                                GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()).startScan()
                                    .addOnSuccessListener { code ->
                                        val raw = code.rawValue
                                        val found = codeFromLink(raw) ?: raw?.trim()?.uppercase()?.takeIf { it.matches(Regex("[A-HJ-NP-Z2-9]{6}")) }
                                        if (found != null) PendingInvite.code.value = found else error = "Ese QR no es una invitación de Lockemon."
                                    }
                            }))
                        "loading" -> Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextBox(Modifier.fillMaxWidth()) { Text("Cargando la sala…", style = gbaText()) }
                            if (error == null) GbaLoadingDots()
                            MenuWindow(listOf(MenuOption("ACTUALIZAR LA SALA", "reload") { reload++ },
                                MenuOption("VOLVER A MIS SALAS", "back-rooms") { roomId = null }))
                        }
                        else -> if (current != null && gameData != null) Column(Modifier.fillMaxSize().background(GbaMenuSky)) {
                            val rom = File(context.filesDir, "roms/${current.room.romSha1}.${if (current.room.platform == Platform.NDS) "nds" else "gba"}")
                            val isAdmin = session?.userId in current.room.admins
                            val sections = buildList {
                                addAll(listOf(Section.DIARIO, Section.PARTIDA, Section.PREMIOS, Section.TORNEOS))
                                if (isAdmin) add(Section.ADMIN)
                            }
                            val section = sections.firstOrNull { it.ordinal == tab } ?: Section.DIARIO
                            val openProfile = { profileId = session?.userId }
                            val openRooms = { roomId = null }
                            val openOptions = { settings = true }
                            if (section != Section.DIARIO) {
                                RoomTopBar(current.room, accountAvatar, openRooms, openOptions, openProfile,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            Box(Modifier.weight(1f)) {
                                val clipboard = LocalClipboardManager.current
                                var inviting by rememberSaveable(current.room.id) { mutableStateOf(false) }
                                if (inviting) Dialog(onDismissRequest = { inviting = false }) {
                                    InviteWindow(current.room.name, current.room.inviteCode, onShare = {
                                        context.startActivity(shareIntent(current.room.name, current.room.inviteCode))
                                    }, onCopy = {
                                        clipboard.setText(AnnotatedString(inviteText(current.room.name, current.room.inviteCode)))
                                    }, onClose = { inviting = false })
                                }
                                when (section) {
                                    Section.DIARIO -> DiarioScreen(current, gameData, onRooms = openRooms, onOptions = openOptions,
                                        onShareCode = { inviting = true }, onGift = if (!isAdmin) null else { memberId, edit ->
                                            act { PendingEditsRepository(pb).send(current.room.id, memberId, edit) }
                                        }, onProfile = { profileId = it }, avatar = accountAvatar, onMyProfile = openProfile,
                                        onRewards = { tab = Section.PREMIOS.ordinal },
                                        onReact = { event, kind, active -> act {
                                            repo.setReaction(event.id, kind, active)
                                            val latest = state
                                            val user = session?.userId
                                            if (latest?.room?.id == event.room && user != null) {
                                                val own = EventReaction(event.id, user, kind)
                                                val reactions = latest.reactions.orEmpty().filterNot { it == own }
                                                state = latest.copy(reactions = if (active) reactions + own else reactions)
                                            }
                                        } }) {
                                        if (me == null) {
                                            error = "Actualiza la sala para cargar tu jugador"
                                            reload++
                                        } else act {
                                            val target = if (current.room.platform == Platform.NDS) null else externalTarget()
                                            val options = current.room.rules?.randomizer
                                            val base = options?.let { File(rom.parentFile, "${it.originalHash()}.${rom.extension}") }
                                            when {
                                                target != null && !target.opensRom && options != null ->
                                                    throw IllegalStateException("Elige el emulador integrado para abrir la ROM randomizada de esta sala.")
                                                target != null && !target.opensRom -> openExternal(target)
                                                options?.personal != true && rom.isFile -> startWithRom(rom, me, target)
                                                options != null && base?.isFile == true -> startWithRom(
                                                    prepareRoomRom(base, current.room, me.memberId), me, target,
                                                )
                                                else -> roomPicker.launch(arrayOf("*/*"))
                                            }
                                        }
                                    }
                                    Section.PARTIDA -> PartidaScreen(current, gameData,
                                        onRestore = if (me?.summary != null || uploadConflict || current.room.platform == Platform.NDS) ({ showRestore = true }) else null,
                                    ) { rulesEdit = false; rulesOpen = true }
                                    Section.PREMIOS -> RewardsScreen(
                                        current, gameData, busy, lastSpin,
                                        onSpin = { id -> act { lastSpin = id to pilot.spin(id); reload++ } },
                                        loadEconomy = { economy.status(current.room.id) }, refresh = reload, economyResult = lastEconomy,
                                        onClaim = { action, item, nonce -> act {
                                            try {
                                                lastEconomy = economy.claim(current.room.id, action, item, nonce)
                                            } catch (e: PocketBaseException) {
                                                if (action != "shop_offer" || e.status != 409) throw e
                                                error = e.serverMessage ?: "La oferta ya no está disponible."
                                            }
                                            reload++
                                        } },
                                    )
                                    Section.TORNEOS -> {
                                        val party = me?.summary?.party.orEmpty()
                                        val team = remember(party, gameData) {
                                            ShowdownExport.team(party, gameData).takeIf { it.isNotBlank() }
                                        }
                                        TournamentsScreen(
                                            state = current,
                                            repository = remember(pb) { TournamentRepository(pb) },
                                            user = session?.userId.orEmpty(),
                                            admin = isAdmin,
                                            team = team,
                                            onCopyTeam = team?.let { text -> { clipboard.setText(AnnotatedString(text)) } },
                                        )
                                    }
                                    Section.ADMIN -> AdminScreen(current, gameData, busy,
                                        onRules = { rulesEdit = true; rulesOpen = true },
                                        onIdentity = if (current.room.owner != session?.userId) null else ({
                                            editedEmblem = RoomEmblem.from(current.room.emblem)
                                            identityOpen = true
                                        }),
                                        onGift = { memberId, edit -> act { PendingEditsRepository(pb).send(current.room.id, memberId, edit) } },
                                        onCloseLocke = { act { repo.close(current.room.id); reload++ } },
                                        onResetBaseline = { member -> act {
                                            repo.resetBaseline(current.room.id, member)
                                            notice = "La próxima subida fijará la nueva base de guardado."
                                        } },
                                        onSetAdmin = { member, admin -> act { repo.setAdmin(current.room.id, member, admin); reload++ } },
                                        onKick = { member -> act { repo.kick(current.room.id, member); reload++ } })
                                }
                            }
                            roomHelp?.let { topic ->
                                dev.lockemon.ui.title.OakRoomTip(topic) { roomHelp = null }
                            }
                            SectionTabs(sections, section, { roomHelp = null; tab = it.ordinal }, practice = roomHelp?.section)
                        }
                    } }
                }
            }
        }
    } }
    if (entry != null) return
    if (askPush && session != null && (playing == null || settings)) Dialog(onDismissRequest = { askPush = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextBox(Modifier.fillMaxWidth()) {
                Text("¿Quieres enterarte cuando tus amigos capturen, caigan o ganen medallas?", style = gbaText())
            }
            MenuWindow(listOf(
                MenuOption("AHORA NO", "skip-push") { askPush = false },
                MenuOption("ACTIVAR AVISOS", "allow-push") {
                    askPush = false
                    if (android.os.Build.VERSION.SDK_INT >= 33) pushPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                MenuOption("AJUSTES DE ANDROID", "push-settings") {
                    askPush = false
                    try {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: ActivityNotFoundException) {
                        error = "Abre Ajustes de Android y busca Lockemon en Notificaciones."
                    }
                },
            ), modifier = Modifier.fillMaxWidth(), requestFocusOnStart = true)
        }
    }
    val restoreRoom = current?.room
    val restoreMember = memberId
    if (showRestore && playing == null && restoreRoom != null && restoreMember != null) {
        fun dismissRestore() {
            showRestore = false
            if (uploadConflict) dismissedConflict = true
            restoreRom = null
        }
        SaveRestoreDialog(
            conflict = uploadConflict,
            canPlayWithoutRestoring = restoreRom != null,
            busy = busy,
            onCancel = ::dismissRestore,
            onPlayWithoutRestoring = {
                restoreRom?.let { openIntegrated(it, restoreMember) }
                dismissRestore()
            },
            onRestore = { act {
                val path = savePath(restoreMember)
                val hash = restoreRom
                pendingSaves[path]?.join()
                repo.restore(restoreRoom, restoreMember, AtomicFile(path))
                if (roomId == restoreRoom.id && memberId == restoreMember) {
                    dismissRestore()
                    if (hash == null) notice = "Guardado restaurado en este dispositivo."
                    else openIntegrated(hash, restoreMember)
                }
            } },
        )
    }
    notice?.let { message ->
        Dialog(onDismissRequest = { notice = null }) {
            Column {
                TextBox(Modifier.fillMaxWidth()) { Text(message, style = gbaText()) }
                MenuWindow(listOf(MenuOption("ACEPTAR", "dismiss-notice") { notice = null }), Modifier.fillMaxWidth())
            }
        }
    }

    val asking = invite?.takeIf { session != null && playing == null && error == null && !showRestore && notice == null }
    if (asking != null) Dialog(onDismissRequest = { PendingInvite.code.value = null }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextBox(Modifier.fillMaxWidth()) { Text("¿Quieres unirte a la sala con el código $asking?", style = gbaText()) }
            MenuWindow(listOf(
                MenuOption("UNIRME", "join-invite") { PendingInvite.code.value = null; online = true; act { roomId = repo.join(asking) } },
                MenuOption("AHORA NO", "skip-invite") { PendingInvite.code.value = null },
            ), requestFocusOnStart = true)
        }
    }
    update?.takeIf { session != null && terms == Legal.TERMS_VERSION && it.first.isNewerThan(installed.first) &&
        asking == null && error == null && !showRestore && notice == null && (playing == null || settings) }?.let { (release, file) ->
        Dialog(onDismissRequest = { update = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogBox(listOf("Hay versión nueva (${release.versionName}). ¿Actualizar?"), LocalTextSpeed.current, {},
                    requestFocusOnStart = false)
                ChoiceMenu(listOf("SÍ", "LUEGO"), {
                    // Sin permiso para instalar, el aviso sigue al volver del ajuste del sistema.
                    if (it != 0 || context.packageManager.canRequestPackageInstalls()) update = null
                    if (it == 0) try { installApk(context, file) } catch (e: Exception) {
                        update = null
                        error = "No se ha podido instalar la actualización. Búscala otra vez en OPCIONES → VERSIÓN."
                    }
                }, onB = { update = null })
            }
        }
    }
    error?.let { message ->
        Dialog(onDismissRequest = { error = null }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextBox(Modifier.fillMaxWidth()) { Text(message, style = gbaText()) }
                MenuWindow(listOf(MenuOption("ENTENDIDO", "ok-error") { error = null }), requestFocusOnStart = true)
            }
        }
    }
}

/**
 * Página de la app bajo las barras del sistema, con la barra de progreso mientras hay una operación en curso.
 * La franja de las barras se pinta con [bars], el fondo de la página visible, y sus iconos se ven sobre él.
 */
@Composable
private fun AppPage(busy: Boolean, bars: Color, content: @Composable ColumnScope.() -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .firstNotNullOfOrNull { it as? Activity }?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            val darkIcons = bars.luminance() > 0.18f
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
    Column(Modifier.fillMaxSize().background(bars).systemBarsPadding()) {
        if (busy) GbaLoadingBar(Modifier.fillMaxWidth())
        content()
    }
}
