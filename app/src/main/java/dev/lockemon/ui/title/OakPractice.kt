package dev.lockemon.ui.title

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.game.AdventureStyle
import dev.lockemon.ui.ajustes.ProvideGameOptions
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.ItemSprite
import dev.lockemon.ui.theme.PokemonSprite
import dev.lockemon.ui.theme.TrainerSprite
import dev.lockemon.ui.torneos.TournamentSetup

private enum class Lesson(val task: String) {
    MODE("Elige Randomlocke. Cambia los encuentros y añade dos reglas que vamos a practicar."),
    SEED("La semilla decide qué aparece. Elige un número y compártelo con quien use tu mismo juego y perfil."),
    PARTNER("¿Quién te acompañará? Elige a tu primer compañero."),
    WALK("Pulsa Derecha tres veces para llegar a la hierba. ¡Vamos a buscar tu primer encuentro!"),
    CATCH("¡Ahí está! En un Nuzlocke solo cuenta el primer encuentro de cada zona. Lanza una Poké Ball."),
    AGAIN("¡Otra aparición en la misma ruta! ¿Qué harías ahora?"),
    PAUSE("En el siguiente combate tu captura se ha debilitado. Retírala del equipo y abre Pausa."),
    OPTIONS("En juego local el recuento es manual. Entra en Opciones para anotar la baja."),
    LOSS("Suma una baja. Si te equivocas en una partida real, usa Corregir baja."),
    SAVE("Ya está anotada. Guarda desde el menú del juego. Pausar y guardar son cosas distintas."),
    RESUME("Has vuelto al inicio. Recupera el equipo con Continuar aventura."),
    ROOM("Ahora vamos a una sala de ejemplo. En la app, usa Jugar con amigos e inicia sesión."),
    CODE("Usa el código de seis caracteres de tu amiga. Aquí lo he rellenado por ti."),
    DIARY("En la sala jugamos otra partida. Ana acaba de guardar. Averigua en qué ruta ha capturado."),
    PARTY("La Ruta 101 ya está ocupada. Abre Partida para ver tu equipo y las cajas."),
    REWARDS("¡Tu equipo ha registrado una captura! Busca los retos en Premios."),
    CLAIM("En esta sala el reto diario está activo. Recoge las monedas de tu captura."),
    CUP("Tienes 150 monedas para la tienda. Abre Torneos para organizar un duelo."),
    SETUP("Hoy administras la sala. Elige un formato y pulsa Revisar torneo. No se publicará nada."),
    READ("¡Torneo de prueba creado! En Mi entrenador → Accesibilidad puedes cambiar la letra. Pruébala aquí."),
    DONE("¡Ya sabes moverte por Lockemon! Al salir se descarta la demo. ¿Qué quieres hacer ahora?")
}

private enum class Partner(val species: Int, val label: String) {
    TREECKO(252, "Treecko"), TORCHIC(255, "Torchic"), MUDKIP(258, "Mudkip")
}

private val tabs = listOf(Section.DIARIO, Section.PARTIDA, Section.PREMIOS, Section.TORNEOS)
private val wide = Modifier.fillMaxWidth()

@Composable
private fun Target(label: String, id: String, detail: String? = null, action: () -> Unit) {
    RoomAction(label, "demo-$id", action, wide.practiceFocus(true), tone = Section.PREMIOS.color, detail = detail)
}

@Composable
private fun DemoMon(species: Int, name: String, status: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PokemonSprite(species, sizeDp = 60)
        Column {
            Text(name, style = gbaText())
            Text(status, style = gbaText())
        }
    }
}

@Composable
private fun DemoTabs(from: Section, to: Section, advance: () -> Unit) {
    var hint by rememberSaveable { mutableStateOf(false) }
    SectionTabs(tabs, from, { if (it == to) advance() else hint = true }, practice = to)
    if (hint) TextBox(wide) {
        Text("Busca la pestaña ${to.label} con el marco amarillo.", Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
        }, style = gbaText())
    }
}

@Composable
private fun Trail(advance: () -> Unit) {
    var position by rememberSaveable { mutableIntStateOf(0) }
    Row(wide.background(Color(0xFFB4DB83)).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        repeat(4) { tile ->
            Box(Modifier.weight(1f).height(64.dp).background(
                if (tile == 3) Color(0xFF509650) else Color(0xFFEAC88A)
            ), contentAlignment = Alignment.Center) {
                if (tile == position) TrainerSprite("boy", 54)
                else if (tile == 3) ItemSprite("poke-ball", 28)
                else Box(Modifier.size(6.dp).background(Color(0xFFBD9059)))
            }
        }
    }
    Text(if (position == 2) "Falta un paso" else "Faltan ${3 - position} pasos",
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText())
    Target("DERECHA", "walk") {
        if (position == 2) advance() else position++
    }
}

