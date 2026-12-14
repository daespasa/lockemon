package dev.lockemon.ui.title

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.TrainerSprite

internal enum class OakRoom(val section: Section, val question: String, val tip: String) {
    DIARY(Section.DIARIO, "¿Dónde veo el progreso del grupo?",
        "El Diario reúne las novedades de tu sala. Abre la ficha de un entrenador para ver su progreso."),
    TEAM(Section.PARTIDA, "¿Dónde consulto mi partida?",
        "En Partida revisa tu equipo. Guarda dentro del juego para actualizar la información de la sala."),
    GIFTS(Section.PREMIOS, "¿Cómo consigo premios?",
        "En Premios revisa las tiradas disponibles y las recompensas. Consulta las probabilidades antes de girar."),
    CUP(Section.TORNEOS, "¿Cómo participo en un torneo?",
        "En Torneos elige una competición abierta para inscribirte. Aquí también verás tus duelos y las rondas."),
}

@Composable
internal fun OakRoomTip(topic: OakRoom, done: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        TrainerSprite("oak", 40)
        Text("Oak · ${topic.tip}", Modifier.weight(1f).heightIn(max = 96.dp)
            .verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium.copy(color = GbaInk))
        RoomAction("LISTO", "oak-room-done", done)
    }
}

internal enum class OakPage { HOME, LOCAL, TRAINER, AUDIO, COMFORT }

internal enum class OakStop(val page: OakPage, val target: String, val question: String, val tip: String) {
    NEW(OakPage.HOME, "home-new", "¿Cómo empiezo sin cuenta?",
        "Toca Nueva aventura o pulsa Sigue. El marco amarillo te indica dónde mirar."),
    CLASSIC(OakPage.LOCAL, "style-CLASSIC", "¿Cómo juego sin cambios?",
        "Clásica conserva los encuentros de tu juego. Puedes cambiar de modo antes de elegir el archivo."),
    RULES(OakPage.LOCAL, "style-NUZLOCKE", "¿Qué es un Nuzlocke?",
        "Captura solo el primer encuentro de cada zona. Si cae un compañero, retíralo y anota la baja en Pausa → Opciones."),
    RANDOM(OakPage.LOCAL, "style-RANDOM", "¿Cómo activo el random?",
        "Randomlocke cambia los encuentros y añade reglas. Elige este modo para ver su semilla."),
    ADVANCED(OakPage.LOCAL, "advanced-local", "¿Dónde están los ajustes avanzados?",
        "Opciones avanzadas muestra perfiles, diseño de la consola, diario externo y BIOS de DS."),
    SEED(OakPage.LOCAL, "menu-preset", "¿Cómo repito el mismo random?",
        "Este botón cambia el perfil. Debajo está la semilla. Usa la misma ROM, perfil y número para repetir el reto."),
    ROM(OakPage.LOCAL, "menu-rom", "¿Dónde cargo mi juego?",
        "Elige un juego GB, GBC, GBA o DS, o un ZIP con una sola ROM. Pulsa Sigue para omitirlo."),
    FRIENDS(OakPage.HOME, "home-friends", "¿Dónde juego con amigos?",
        "Aquí puedes iniciar sesión, crear una sala o entrar con un código. En la sala encontrarás el Diario, Premios y Torneos."),
    TRAINER(OakPage.HOME, "home-trainer", "¿Dónde están mis ajustes?",
        "Mi entrenador reúne tus partidas recientes, el sonido, la accesibilidad y mis respuestas."),
    MIXER(OakPage.TRAINER, "home-audio", "¿Cómo separo el sonido del juego y del menú?",
        "Abre Opciones de sonido para ajustar el juego, la música y cada familia de efectos."),
    SONG(OakPage.AUDIO, "audio-track-AUTO", "¿Cómo cambio la música?",
        "La música cambia con la pantalla. Para escuchar siempre el mismo tema, toca su título."),
    EFFECTS(OakPage.AUDIO, "audio-effects", "¿Cómo quito solo algunos efectos?",
        "Deja los efectos activos y apaga los grupos que no quieras. El silencio general conserva esta selección."),
    COMFORT(OakPage.TRAINER, "home-comfort", "¿Dónde mejoro la lectura?",
        "En Accesibilidad puedes cambiar la letra, el contraste y el movimiento."),
    FONT(OakPage.COMFORT, "comfort-large", "¿Cómo agrando la letra?",
        "Letra grande amplía los textos. También puedes combinarla con Letra sencilla y Alto contraste."),
    LEFT(OakPage.COMFORT, "comfort-left", "¿Cómo juego con la izquierda?",
        "Modo zurdo intercambia los controles de GB, GBA y DS. Respeta tus diseños manuales."),
    ASK(OakPage.TRAINER, "oak-talk", "¿Cómo vuelvo a preguntarte?",
        "Aquí puedes volver a cualquier explicación. Toca Preguntas para elegir un tema."),
}

internal class OakNavigation(
    val stop: OakStop?, val target: String?, val restore: String?, val restored: () -> Unit,
    val start: () -> Unit, val ask: () -> Unit,
    val touch: (String) -> Unit, val leave: () -> Unit,
)

internal val LocalOak = staticCompositionLocalOf<OakNavigation?> { null }

