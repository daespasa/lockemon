package dev.lockemon.ui.title

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lockemon.data.GameOptions
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.game.RecentGame
import dev.lockemon.game.recentGames
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.TrainerSprite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LocalEntry { NEW, RESUME, LIBRARY }

@Composable
internal fun AdventureHome(
    avatar: String, local: (LocalEntry) -> Unit, friends: () -> Unit,
    change: ((GameOptions) -> GameOptions) -> Unit,
    startRoom: (OakPath) -> Unit = { friends() },
) {
    val context = LocalContext.current.applicationContext
    val entries by produceState<List<RecentGame>?>(null) {
        value = withContext(Dispatchers.IO) {
            recentGames(context.filesDir, context.getSharedPreferences("local_play", 0))
        }
    }
    val options = LocalGameOptions.current
    var trainer by rememberSaveable { mutableStateOf(false) }
    val guidePrefs = remember { context.getSharedPreferences("oak_guide", 0) }
    var first by remember { mutableStateOf(!guidePrefs.getBoolean("seen", false)) }
    var guide by rememberSaveable { mutableStateOf(false) }
    fun seen() {
        first = false
        guidePrefs.edit().putBoolean("seen", true).apply()
    }
    var soundPanel by rememberSaveable { mutableStateOf(false) }
    var comfort by rememberSaveable { mutableStateOf(false) }
    var restoreComfort by remember { mutableStateOf(false) }
    fun closeComfort() {
        restoreComfort = true
        comfort = false
    }
    val oak = LocalOak.current
    val stop = oak?.stop
    LaunchedEffect(stop) {
        if (stop != null) {
            guide = false
            trainer = stop.page != OakPage.HOME
            comfort = stop.page == OakPage.COMFORT
            soundPanel = stop.page == OakPage.AUDIO
            restoreComfort = false
        }
    }
    if (soundPanel) {
        dev.lockemon.ui.ajustes.SoundOptions(options, change) { soundPanel = false }
        return
    }
    BackHandler(comfort) { closeComfort() }
    BackHandler(trainer && !guide && !comfort) { trainer = false }
    val wide = Modifier.fillMaxWidth()
    val focus = remember { FocusRequester() }
    val comfortFocus = remember { FocusRequester() }
    val firstAction = wide.focusRequester(focus)
    LaunchedEffect(trainer, entries != null, guide, comfort) {
        if (restoreComfort && trainer && !comfort) {
            comfortFocus.requestFocus()
            restoreComfort = false
        } else if (!guide && stop == null) focus.requestFocus()
    }
    Column(Modifier.fillMaxSize().testTag("title").drawBehind {
        val unit = 3.dp.roundToPx().coerceAtLeast(1)
        drawSky(unit)
        drawClouds(unit, 0f)
    }.safeDrawingPadding().then(if (guide) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(if (guide) 12.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        if (!guide) Image(rememberVectorPainter(LockemonLogo), "Lockemon",
            Modifier.widthIn(max = 300.dp).fillMaxWidth(.9f).aspectRatio(5.2f))
        val last = entries?.firstOrNull()
        if (comfort) {
            Comfort(change, firstAction)
            RoomAction("VOLVER", "comfort-back", { closeComfort() }, wide)
        } else if (guide) {
            OakGuide { path ->
                seen()
                guide = false
                if (path != null) trainer = false
                when (path) {
                    OakPath.LOCAL -> local(LocalEntry.NEW)
                    OakPath.CREATE, OakPath.JOIN -> startRoom(path)
                    else -> Unit
                }
            }
        } else if (trainer) {
            TabCard("MI ENTRENADOR", Section.TORNEOS.color, wide) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrainerSprite(avatar, 72)
                    Text("Partidas locales recientes · ${entries?.size ?: 0}", style = gbaText())
                }
            }
            if (last != null) RoomAction("MIS PARTIDAS", "home-library", { local(LocalEntry.LIBRARY) }, firstAction)
            RoomAction("SONIDO · ${if (options.sound) "SÍ" else "NO"}", "home-sound",
                { change { it.copy(sound = !it.sound) } }, if (last == null) firstAction else wide, checked = options.sound)
            RoomAction("OPCIONES DE SONIDO", "home-audio", { soundPanel = true }, wide,
                detail = "Temas, juego y efectos")
            RoomAction("MÚSICA DE MENÚ · ${if (options.menuMusic) "SÍ" else "NO"}", "home-music",
                { change { it.copy(menuMusic = !it.menuMusic) } }, wide, enabled = options.sound, checked = options.menuMusic)
            RoomAction("EFECTOS DE MENÚ · ${if (options.menuEffects) "SÍ" else "NO"}", "home-effects",
                { change { it.copy(menuEffects = !it.menuEffects) } }, wide, enabled = options.sound, checked = options.menuEffects)
            RoomAction("VIBRACIÓN · ${if (options.vibration) "SÍ" else "NO"}", "home-vibration",
                { change { it.copy(vibration = !it.vibration) } }, wide, checked = options.vibration)
            RoomAction("ACCESIBILIDAD", "home-comfort", { comfort = true }, wide.focusRequester(comfortFocus),
                detail = "Lectura, contraste y modo zurdo")
            if (oak != null) RoomAction("HABLAR CON OAK", "oak-talk", { seen(); oak.ask() }, wide,
                detail = "Preguntas y ayuda en cada pantalla")
            RoomAction("TUTORIAL DE OAK", "oak-replay", { guide = true }, wide)
            RoomAction("VOLVER", "home-back", { trainer = false }, wide)
        } else {
            if (stop == null && first && entries?.isEmpty() == true) {
                TextBox(wide) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrainerSprite("oak", 72)
                        Column {
                            Text("¡Hola! Soy Oak.", style = gbaText())
                            RoomAction("GUÍAME", "oak-open", {
                                seen()
                                if (oak == null) guide = true else oak.start()
                            }, wide)
                        }
                    }
                }
            }
            GbaWindow {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Qué quieres hacer?", Modifier.semantics { heading() }, style = gbaText())
                    if (last != null) RoomAction("CONTINUAR AVENTURA", "home-resume",
                        { local(LocalEntry.RESUME) }, firstAction, tone = Section.PREMIOS.color,
                        detail = listOf(last.game.file.extension.uppercase(), last.variant).filter { it.isNotBlank() }.joinToString(" · "))
                    RoomAction("NUEVA AVENTURA", "home-new", { seen(); local(LocalEntry.NEW) }, if (last == null) firstAction else wide,
                        tone = if (last == null) Section.PREMIOS.color else androidx.compose.ui.graphics.Color.White,
                        detail = "Juega en este móvil sin cuenta")
                    RoomAction("JUGAR CON AMIGOS", "home-friends", { seen(); friends() }, wide,
                        detail = "Salas, invitaciones y torneos")
                    RoomAction("MI ENTRENADOR", "home-trainer", { trainer = true }, wide,
                        detail = "Partidas, accesibilidad y ayuda")
                }
            }
        }
    }
}
