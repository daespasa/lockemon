package dev.lockemon.ui.title

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.TrainerSprite

enum class OakPath(val label: String, val action: String, val lessons: List<String>) {
    LOCAL("Jugar por mi cuenta", "ELEGIR AVENTURA", listOf(
        "Elige Clásica para jugar sin cambios. No necesitas una cuenta.",
        "Elige tu ROM, el archivo de tu juego. Guarda desde el menú del juego y vuelve con Continuar aventura."
    )),
    CREATE("Crear una sala", "CREAR SALA", listOf(
        "Inicia sesión y pon nombre a la sala. Elige Privada si solo quieres jugar con amigos.",
        "Elige la consola, tu juego y las reglas. Cada amigo necesita la misma edición. Comparte el código desde la sala."
    )),
    JOIN("Usar una invitación", "INTRODUCIR CÓDIGO", listOf(
        "Pide el código de seis caracteres a quien creó la sala. Si tienes un enlace, también puedes abrirlo directamente.",
        "Después de iniciar sesión, escribe el código. Cuando entres, revisa las reglas en el Diario antes de jugar."
    )),
}

@Composable
internal fun OakMessage(text: String, headingText: String = "PROFESOR OAK") {
    TextBox(Modifier.fillMaxWidth()) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrainerSprite("oak", 64)
                Text(headingText, Modifier.semantics { heading() }, style = gbaText())
            }
            Text(text, style = gbaText())
        }
    }
}

@Composable
internal fun OakGuide(finish: (OakPath?) -> Unit) {
    var practice by rememberSaveable { mutableStateOf(false) }
    if (practice) {
        OakPractice({ practice = false }, finish)
        return
    }
    var path by rememberSaveable { mutableStateOf<OakPath?>(null) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    fun previous() {
        when {
            step > 0 -> step--
            path != null -> path = null
            else -> finish(null)
        }
    }
    BackHandler { previous() }
    val oak = LocalOak.current
    val route = path
    val wide = Modifier.fillMaxWidth()
    val focus = remember { FocusRequester() }
    LaunchedEffect(route, step) { focus.requestFocus() }
    Column(wide.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (route == null) {
            OakMessage("Te enseñaré cada botón en su pantalla. Puedes salir en cualquier momento.")
            if (oak != null) {
                RoomAction("RECORRER LA APP", "oak-live", oak.start, wide.focusRequester(focus),
                    tone = Section.PREMIOS.color, detail = "Sigue el marco amarillo")
                RoomAction("HABLAR CON OAK", "oak-ask", oak.ask, wide, detail = "Elige una pregunta")
            }
            RoomAction("PARTIDA DEMO", "oak-TOUR", { practice = true }, if (oak == null) wide.focusRequester(focus) else wide,
                tone = Section.PREMIOS.color, detail = "Aprende jugando · Sin tocar tus partidas")
            for (choice in OakPath.entries) {
                RoomAction(choice.label, "oak-${choice.name}", { path = choice },
                    wide)
            }
        } else {
            OakMessage("${step + 1} de ${route.lessons.size} · ${route.lessons[step]}")
            val last = step == route.lessons.lastIndex
            RoomAction(if (last) route.action else "SIGUIENTE", "oak-next", {
                if (last) finish(route) else step++
            }, wide.focusRequester(focus), tone = Section.PREMIOS.color)
            RoomAction("ATRÁS", "oak-prev", ::previous, wide)
        }
        RoomAction("SALTAR TUTORIAL", "oak-skip", { finish(null) }, wide)
    }
}
