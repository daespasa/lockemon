package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import dev.lockemon.game.ZxSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.input.KeyboardType
import dev.lockemon.data.CaptureRules
import dev.lockemon.data.CoinRules
import dev.lockemon.data.ShopRules
import dev.lockemon.data.ShopEntry
import dev.lockemon.data.defaultShopItems
import dev.lockemon.data.SideRewards
import kotlinx.serialization.json.Json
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
import dev.lockemon.data.RoomRandomizer
import dev.lockemon.data.RouletteSlot
import dev.lockemon.data.RulesChoice
import dev.lockemon.data.RulesPreset
import dev.lockemon.ui.ajustes.OptionLine
import dev.lockemon.ui.ajustes.OptionRow
import dev.lockemon.ui.gba.GbaMenuSky
import dev.lockemon.ui.gba.GbaTextField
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
private const val CAPTURES = 4
private const val ECONOMY = 5
private const val RANDOMIZER = 6
private const val RANDOM_ADVANCED = 7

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

    var capturesDraft by rememberSaveable { mutableStateOf(Json.encodeToString(CaptureRules.serializer(), initial?.captureRules ?: CaptureRules())) }
    val captures = remember(capturesDraft) { Json.decodeFromString(CaptureRules.serializer(), capturesDraft) }
    fun setCaptures(value: CaptureRules) { capturesDraft = Json.encodeToString(CaptureRules.serializer(), value) }
    var badgeCoins by rememberSaveable { mutableIntStateOf(initial?.coins?.badge ?: 300) }
    var captureCoins by rememberSaveable { mutableIntStateOf(initial?.coins?.capture ?: 20) }
    val originalShop = initial?.shop ?: ShopRules(open = initialPreset != RulesPreset.ALTOMANDO)
    var shopOpen by rememberSaveable { mutableStateOf(originalShop.open) }
    val shopCatalogue = remember { (originalShop.items + defaultShopItems).distinctBy { it.item } }
    var shopProducts by rememberSaveable { mutableStateOf(BooleanArray(shopCatalogue.size) { index ->
        originalShop.items.any { it.item == shopCatalogue[index].item }
    }) }
    var shopPrices by rememberSaveable { mutableStateOf(shopCatalogue.map { it.price }.toIntArray()) }
    var missions by rememberSaveable { mutableStateOf(initial?.sideRewards?.missions ?: true) }
    var daily by rememberSaveable { mutableStateOf(initial?.sideRewards?.daily ?: true) }
    var scratch by rememberSaveable { mutableStateOf(initial?.sideRewards?.scratch ?: true) }
    var gacha by rememberSaveable { mutableStateOf(initial?.sideRewards?.gacha ?: true) }
    var gachaPrice by rememberSaveable { mutableIntStateOf(initial?.sideRewards?.gachaPrice ?: 400) }
    var noLegendaries by rememberSaveable { mutableStateOf(initial?.noLegendaries ?: true) }

    var randomPreset by rememberSaveable { mutableStateOf(RandomPreset.OFF) }
    var randomSettings by rememberSaveable { mutableStateOf(initial?.randomizer?.settings ?: "") }
    var randomGroup by rememberSaveable { mutableIntStateOf(0) }
    var randomReturnStage by rememberSaveable { mutableIntStateOf(EDIT) }
    var randomError by rememberSaveable { mutableStateOf("") }
    var personalSeed by rememberSaveable { mutableStateOf(initial?.randomizer?.personal ?: false) }
    var seed by rememberSaveable { mutableIntStateOf(initial?.randomizer?.seed ?: java.security.SecureRandom().nextInt(Int.MAX_VALUE - 1) + 1) }
    val randomizer = if (initial != null) initial.randomizer else randomSettings.takeIf { it.isNotEmpty() }?.let {
        RoomRandomizer(seed = seed, version = 2, seedMode = if (personalSeed) "personal" else "shared", settings = it)
    }
    val context = LocalContext.current
    val randomScope = rememberCoroutineScope()
    val settingsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) randomScope.launch {
            randomError = ""
            try {
                randomSettings = withContext(Dispatchers.IO) {
                    val stream = requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo leer el archivo." }
                    ZxSettings.read(stream).toString()
                }
                randomPreset = RandomPreset.CUSTOM
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                randomError = e.message ?: "No se pudo importar el preset."
            }
        }
    }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null && randomSettings.isNotEmpty()) randomScope.launch {
            randomError = ""
            try {
                withContext(Dispatchers.IO) {
                    val stream = requireNotNull(context.contentResolver.openOutputStream(uri)) { "No se pudo guardar el preset." }
                    ZxSettings.write(randomSettings, stream)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                randomError = e.message ?: "No se pudo guardar el preset."
            }
        }
    }

    fun pickRandomPreset(preset: RandomPreset) {
        randomPreset = preset
        randomError = ""
        randomSettings = if (preset == RandomPreset.OFF) "" else preset.settings().toString()
    }

    fun editRandomSettings(encoded: String) {
        randomSettings = encoded
        randomPreset = RandomPreset.CUSTOM
    }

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
        setCaptures(CaptureRules())
        badgeCoins = 300
        captureCoins = 20
        shopOpen = preset != RulesPreset.ALTOMANDO
        shopProducts = BooleanArray(shopCatalogue.size) { index ->
            defaultShopItems.any { it.item == shopCatalogue[index].item }
        }
        shopPrices = shopCatalogue.map { entry ->
            defaultShopItems.firstOrNull { it.item == entry.item }?.price ?: entry.price
        }.toIntArray()
        missions = true
        daily = true
        scratch = true
        gacha = true
        gachaPrice = 400
        noLegendaries = true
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
            captureRules = captures.takeIf { it != (if (keep) initial?.captureRules else CaptureRules()) },
            coins = CoinRules(badgeCoins, captureCoins).takeIf { it != (if (keep) initial?.coins else CoinRules()) },
            shop = ShopRules(shopOpen, shopCatalogue.mapIndexedNotNull { index, product ->
                ShopEntry(product.item, shopPrices[index]).takeIf { shopProducts[index] }
            })
                .takeIf { it != (if (keep) initial?.shop else ShopRules(open = base != RulesPreset.ALTOMANDO)) },
            sideRewards = SideRewards(missions, daily, scratch, gacha, gachaPrice)
                .takeIf { it != (if (keep) initial?.sideRewards else SideRewards()) },
            randomizer = randomizer.takeIf { initial == null },
            noLegendaries = noLegendaries.takeIf { it != (if (keep) initial?.noLegendaries else true) },
        )
    }

    val back: () -> Unit = {
        when (stage) {
            RANDOM_ADVANCED -> go(RANDOMIZER)
            RANDOMIZER -> go(randomReturnStage)
            WEIGHTS, CAPTURES, ECONOMY -> go(EDIT)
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
                if (initial == null) add(OptionRow("randomizer", "RANDOMIZADO") {
                    randomReturnStage = REVIEW
                    go(RANDOMIZER)
                })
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
            add(OptionRow("capture-rules", "CAPTURAS Y COMBATE") { go(CAPTURES) })
            add(OptionRow("economy-rules", "ECONOMÍA Y MINIJUEGOS") { go(ECONOMY) })
            if (initial == null) add(OptionRow("randomizer", "RANDOMIZADO") {
                randomReturnStage = EDIT
                go(RANDOMIZER)
            })
            if (afterBadge == "roulette") add(OptionRow("weights", "EDITAR RULETA") { go(WEIGHTS) })
            add(OptionRow("review", "REVISAR REGLAS") { go(REVIEW) })
        }
        CAPTURES -> listOf(
            yesNo("first", "PRIMER ENCUENTRO", captures.firstOnly) { setCaptures(captures.copy(firstOnly = it)) },
            yesNo("duplicates", "EXCEPCIÓN POR REPETIDOS", captures.duplicates) { setCaptures(captures.copy(duplicates = it)) },
            yesNo("shiny", "EXCEPCIÓN POR SHINY", captures.shiny) { setCaptures(captures.copy(shiny = it)) },
            yesNo("nicknames", "APODOS OBLIGATORIOS", captures.nicknames) { setCaptures(captures.copy(nicknames = it)) },
            yesNo("battle-items", "OBJETOS EN COMBATE", captures.battleItems) { setCaptures(captures.copy(battleItems = it)) },
            yesNo("set-mode", "COMBATE EN MODO FIJO", captures.setMode) { setCaptures(captures.copy(setMode = it)) },
            OptionRow("done-captures", "VOLVER A REGLAS") { go(EDIT) },
        )
        RANDOMIZER -> buildList {
            RandomPreset.entries.filter { it != RandomPreset.CUSTOM }.forEach { preset ->
                val title = if (randomPreset == preset) "${preset.title} ✓" else preset.title
                add(OptionRow("random-preset-${preset.name.lowercase()}", title) { pickRandomPreset(preset) })
            }
            if (randomPreset == RandomPreset.CUSTOM) add(OptionRow("random-custom", "PERSONALIZADO ✓") {})
            add(OptionRow("random-import", "IMPORTAR PRESET .RNQS") { settingsPicker.launch(arrayOf("*/*")) })
            if (randomSettings.isNotEmpty()) {
                add(OptionRow("random-export", "GUARDAR PRESET .RNQS") { exportPicker.launch("lockemon-esmeralda.rnqs") })
                add(OptionRow("random-seed-mode", "TIPO DE SEMILLA",
                    if (personalSeed) "POR JUGADOR" else "COMPARTIDA", step = { personalSeed = !personalSeed }) {})
            }
            randomGroups.forEachIndexed { index, title ->
                add(OptionRow("random-group-$index", title) {
                    randomGroup = index
                    go(RANDOM_ADVANCED)
                })
            }
            add(OptionRow("done-randomizer", if (randomReturnStage == REVIEW) "VOLVER AL RESUMEN" else "VOLVER A REGLAS") {
                go(randomReturnStage)
            })
        }
        RANDOM_ADVANCED -> randomRows(randomGroup, randomSettings.takeIf { it.isNotEmpty() }?.let(ZxSettings::decode)
            ?: ZxSettings.blank(), ::editRandomSettings) +
            OptionRow("done-random-section", "VOLVER A RANDOMIZADO") { go(RANDOMIZER) }
        ECONOMY -> buildList {
            add(yesNo("shop", "ABRIR LA TIENDA", shopOpen) { shopOpen = it })
            add(yesNo("missions", "MISIONES", missions) { missions = it })
            add(yesNo("daily", "RETO DIARIO", daily) { daily = it })
            add(yesNo("scratch", "RASCA Y GANA", scratch) { scratch = it })
            add(yesNo("gacha", "GACHAPÓN", gacha) { gacha = it })
            add(yesNo("no-legendaries", "EXCLUIR LEGENDARIOS DE PREMIOS", noLegendaries) { noLegendaries = it })
            if (shopOpen) shopCatalogue.forEachIndexed { index, product ->
                val title = shopItemNames[product.item] ?: product.item
                add(yesNo("stock-${product.item}", "VENDER ${title.uppercase()}", shopProducts[index]) { enabled ->
                    shopProducts = shopProducts.copyOf().also { it[index] = enabled }
                })
            }
            add(OptionRow("done-economy", "VOLVER A REGLAS") { go(EDIT) })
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
            Column {
                if (initial == null) {
                    Text("PASO 3/3 · REGLAS", style = MaterialTheme.typography.bodyMedium)
                }
                Text(when (stage) {
                    PRESETS -> "ELIGE EL REGLAMENTO"
                    REVIEW -> "REGLAMENTO DEL LOCKE"
                    EDIT -> "EDITAR REGLAS"
                    CAPTURES -> "CAPTURAS Y COMBATE"
                    RANDOMIZER -> "RANDOMIZADO DE SALA"
                    RANDOM_ADVANCED -> randomGroups[randomGroup]
                    ECONOMY -> "ECONOMÍA Y MINIJUEGOS"
                    else -> "PESOS DE LA RULETA"
                }, style = gbaText())
            }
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
                        rows.forEachIndexed { i, row -> OptionLine(row, i == current) { cursor = i; activate(row) } }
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
                            val houseRules = listOf(
                                if (captures.firstOnly) "Primer encuentro por zona" else "Capturas libres",
                                if (captures.duplicates) "Excepción por repetidos" else null,
                                if (captures.shiny) "Excepción por shiny" else null,
                                if (captures.nicknames) "Apodos obligatorios" else null,
                                if (!captures.battleItems) "Sin objetos en combate" else null,
                                if (captures.setMode) "Combate en modo fijo" else null,
                            ).filterNotNull()
                            houseRules.forEach { Text(it, style = gbaText()) }
                            if (captures.notes.isNotBlank()) Text(captures.notes, style = gbaText())
                            Text("Monedas · $badgeCoins ₽ por medalla y $captureCoins ₽ por captura", style = gbaText())
                            Text(if (shopOpen) "Tienda abierta" else "Tienda cerrada", style = gbaText())
                            val activities = listOfNotNull(
                                "Misiones".takeIf { missions }, "Reto diario".takeIf { daily },
                                "Rasca y gana".takeIf { scratch }, "Gachapón ($gachaPrice ₽)".takeIf { gacha },
                            )
                            if (activities.isNotEmpty()) Text(activities.joinToString(" · "), style = gbaText())
                            if (randomizer != null) {
                                val seedLabel = if (randomizer.personal) "Semilla por jugador" else "Semilla compartida ${randomizer.seed}"
                                Text("Randomizado · $seedLabel", style = gbaText())
                            }
                        }
                    }
                    if (stage == CAPTURES) {
                        RuleInput("Normas adicionales del grupo", captures.notes, numeric = false) {
                            if (it.length <= 2000) setCaptures(captures.copy(notes = it))
                        }
                    }
                    if (stage == RANDOMIZER && randomError.isNotEmpty()) Text(randomError, style = gbaText())
                    if (stage == RANDOMIZER && randomSettings.isNotEmpty() && !personalSeed) {
                        var seedText by rememberSaveable { mutableStateOf(seed.toString()) }
                        RuleInput("Semilla compartida", seedText, numeric = true) { next ->
                            val parsed = next.toIntOrNull()
                            if (next.length <= 10 && (next.isEmpty() || parsed != null && parsed > 0)) {
                                seedText = next
                                if (parsed != null) seed = parsed
                            }
                        }
                    }
                    if (stage == ECONOMY) {
                        RuleAmount("Monedas por medalla", badgeCoins) { badgeCoins = it }
                        RuleAmount("Monedas por captura", captureCoins) { captureCoins = it }
                        if (gacha) RuleAmount("Precio del gachapón", gachaPrice) { gachaPrice = it }
                        if (shopOpen) shopCatalogue.forEachIndexed { index, product ->
                            if (shopProducts[index]) androidx.compose.runtime.key(product.item) {
                                RuleAmount("Precio de ${shopItemNames[product.item] ?: product.item}", shopPrices[index]) { amount ->
                                    shopPrices = shopPrices.copyOf().also { it[index] = amount }
                                }
                            }
                        }
                    }
                    if (stage != REVIEW) rows.forEachIndexed { i, row -> OptionLine(row, i == current) { cursor = i; activate(row) } }
                }
            }
        }
        val hint = when (stage) {
            PRESETS -> RulesPreset.entries[current].blurb
            EDIT -> if (initial != null) "Al cambiar la regla de vidas se reinician los contadores de quienes siguen en juego." else null
            RANDOMIZER -> "Se genera desde tu Esmeralda original. La semilla y las opciones quedan fijadas al crear la sala."
            CAPTURES -> "El grupo aplica estas reglas durante la partida."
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

internal val shopItemNames = mapOf(
    "potion" to "Poción", "rare-candy" to "Caramelo raro",
    "revive" to "Revivir", "mystery-egg" to "Huevo misterioso",
)

private fun yesNo(id: String, title: String, enabled: Boolean, change: (Boolean) -> Unit) =
    OptionRow(id, title, if (enabled) "SÍ" else "NO", step = { change(!enabled) }) {}

@Composable
private fun RuleAmount(label: String, value: Int, change: (Int) -> Unit) {
    var draft by rememberSaveable { mutableStateOf(value.toString()) }
    LaunchedEffect(value) { if (draft.toIntOrNull() != value) draft = value.toString() }
    RuleInput(label, draft, numeric = true) { next ->
        if (next.isEmpty() || next.toIntOrNull()?.let { it in 0..100_000 } == true && next.length <= 6) {
            draft = next
            change(next.toIntOrNull() ?: 0)
        }
    }
}

@Composable
private fun RuleInput(label: String, value: String, numeric: Boolean, edit: (String) -> Unit) {
    Text(label, style = gbaText(), modifier = Modifier.padding(top = 8.dp))
    GbaTextField(
        value = value,
        onValueChange = edit,
        modifier = Modifier.fillMaxWidth(),
        contentDescription = label,
        singleLine = numeric,
        minLines = if (numeric) 1 else 3,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
    )
}
