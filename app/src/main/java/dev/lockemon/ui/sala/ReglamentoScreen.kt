package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.lockemon.data.LevelCapRule
import dev.lockemon.data.LivesRule
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import dev.lockemon.ui.gba.GbaMenuSky
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.gbaKeys
import dev.lockemon.ui.gba.gbaText

/** Valores de serie de cada reglamento (los mismos que `server/pb_hooks/lib/rules.js`). */
private fun RulesPreset.lives() = if (this == RulesPreset.ALTOMANDO) LivesRule("player", 3) else LivesRule("none", 0)
private fun RulesPreset.levelCap() = if (this == RulesPreset.TRANQUILA) LevelCapRule("free", 0) else LevelCapRule("leader", 0)

private val LIVES_MODES = listOf("none" to "NINGUNA", "player" to "POR JUGADOR", "group" to "DEL GRUPO")
private val CAP_MODES = listOf("free" to "LIBRE", "leader" to "AS DEL LÍDER", "fixed" to "FIJO")
private val ENDINGS = listOf("hall_of_fame" to "SALÓN DE LA FAMA", "admin" to "LO CIERRA EL ADMIN")

private fun <T> List<Pair<String, T>>.next(current: String, by: Int): String =
    this[(indexOfFirst { it.first == current } + by).mod(size)].first
private fun List<Pair<String, String>>.label(key: String) = first { it.first == key }.second

/**
 * Elegir el reglamento al crear la sala: tres reglamentos de serie en un toque, u OPCIONES AVANZADAS
 * para ajustar vidas, nivel máximo y final. Solo se envía al servidor lo que cambia sobre el de serie.
 */
@Composable
fun ReglamentoScreen(onChoose: (RulesChoice) -> Unit, onBack: () -> Unit) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    var cursor by rememberSaveable { mutableIntStateOf(1) }
    var base by rememberSaveable { mutableStateOf(RulesPreset.CLASICO) }
    var livesMode by rememberSaveable { mutableStateOf(base.lives().mode) }
    var livesCount by rememberSaveable { mutableIntStateOf(3) }
    var capMode by rememberSaveable { mutableStateOf(base.levelCap().mode) }
    var capLevel by rememberSaveable { mutableIntStateOf(50) }
    var ending by rememberSaveable { mutableStateOf("hall_of_fame") }

    fun openAdvanced(preset: RulesPreset) {
        base = preset
        livesMode = preset.lives().mode; livesCount = preset.lives().count.takeIf { it > 0 } ?: 3
        capMode = preset.levelCap().mode; capLevel = 50; ending = "hall_of_fame"
        advanced = true; cursor = 0
    }
    fun choice(): RulesChoice {
        val lives = if (livesMode == "none") LivesRule("none", 0) else LivesRule(livesMode, livesCount)
        val cap = if (capMode == "fixed") LevelCapRule("fixed", capLevel) else LevelCapRule(capMode, 0)
        return RulesChoice(
            base,
            lives = lives.takeIf { it != base.lives() },
            levelCap = cap.takeIf { it != base.levelCap() },
            ending = ending.takeIf { it != "hall_of_fame" },
        )
    }

    val rows = if (!advanced) {
        RulesPreset.entries.map { p -> OptionRow("preset-${p.id}", p.title.uppercase()) { onChoose(RulesChoice(p)) } } +
            OptionRow("advanced", "OPCIONES AVANZADAS") {
                openAdvanced(RulesPreset.entries.getOrNull(cursor) ?: RulesPreset.CLASICO)
            }
    } else buildList {
        add(OptionRow("lives", "VIDAS", LIVES_MODES.label(livesMode), step = { livesMode = LIVES_MODES.next(livesMode, it) }) {})
        if (livesMode != "none") add(OptionRow("livescount", "NÚMERO DE VIDAS", "$livesCount",
            step = { livesCount = (livesCount + it).coerceIn(1, 20) }) {})
        add(OptionRow("cap", "NIVEL MÁXIMO", CAP_MODES.label(capMode), step = { capMode = CAP_MODES.next(capMode, it) }) {})
        if (capMode == "fixed") add(OptionRow("caplevel", "NIVEL", "$capLevel",
            step = { capLevel = (capLevel + it * 5).coerceIn(5, 100) }) {})
        add(OptionRow("ending", "FINAL", ENDINGS.label(ending), step = { ending = ENDINGS.next(ending, it) }) {})
        add(OptionRow("create", "CREAR SALA") { onChoose(choice()) })
    }
    if (cursor > rows.lastIndex) cursor = rows.lastIndex
    fun activate(row: OptionRow) { if (row.value != null) row.step(1) else row.act() }
    val back = { if (advanced) { advanced = false; cursor = RulesPreset.entries.indexOf(base) } else onBack() }
    BackHandler(onBack = back)
    val focus = remember { FocusRequester() }
    LaunchedEffect(advanced) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Text(if (advanced) "OPCIONES AVANZADAS · ${base.title.uppercase()}" else "ELIGE EL REGLAMENTO", style = gbaText())
        }
        GbaWindow(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("reglamento")
                .focusRequester(focus).focusable().gbaKeys(
                    onUp = { cursor = (cursor - 1).coerceAtLeast(0) },
                    onDown = { cursor = (cursor + 1).coerceAtMost(rows.lastIndex) },
                    onLeft = { rows[cursor].step(-1) },
                    onRight = { rows[cursor].step(1) },
                    onA = { activate(rows[cursor]) },
                    onB = back,
                ),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.forEachIndexed { i, row -> OptionLine(row, i == cursor) { cursor = i; activate(row) } }
            }
        }
        val hint = if (advanced) "Lo que no toques se queda como en ${base.title}."
            else RulesPreset.entries.getOrNull(cursor)?.blurb ?: "Ajusta vidas, nivel máximo y final."
        GbaWindow(modifier = Modifier.fillMaxWidth()) { Text(hint, style = gbaText()) }
    }
}