/** La guía solo dirige la navegación. Los componentes de cada destino conservan su propio estado. */
@Composable
internal fun OakHost(
    navigate: (LocalEntry?) -> Unit, room: (OakPath) -> Unit, topic: (OakRoom) -> Unit = {},
    content: @Composable () -> Unit) {
    var point by rememberSaveable { mutableStateOf<OakStop?>(null) }
    var question by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var restore by remember { mutableStateOf<String?>(null) }
    val current = point
    fun show(stop: OakStop) {
        restore = null
        asking = false
        point = stop
        navigate(if (stop.page == OakPage.LOCAL) LocalEntry.NEW else null)
    }
    fun questions() {
        point = null
        asking = true
        navigate(null)
    }
    fun next() {
        if (question || current == OakStop.ASK) questions()
        else if (current != null) show(OakStop.entries[current.ordinal + 1])
    }
    fun previous() {
        if (question) questions()
        else if (current != null && current.ordinal > 0) show(OakStop.entries[current.ordinal - 1])
        else { restore = current?.target; point = null }
    }
    if (asking) {
        OakQuestions({ question = true; show(it) }, { asking = false; room(it) },
            { asking = false; topic(it) }, { asking = false })
        return
    }
    val options = dev.lockemon.data.LocalGameOptions.current
    val target = when {
        current?.page != OakPage.AUDIO -> current?.target
        !options.sound -> "audio-sound"
        current == OakStop.SONG && !options.menuMusic -> "audio-music"
        else -> current.target
    }
    val nav = OakNavigation(current, target, restore, { restore = null }, { question = false; show(OakStop.NEW) }, ::questions, { tag ->
        // El toque ejecuta la acción original. Solo se encadenan pasos sin efectos persistentes.
        val prerequisite = current != null && tag == target && target != current.target
        if (current != null && !question && tag == current.target &&
            current in listOf(OakStop.NEW, OakStop.CLASSIC, OakStop.RULES, OakStop.RANDOM,
                OakStop.ADVANCED, OakStop.TRAINER, OakStop.MIXER, OakStop.COMFORT)) next()
        else if (!prerequisite) point = null
    }, { point = null })
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalOak provides nav) { content() }
        }
        if (current != null) {
            BackHandler { previous() }
            OakDock(current, when (target) {
                "audio-sound" -> "El sonido general está apagado. Actívalo para habilitar los demás controles."
                "audio-music" -> "Activa la música de menú para elegir una pista."
                else -> current.tip
            }, question, ::previous, ::next, { restore = target; point = null })
        }
    }
}

@Composable
private fun OakQuestions(open: (OakStop) -> Unit, room: (OakPath) -> Unit, topic: (OakRoom) -> Unit, exit: () -> Unit) {
    BackHandler { exit() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val wide = Modifier.fillMaxWidth()
    Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding()
        .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OakMessage("¿Qué quieres aprender? Te llevaré al botón y te explicaré para qué sirve.", "HABLAR CON OAK")
        RoomAction("VOLVER", "oak-close", exit, wide)
        for (stop in OakStop.entries) {
            if (stop == OakStop.ASK) continue
            if (stop in listOf(OakStop.NEW, OakStop.FRIENDS, OakStop.TRAINER)) {
                val title = when (stop) {
                    OakStop.NEW -> "TU AVENTURA"
                    OakStop.FRIENDS -> "CON AMIGOS"
                    else -> "MI ENTRENADOR"
                }
                Text(title, Modifier.semantics { heading() }, style = gbaText())
            }
            RoomAction(stop.question, "oak-question-${stop.name}", { open(stop) },
                if (stop == OakStop.NEW) wide.focusRequester(focus) else wide)
            if (stop == OakStop.FRIENDS) {
                for (destination in OakRoom.entries) {
                    RoomAction(destination.question, "oak-room-${destination.name}", { topic(destination) },
                        wide, detail = "Elige una sala para verlo")
                }
                RoomAction("¿Cómo creo una sala?", "oak-room-create", { room(OakPath.CREATE) }, wide, detail = "Requiere iniciar sesión")
                RoomAction("¿Dónde pongo el código?", "oak-room-join", { room(OakPath.JOIN) }, wide, detail = "Requiere iniciar sesión")
            }
        }
        RoomAction("VOLVER", "oak-end", exit, wide)
    }
}

@Composable
private fun OakDock(stop: OakStop, tip: String, question: Boolean, back: () -> Unit, next: () -> Unit, exit: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(GbaMenuSky).navigationBarsPadding().padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextBox(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrainerSprite("oak", 44)
                val title = if (question) "Oak" else "Oak · ${stop.ordinal + 1}/${OakStop.entries.size}"
                val scroll = rememberScrollState()
                LaunchedEffect(tip) { scroll.scrollTo(0) }
                Text("$title · $tip", Modifier.weight(1f).heightIn(max = 130.dp)
                    .verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium.copy(color = GbaInk))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!question) RoomAction("ATRÁS", "oak-walk-back", back, Modifier.weight(1f))
            RoomAction(if (question) "USAR AQUÍ" else "SALIR", "oak-walk-exit", exit, Modifier.weight(1f))
            RoomAction(if (question || stop == OakStop.ASK) "PREGUNTAS" else "SIGUE", "oak-walk-next",
                next, Modifier.weight(if (stop == OakStop.ASK) 1.5f else 1f), tone = Section.PREMIOS.color)
        }
    }
}
