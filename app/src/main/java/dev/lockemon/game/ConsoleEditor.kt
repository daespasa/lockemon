package dev.lockemon.game

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.data.*
import dev.lockemon.ui.gba.EmeraldFont
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import kotlin.math.round

@Serializable
internal data class DesignFile(val target: String, val design: ConsoleDesign, val version: Int = 1)

internal fun readDesign(input: InputStream, id: String): ConsoleDesign {
    val bytes = ByteArray(8193)
    var count = 0
    while (count < bytes.size) {
        val n = input.read(bytes, count, bytes.size - count)
        if (n < 0) break
        require(n > 0)
        count += n
    }
    require(count in 1..8192)
    val data = Json.decodeFromString<DesignFile>(String(bytes, 0, count, Charsets.UTF_8))
    require(data.version == 1 && data.target == id && data.design.valid(id.startsWith("nds")))
    return data.design
}

internal class EditorDraft(initial: ConsoleProfiles) {
    var profiles by mutableStateOf(initial)
    val history = mutableStateListOf<ConsoleProfiles>()
    val redo = mutableStateListOf<ConsoleProfiles>()
    var selected by mutableStateOf(Part.PAD)
}

@Composable
internal fun ConsoleEditor(
    id: String, state: EditorDraft, base: Map<Part, Rect>, space: Size,
    close: () -> Unit, save: () -> Unit,
) {
    val ds = id.startsWith("nds")
    var draft by state::profiles
    val history = state.history
    val redo = state.redo
    var selected by state::selected
    var grid by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf(false) }
    var top by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val density = LocalDensity.current.density
    val design = draft.current
    val rects = design.arrange(base, space, density, ds)
    val current = design.placement(selected, ds)
    fun record(before: ConsoleProfiles) {
        if (history.size >= 50) history.removeAt(0)
        history.add(before)
        redo.clear()
        status = ""
    }
    fun change(next: ConsoleProfiles) {
        if (draft != next) {
            record(draft)
            draft = next
        }
    }
    fun edit(d: ConsoleDesign) = change(draft.save(d))
    fun place(p: Placement) = edit(design.change(selected, p))
    fun move(start: ConsoleProfiles, delta: Offset): ConsoleProfiles {
        val positions = start.current.arrange(base, space, density, ds)
        var next = start.current
        val step = density * 8
        fun snap(v: Float) = if (grid) round(v / step) * step else v
        for ((key, r) in positions) {
            if (key != selected && !(group && selected != Part.SCREEN && key != Part.SCREEN)) continue
            val c = r.center + delta
            next = next.change(key, next[key].copy(x = (snap(c.x) / space.width).coerceIn(0f, 1f),
                y = (snap(c.y) / space.height).coerceIn(0f, 1f)))
        }
        return start.save(next)
    }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    fun transfer(block: suspend () -> String) {
        scope.launch {
            status = try { block() }
            catch (_: IOException) { "Error de archivo" }
            catch (_: SecurityException) { "Acceso denegado" }
            catch (_: IllegalArgumentException) { "Diseño incompatible" }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) transfer {
            withContext(Dispatchers.IO) {
                val out = resolver.openOutputStream(uri, "wt") ?: throw IOException("Sin destino")
                out.use { it.write(Json.encodeToString(DesignFile(id, design)).toByteArray()) }
            }
            "Exportado"
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) transfer {
            val result = withContext(Dispatchers.IO) {
                val input = resolver.openInputStream(uri) ?: throw IOException("Sin archivo")
                input.use { readDesign(it, id) }
            }
            edit(result)
            "Importado"
        }
    }
    Box(Modifier.fillMaxSize().background(bodies[design.theme].copy(alpha = .8f))) {
        // Block taps on the emulator behind empty space without intercepting drag gestures on the pieces.
        Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        })
        if (grid) Canvas(Modifier.fillMaxSize()) {
            val step = 8.dp.toPx()
            for (x in 0..(size.width / step).toInt()) for (y in 0..(size.height / step).toInt())
                drawCircle(Color.White.copy(alpha = .35f), 1.5f, Offset(x * step, y * step))
        }
        for ((part, rect) in rects) key(part) {
            val p = design[part]
            val active = selected == part
            val stroke = if (active) Color(0xFFFFDB55) else Color.White
            val fill = if (part == Part.SCREEN) Color.Black.copy(alpha = .32f)
                else Color(keys[design.theme]).copy(alpha = if (p.hidden) .15f else p.opacity / 100f)
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(
                if (part == Part.PAD && design.stick || part != Part.SCREEN && part != Part.PAD && design.rounded) 50 else 0)
            Box(Modifier.positioned(rect).background(fill, shape).border(if (active) 3.dp else 1.dp, stroke, shape)
                .clickable(role = Role.Button) { selected = part }
                .pointerInput(part, space, grid, group) {
                    var before = draft
                    var distance = Offset.Zero
                    detectDragGestures(
                        onDragStart = { selected = part; before = draft; distance = Offset.Zero },
                        onDragEnd = { if (before != draft) record(before) },
                        onDragCancel = { draft = before },
                    ) { event, delta ->
                        event.consume()
                        distance += delta
                        draft = move(before, distance)
                    }
                }, contentAlignment = Alignment.Center) {
                Text((if (p.hidden) "× " else "") + part.label, color = stroke,
                    fontFamily = EmeraldFont, fontSize = 17.sp, maxLines = 1)
            }
        }
        Column(Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth().background(Color(0xFF102323))) {
            @Composable
            fun item(text: String, action: () -> Unit) {
                Box(Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                    .clickable(role = Role.Button, onClick = action).padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(text, color = Color.White, fontFamily = EmeraldFont, fontSize = 19.sp, maxLines = 1)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                item("Guardar", save)
                item("Cancelar", close)
                item(if (top) "Barra ↓" else "Barra ↑") { top = !top }
                item("Perfil ${draft.active + 1} · ${id.uppercase()}") { change(draft.copy(active = (draft.active + 1) % 4)) }
                item("Duplicar al siguiente") { change(draft.copy(active = (draft.active + 1) % 4).save(design)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                item("‹ ${selected.label} ›") { selected = base.keys.elementAt((base.keys.indexOf(selected) + 1) % base.size) }
                item("−") { place(current.copy(scale = (current.scale / 1.1f).coerceAtLeast(.25f))) }
                item("+") { place(current.copy(scale = (current.scale * 1.1f).coerceAtMost(10f))) }
                if (selected == Part.SCREEN) {
                    item("Maximizar") { place(Placement(.5f, .5f, 10f)) }
                } else if (selected != Part.PAUSE) {
                    item("${current.opacity}%") { place(current.copy(opacity = if (current.opacity <= 20) 100 else current.opacity - 10)) }
                    item(if (current.hidden) "Mostrar" else "Ocultar") { place(current.copy(hidden = !current.hidden)) }
                }
                for ((arrow, direction) in listOf("←" to Offset(-1f, 0f), "↑" to Offset(0f, -1f),
                    "↓" to Offset(0f, 1f), "→" to Offset(1f, 0f))) {
                    item(arrow) { change(move(draft, direction * density * (if (grid) 8f else 2f))) }
                }
                item("Restablecer pieza") { place(Placement()) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                if (ds) item(design.display.title) {
                    edit(design.copy(display = Display.entries[(design.display.ordinal + 1) % Display.entries.size])
                        .change(Part.SCREEN, Placement()))
                }
                item("Deshacer") { if (history.isNotEmpty()) { redo.add(draft); draft = history.removeAt(history.lastIndex) } }
                item("Rehacer") { if (redo.isNotEmpty()) { history.add(draft); draft = redo.removeAt(redo.lastIndex) } }
                item("Tema ${design.theme + 1}") { edit(design.copy(theme = (design.theme + 1) % bodies.size)) }
                item(if (grid) "Rejilla sí" else "Rejilla no") { grid = !grid }
                item(if (group) "Mover juntos" else "Mover uno") { group = !group }
                item("Invertir lados") {
                    var flipped = design
                    for ((key, r) in rects) if (key != Part.SCREEN) {
                        flipped = flipped.change(key, design[key].copy(x = 1f - r.center.x / space.width))
                    }
                    edit(flipped)
                }
                item(if (design.rounded) "Redondos" else "Cuadrados") { edit(design.copy(rounded = !design.rounded)) }
                item(if (design.stick) "Circular" else "Cruz") { edit(design.copy(stick = !design.stick)) }
                item(if (design.autoHide) "Ocultar con mando" else "Mostrar con mando") { edit(design.copy(autoHide = !design.autoHide)) }
                item("Restaurar") { edit(ConsoleDesign()) }
                item("Importar") { import.launch(arrayOf("application/json", "text/plain")) }
                item("Exportar") { export.launch("lockemon-$id.json") }
            }
            if (status.isNotEmpty()) Text(status, color = Color.White)
        }
    }
}