/** All game, room and trainer data lives in this composition. No repository or save handle. */
@Composable
internal fun OakPractice(menu: () -> Unit, finish: (OakPath?) -> Unit) {
    var lesson by rememberSaveable { mutableStateOf(Lesson.MODE) }
    var partner by rememberSaveable { mutableStateOf(Partner.TREECKO) }
    var seed by rememberSaveable { mutableIntStateOf(101) }
    var cup by rememberSaveable { mutableStateOf("Copa de la Ruta 101") }
    var format by rememberSaveable { mutableStateOf("libre") }
    fun back() {
        if (lesson == Lesson.MODE) menu() else lesson = Lesson.entries[lesson.ordinal - 1]
    }
    BackHandler { back() }
    val prompt = rememberScrollState()
    LaunchedEffect(lesson) { prompt.scrollTo(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxPrompt = maxHeight * .42f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(wide.heightIn(max = maxPrompt)) {
                Column(wide.verticalScroll(prompt)) {
                    OakMessage(lesson.task, "OAK · DEMO ${lesson.ordinal + 1}/${Lesson.entries.size}")
                }
                if (prompt.canScrollForward) {
                    PixelArrow(Color(0xFFB52024), down = true,
                        Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 8.dp).size(16.dp, 10.dp))
                }
            }
            key(lesson) {
                Column(wide.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                    PracticeStep(lesson, partner, seed, cup, format,
                        { partner = it }, { seed = it }, { cup = it }, { format = it },
                        { lesson = it }, ::back, finish)
                }
            }
        }
    }
}

