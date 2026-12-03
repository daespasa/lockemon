package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.lockemon.data.LevelCapRule
import dev.lockemon.data.LivesRule
import dev.lockemon.data.Rules
import dev.lockemon.data.RouletteSlot
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import dev.lockemon.ui.gba.GbaMenuSky
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.gbaKeys
import dev.lockemon.ui.gba.gbaText
import dev.lockemon.ui.gba.TextBox
import dev.lockemon.ui.gba.TabCard
import dev.lockemon.ui.gba.Section
import dev.lockemon.ui.theme.ItemSprite

/** Valores de serie de cada reglamento (los mismos que `server/pb_hooks/lib/rules.js`). */
private fun RulesPreset.lives() = if (this == RulesPreset.ALTOMANDO) LivesRule("player", 3) else LivesRule("none", 0)
private fun RulesPreset.levelCap() = if (this == RulesPreset.TRANQUILA) LevelCapRule("free", 0) else LevelCapRule("leader", 0)

private val LIVES_MODES = listOf("none" to "NINGUNA", "player" to "POR JUGADOR", "group" to "DEL GRUPO")
private val CAP_MODES = listOf("free" to "LIBRE", "leader" to "AS DEL LÍDER", "fixed" to "FIJO")
private val AFTER_BADGE = listOf("roulette" to "RULETA", "egg" to "HUEVO", "none" to "NADA")
private val ENDINGS = listOf("hall_of_fame" to "SALÓN DE LA FAMA", "admin" to "LO CIERRA EL ADMIN")

private fun <T> List<Pair<String, T>>.next(current: String, by: Int): String =
    this[(indexOfFirst { it.first == current } + by).mod(size)].first
private fun List<Pair<String, String>>.label(key: String) = first { it.first == key }.second

internal val prizeNames = mapOf(
    "rare-candy" to "Caramelo raro", "mystery-egg" to "Huevo misterioso", "revive" to "Revivir",
    "coins-300" to "+300 ₽", "lose-item" to "Pierdes un objeto", "random-pokemon" to "Pokémon aleatorio",
    "nothing" to "Nada", "random-tm" to "MT al azar",
)

internal fun RulesPreset.slots(): List<RouletteSlot> = prizeNames.keys.zip(listOf(
    2, 1, 2, 2, when (this) { RulesPreset.TRANQUILA -> 0; RulesPreset.CLASICO -> 1; RulesPreset.ALTOMANDO -> 3 },
    1, when (this) { RulesPreset.TRANQUILA -> 0; RulesPreset.CLASICO -> 2; RulesPreset.ALTOMANDO -> 3 }, 1,
)) { prize, weight -> RouletteSlot(prize, weight) }

private const val PRESETS = 0
private const val REVIEW = 1
private const val EDIT = 2
private const val WEIGHTS = 3

@Composable
fun ReglamentoScreen(
    onChoose: (RulesChoice) -> Unit, onBack: () -> Unit,
    initial: Rules? = null, editable: Boolean = true, onChangeRom: (() -> Unit)? = null, busy: Boolean = false,
) {
    val initialPreset = RulesPreset.entries.find { it.id == initial?.preset } ?: RulesPreset.CLASICO
    var stage by rememberSaveable { mutableIntStateOf(if (initial == null) PRESETS else REVIEW) }
    var reviewed by rememberSaveable { mutableStateOf(initial != null) }
    var cursor by rememberSaveable { mutableIntStateOf(if (initial == null) 1 else 0) }
    var base by rememberSaveable { mutableStateOf(initialPreset) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var livesMode by rememberSaveable { mutableStateOf(initial?.lives?.mode ?: base.lives().mode) }
    var livesCount by rememberSaveable { mutableIntStateOf(initial?.lives?.count?.takeIf { it > 0 } ?: 3) }
    var capMode by rememberSaveable { mutableStateOf(initial?.levelCap?.mode ?: base.levelCap().mode) }
    var capLevel by rememberSaveable { mutableIntStateOf(initial?.levelCap?.level?.takeIf { it > 0 } ?: 50) }
    var ending by rememberSaveable { mutableStateOf(initial?.ending ?: "hall_of_fame") }
    var afterBadge by rememberSaveable { mutableStateOf(initial?.afterBadge ?: "roulette") }
    val savedSlots = initial?.roulette?.takeIf { it.isNotEmpty() } ?: initialPreset.slots()
    var slotIds by rememberSaveable { mutableStateOf(ArrayList(savedSlots.map { it.prize })) }
    var weights by rememberSaveable { mutableStateOf(savedSlots.map { it.weight }.toIntArray()) }

    fun go(page: Int) { stage = page; cursor = if (page == PRESETS) base.ordinal else 0 }

    fun selectPreset(preset: RulesPreset) {
        base = preset
        reset = initial != null
        livesMode = preset.lives().mode
        livesCount = preset.lives().count.takeIf { it > 0 } ?: 3
        capMode = preset.levelCap().mode
        capLevel = 50
        ending = "hall_of_fame"
        afterBadge = "roulette"
        slotIds = ArrayList(preset.slots().map { it.prize })
        weights = preset.slots().map { it.weight }.toIntArray()
        reviewed = true
        go(REVIEW)
    }

    fun choice(): RulesChoice {
        val lives = if (livesMode == "none") LivesRule() else LivesRule(livesMode, livesCount)
        val cap = LevelCapRule(capMode, if (capMode == "fixed") capLevel else 0)
        val keep = initial != null && !reset
        val slots = slotIds.zip(weights.toList(), ::RouletteSlot)
        return RulesChoice(
            base, lives.takeIf { keep || it != base.lives() }, cap.takeIf { keep || it != base.levelCap() },
            ending.takeIf { keep || it != "hall_of_fame" }, afterBadge.takeIf { keep || it != "roulette" },
            slots.takeIf { it != (if (keep) savedSlots else base.slots()) }, resetPreset = reset,
        )
    }

    val back: () -> Unit = {
        when (stage) {
            WEIGHTS -> go(EDIT)
            EDIT -> go(REVIEW)
            PRESETS -> if (reviewed) go(REVIEW) else onBack()
            else -> onBack()
        }
    }
    val rows = when (stage) {
        PRESETS -> RulesPreset.entries.map { preset ->
            OptionRow("preset-${preset.id}", preset.title.uppercase()) { selectPreset(preset) }
        }
        REVIEW -> buildList {
            if (editable) {
                add(OptionRow("advanced", "EDITAR REGLAS") { go(EDIT) })
                add(OptionRow("presets", "CAMBIAR REGLAMENTO") { go(PRESETS) })
                onChangeRom?.let { add(OptionRow("rom", "CAMBIAR ROM", act = it)) }
                add(OptionRow("create", if (initial == null) "ACEPTAR Y CREAR" else "GUARDAR REGLAS") {
                    if (!busy) onChoose(choice())
                })
            }
            add(OptionRow("back", "VOLVER", act = onBack))
        }
        EDIT -> buildList {
            add(OptionRow("lives", "VIDAS", LIVES_MODES.label(livesMode), step = { livesMode = LIVES_MODES.next(livesMode, it) }) {})
            if (livesMode != "none") add(OptionRow("livescount", "NÚMERO DE VIDAS", "$livesCount",
                step = { livesCount = (livesCount + it).coerceIn(1, 20) }) {})
            add(OptionRow("cap", "NIVEL MÁXIMO", CAP_MODES.label(capMode), step = { capMode = CAP_MODES.next(capMode, it) }) {})
            if (capMode == "fixed") add(OptionRow("caplevel", "NIVEL", "$capLevel",
                step = { capLevel = (capLevel + it).coerceIn(5, 100) }) {})
            add(OptionRow("ending", "FINAL", ENDINGS.label(ending), step = { ending = ENDINGS.next(ending, it) }) {})
            add(OptionRow("after-badge", "TRAS MEDALLA", AFTER_BADGE.label(afterBadge),
                step = { afterBadge = AFTER_BADGE.next(afterBadge, it) }) {})
            if (afterBadge == "roulette") add(OptionRow("weights", "EDITAR RULETA") { go(WEIGHTS) })
            add(OptionRow("review", "REVISAR REGLAS") { go(REVIEW) })
        }
        else -> slotIds.mapIndexed { i, id ->
            OptionRow("prize-$i", prizeNames[id] ?: id, weights[i].toString(), step = { delta ->
                val next = (weights[i] + delta).coerceIn(0, 9)
                if (next > 0 || weights.indices.any { it != i && weights[it] > 0 }) {
                    weights = weights.copyOf().also { it[i] = next }
                }
            }) {}
        } + OptionRow("done-weights", "VOLVER A REGLAS") { go(EDIT) }
    }
    val current = cursor.coerceIn(rows.indices)
    fun activate(row: OptionRow) { if (row.value != null) row.step(1) else row.act() }
    BackHandler(onBack = back)
    val focus = remember { FocusRequester() }
    LaunchedEffect(stage) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Text(when (stage) {
                PRESETS -> "ELIGE EL REGLAMENTO"
                REVIEW -> "REGLAMENTO DEL LOCKE"
                EDIT -> "EDITAR REGLAS"
                else -> "PESOS DE LA RULETA"
            }, style = gbaText())
        }
        GbaWindow(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("reglamento")
            .focusRequester(focus).focusable().gbaKeys(
                onUp = { cursor = (current - 1).coerceAtLeast(0) },
                onDown = { cursor = (current + 1).coerceAtMost(rows.lastIndex) },
                onLeft = { rows[current].step(-1) },
                onRight = { rows[current].step(1) },
                onA = { activate(rows[current]) },
                onB = back,
            )) {
            androidx.compose.runtime.key(stage) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (stage == REVIEW) {
                        val lifeText = if (livesMode == "none") "Ninguna" else "$livesCount · ${LIVES_MODES.label(livesMode).lowercase()}"
                        val capText = if (capMode == "fixed") "$capLevel" else CAP_MODES.label(capMode).lowercase()
                        TabCard("REGLAS DE JUEGO", Section.ADMIN.color, Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ItemSprite("card-key", 30)
                                Column {
                                    Text(base.title, style = gbaText())
                                    Text("Juego · Pokémon Esmeralda", style = gbaText())
                                }
                            }
                            SummaryRule("potion", "Vidas · $lifeText")
                            SummaryRule("poke-ball", "Nivel máximo · $capText")
                            SummaryRule("town-map", "Final · ${ENDINGS.label(ending).lowercase()}")
                            SummaryRule("coin-case", "Tras cada medalla · ${AFTER_BADGE.label(afterBadge).lowercase()}")
                        }
                    }
                    rows.forEachIndexed { i, row -> OptionLine(row, i == current) { cursor = i; activate(row) } }
                }
            }
        }
        val hint = when (stage) {
            PRESETS -> RulesPreset.entries[current].blurb
            EDIT -> if (initial != null) "Al cambiar la regla de vidas se reinician los contadores de quienes siguen en juego." else null
            WEIGHTS -> "Un peso mayor aumenta la probabilidad. Cero desactiva el premio."
            else -> null
        }
        if (hint != null) TextBox(Modifier.fillMaxWidth()) { Text(hint, style = gbaText()) }
    }
}

@Composable
private fun SummaryRule(sprite: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ItemSprite(sprite, 24)
        Text(description, style = gbaText())
    }
}