@Composable
private fun PracticeStep(
    lesson: Lesson, partner: Partner, seed: Int, cup: String, format: String,
    choose: (Partner) -> Unit, selectSeed: (Int) -> Unit, rename: (String) -> Unit, rules: (String) -> Unit,
    go: (Lesson) -> Unit, back: () -> Unit, finish: (OakPath?) -> Unit,
) {
    val wild = if (seed == 101) "Zigzagoon" else "Wurmple"
    val species = if (seed == 101) 263 else 265
    fun next() { go(Lesson.entries[lesson.ordinal + 1]) }
    val step = lesson.ordinal + 1
    val total = Lesson.entries.size
    Row(wide.height(6.dp).testTag("demo-${lesson.name}").semantics {
        contentDescription = "Paso $step de $total"
    }.background(GbaInk)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(step.toFloat() / total).background(Color(0xFFFFDA42)))
    }
    when (lesson) {
        Lesson.MODE -> TabCard("NUEVA AVENTURA", Section.DIARIO.color, wide) {
            var help by rememberSaveable { mutableStateOf("") }
            for (mode in AdventureStyle.entries) {
                if (mode == AdventureStyle.RANDOM) Target(mode.label, "random", mode.summary, ::next)
                else RoomAction(mode.label, "demo-${mode.name}", { help = mode.summary }, wide.padding(vertical = 2.dp))
            }
            if (help.isNotEmpty()) Text("$help. Para este reto elige Randomlocke.", Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            }, style = gbaText())
        }
        Lesson.SEED -> TabCard("OPCIONES AVANZADAS", Section.DIARIO.color, wide) {
            Text("Equilibrado · Semilla de prueba", style = gbaText())
            for (value in listOf(101, 202)) RoomAction("SEMILLA $value", "demo-seed-$value",
                { selectSeed(value); next() }, wide.practiceFocus(value == seed, outline = false).padding(vertical = 2.dp))
        }
        Lesson.PARTNER -> TabCard("ELIGE TU EQUIPO", Section.PARTIDA.color, wide) {
            for (choice in Partner.entries) RoomAction(choice.label, "demo-${choice.name}",
                { choose(choice); next() }, wide.practiceFocus(choice == partner, outline = false).padding(vertical = 2.dp),
                icon = { PokemonSprite(choice.species, sizeDp = 52) })
        }
        Lesson.WALK -> TabCard("RUTA 101 · SEMILLA $seed", Section.DIARIO.color, wide) {
            DemoMon(partner.species, partner.label, "Nv. 5 · 20/20 PS")
            Trail(::next)
        }
        Lesson.CATCH -> TabCard("RUTA 101 · ENCUENTRO", Section.PARTIDA.color, wide) {
            DemoMon(species, wild, "Nv. 2 · Salvaje")
            RoomAction("LANZAR POKÉ BALL", "demo-catch", ::next, wide.practiceFocus(true),
                icon = { ItemSprite("poke-ball", 32) })
        }
        Lesson.AGAIN -> TabCard("RUTA 101 · SEGUNDO ENCUENTRO", Section.PARTIDA.color, wide) {
            var retry by rememberSaveable { mutableStateOf(false) }
            DemoMon(species, wild, "En tu equipo")
            DemoMon(261, "Poochyena", "Salvaje")
            RoomAction("CAPTURAR", "demo-retry", { retry = true }, wide.practiceFocus(!retry, outline = false))
            if (retry) Text("Ya capturaste a $wild en esta ruta. Huye para respetar la regla.", Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            }, style = gbaText())
            RoomAction("HUIR", "demo-run", ::next, wide.practiceFocus(retry))
        }
        Lesson.PAUSE -> TabCard("RUTA 102 · FIN DEL COMBATE", Section.PARTIDA.color, wide) {
            DemoMon(partner.species, partner.label, "Nv. 6 · 22/22 PS")
            DemoMon(species, wild, "0 PS · Fuera del equipo")
            Target("PAUSA", "pause", action = ::next)
        }
        Lesson.OPTIONS -> TabCard("PAUSA", Section.ADMIN.color, wide) {
            Target("OPCIONES", "options", action = ::next)
        }
        Lesson.LOSS -> TabCard("OPCIONES", Section.ADMIN.color, wide) {
            DemoMon(species, wild, "Debilitado")
            Target("BAJAS · 0  (+1)", "loss", action = ::next)
        }
        Lesson.SAVE -> TabCard("MENÚ DEL JUEGO · DEMO", Section.DIARIO.color, wide) {
            DemoMon(partner.species, partner.label, "Ruta 102 · 1 baja")
            Target("GUARDAR", "save", "Solo en esta práctica", ::next)
        }
        Lesson.RESUME -> Target("CONTINUAR AVENTURA", "resume", "Ruta 102 · Randomlocke", ::next)
        Lesson.ROOM -> TabCard("PARTIDA LOCAL RECUPERADA", Section.DIARIO.color, wide) {
            DemoMon(partner.species, partner.label, "Nv. 6 · 1 baja")
            Target("JUGAR CON AMIGOS", "friends", action = ::next)
        }
        Lesson.CODE -> TabCard("MIS SALAS · DEMO", Section.TORNEOS.color, wide) {
            Target("UNIRSE CON UN CÓDIGO", "join", "DEMO01 · Sala de Ana", ::next)
        }
        Lesson.DIARY -> TabCard("DIARIO · HOY EN EL GRUPO", Section.DIARIO.color, wide) {
            DemoMon(species, wild, "Ana · Captura")
            Target("VER RUTAS", "routes", action = ::next)
        }
        Lesson.PARTY -> {
            TabCard("RUTAS DE ANA", Section.DIARIO.color, wide) {
                DemoMon(species, wild, "Ruta 101 · Capturado")
            }
            DemoTabs(Section.DIARIO, Section.PARTIDA, ::next)
        }
        Lesson.REWARDS -> {
            TabCard("PARTIDA · EQUIPO", Section.PARTIDA.color, wide) {
                DemoMon(partner.species, partner.label, "Tu captura de hoy")
            }
            DemoTabs(Section.PARTIDA, Section.PREMIOS, ::next)
        }
        Lesson.CLAIM -> TabCard("PREMIOS · RETOS", Section.PREMIOS.color, wide) {
            Text("Reto diario · Registra una captura hoy", style = gbaText())
            Target("RECLAMAR", "claim", "150 monedas de práctica", ::next)
        }
        Lesson.CUP -> {
            TabCard("PREMIOS · SALDO", Section.PREMIOS.color, wide) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemSprite("coin-case", 32)
                    Text("150 monedas", style = gbaText())
                }
            }
            DemoTabs(Section.PREMIOS, Section.TORNEOS, ::next)
        }
        Lesson.SETUP -> TournamentSetup(cup, rename, format, rules,
            false, back, practice = true, create = ::next)
        Lesson.READ -> {
            val options = LocalGameOptions.current
            var plain by rememberSaveable { mutableStateOf(options.plainText) }
            ProvideGameOptions(options.copy(plainText = plain)) {
                TabCard("MI ENTRENADOR · ACCESIBILIDAD", Section.TORNEOS.color, wide) {
                    Text("Tu torneo · ${cup.trim()}", style = gbaText())
                    Text("Ruta 102 · Tu aventura continúa", style = gbaText())
                    RoomAction("Letra sencilla · ${if (plain) "Sí" else "No"}", "demo-font",
                        { plain = !plain }, wide.practiceFocus(true), checked = plain)
                }
            }
            RoomAction("VER RESUMEN", "demo-summary", ::next, wide,
                detail = "La prueba de letra no cambia tus ajustes")
        }
        Lesson.DONE -> {
            TabCard("FIN DE LA DEMO", Section.DIARIO.color, wide) {
                DemoMon(partner.species, partner.label, "Ruta 102 · 1 baja")
                Text("Sala de Ana · 150 monedas · ${cup.trim()}", style = gbaText())
            }
            Target("NUEVA AVENTURA", "start", "Elige tu propia ROM", { finish(OakPath.LOCAL) })
            RoomAction("CREAR SALA", "demo-create", { finish(OakPath.CREATE) }, wide)
            RoomAction("USAR INVITACIÓN", "demo-invite", { finish(OakPath.JOIN) }, wide)
        }
    }
    if (lesson != Lesson.SETUP) RoomAction("ATRÁS", "demo-back", back, wide)
    RoomAction(if (lesson == Lesson.DONE) "TERMINAR" else "SALIR DE LA DEMO",
        "demo-exit", { finish(null) }, wide)
}
