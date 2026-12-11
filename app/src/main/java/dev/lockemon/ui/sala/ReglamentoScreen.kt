package dev.lockemon.ui.sala

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lockemon.data.*
import dev.lockemon.game.ZxSettings
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.ItemSprite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal fun RulesPreset.slots(): List<RouletteSlot> = defaultRoulette()

internal val prizeNames = mapOf(
    "rare-candy" to "Caramelo raro",
    "mystery-egg" to "Huevo misterioso",
    "revive" to "Revivir",
    "coins-300" to "+300 ₽",
    "lose-item" to "Pierdes un objeto",
    "random-pokemon" to "Pokémon aleatorio",
    "nothing" to "Nada",
    "random-tm" to "MT al azar",
)

private val prizeSprites = mapOf(
    "rare-candy" to "rare-candy",
    "mystery-egg" to "lucky-egg",
    "revive" to "revive",
    "coins-300" to "coin-case",
    "lose-item" to "potion",
    "random-pokemon" to "poke-ball",
    "random-tm" to "tm-case",
)

internal val shopItemNames = mapOf(
    "potion" to "Poción",
    "rare-candy" to "Caramelo raro",
    "revive" to "Revivir",
    "mystery-egg" to "Huevo misterioso",
)

private val shopItemSprites = mapOf(
    "potion" to "potion",
    "rare-candy" to "rare-candy",
    "revive" to "revive",
    "mystery-egg" to "lucky-egg",
)

private val LIVES_MODES = listOf("none" to "Ninguna", "player" to "Por jugador", "group" to "Del grupo")
private val CAP_MODES = listOf("free" to "Libre", "leader" to "As del líder", "fixed" to "Nivel fijo")
private val AFTER_BADGE = listOf("roulette" to "Ruleta", "egg" to "Huevo", "none" to "Nada")
private val ENDINGS = listOf("hall_of_fame" to "Salón de la Fama", "admin" to "Cierra el admin")

@Composable
fun ReglamentoScreen(
    onChoose: (RulesChoice) -> Unit,
    onBack: () -> Unit,
    initial: Rules? = null,
    editable: Boolean = true,
    onChangeRom: (() -> Unit)? = null,
    busy: Boolean = false,
    nds: Boolean = false,
) {
    val initialPreset = RulesPreset.entries.find { it.id == initial?.preset } ?: RulesPreset.CLASICO
    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var base by rememberSaveable { mutableStateOf(initialPreset) }
    var reset by rememberSaveable { mutableStateOf(false) }

    val initLives = initial?.lives ?: initialPreset.defaultLives()
    var livesMode by rememberSaveable { mutableStateOf(initLives.mode) }
    var livesCount by rememberSaveable { mutableIntStateOf(initLives.count.takeIf { it > 0 } ?: 5) }

    val initCap = initial?.levelCap ?: initialPreset.defaultLevelCap()
    var capMode by rememberSaveable { mutableStateOf(initCap.mode) }
    var capLevel by rememberSaveable { mutableIntStateOf(initCap.level.takeIf { it > 0 } ?: 50) }

    var ending by rememberSaveable { mutableStateOf(initial?.ending ?: "hall_of_fame") }
    var afterBadge by rememberSaveable { mutableStateOf(initial?.afterBadge ?: "roulette") }

    val savedSlots = remember(initial, initialPreset) {
        initial?.roulette?.takeIf { it.isNotEmpty() } ?: initialPreset.defaultRoulette()
    }
    var slotIds by rememberSaveable { mutableStateOf(ArrayList(savedSlots.map { it.prize })) }
    var weights by rememberSaveable { mutableStateOf(savedSlots.map { it.weight }.toIntArray()) }

    val initCaptures = initial?.captureRules ?: initialPreset.defaultCaptureRules()
    var capturesDraft by rememberSaveable {
        mutableStateOf(Json.encodeToString(CaptureRules.serializer(), initCaptures))
    }
    val captures = remember(capturesDraft) { Json.decodeFromString(CaptureRules.serializer(), capturesDraft) }
    fun setCaptures(value: CaptureRules) {
        capturesDraft = Json.encodeToString(CaptureRules.serializer(), value)
    }

    val initCoins = initial?.coins ?: initialPreset.defaultCoins()
    var badgeCoins by rememberSaveable { mutableIntStateOf(initCoins.badge) }
    var captureCoins by rememberSaveable { mutableIntStateOf(initCoins.capture) }

    val originalShop = initial?.shop ?: initialPreset.defaultShop()
    val shopCatalogue = remember(originalShop) { (originalShop.items + defaultShopItems).distinctBy { it.item } }
    var shopOpen by rememberSaveable { mutableStateOf(originalShop.open) }
    var shopProducts by rememberSaveable {
        mutableStateOf(BooleanArray(shopCatalogue.size) { idx ->
            originalShop.items.any { it.item == shopCatalogue[idx].item }
        })
    }
    var shopPrices by rememberSaveable { mutableStateOf(shopCatalogue.map { it.price }.toIntArray()) }

    val initSide = initial?.sideRewards ?: initialPreset.defaultSideRewards()
    var missions by rememberSaveable { mutableStateOf(initSide.missions) }
    var daily by rememberSaveable { mutableStateOf(initSide.daily) }
    var scratch by rememberSaveable { mutableStateOf(initSide.scratch) }
    var gacha by rememberSaveable { mutableStateOf(initSide.gacha) }
    var gachaPrice by rememberSaveable { mutableIntStateOf(initSide.gachaPrice) }
    var noLegendaries by rememberSaveable { mutableStateOf(initial?.noLegendaries ?: initialPreset.defaultNoLegendaries()) }

    var randomPreset by rememberSaveable { mutableStateOf(RandomPreset.OFF) }
    var randomSettings by rememberSaveable { mutableStateOf(initial?.randomizer?.settings ?: "") }
    var expandedRandomGroup by rememberSaveable { mutableIntStateOf(-1) }
    var randomError by rememberSaveable { mutableStateOf("") }
    var personalSeed by rememberSaveable { mutableStateOf(initial?.randomizer?.personal ?: false) }
    var seed by rememberSaveable { mutableIntStateOf(initial?.randomizer?.seed ?: java.security.SecureRandom().nextInt(Int.MAX_VALUE - 1) + 1) }

    val randomizer = if (initial != null) {
        initial.randomizer
    } else {
        randomSettings.takeIf { it.isNotEmpty() }?.let {
            RoomRandomizer(seed = seed, version = 2, seedMode = if (personalSeed) "personal" else "shared", settings = it)
        }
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

    fun selectPreset(preset: RulesPreset) {
        base = preset
        reset = initial != null
        val defLives = preset.defaultLives()
        livesMode = defLives.mode
        livesCount = defLives.count.takeIf { it > 0 } ?: 5
        val defCap = preset.defaultLevelCap()
        capMode = defCap.mode
        capLevel = defCap.level.takeIf { it > 0 } ?: 50
        ending = "hall_of_fame"
        afterBadge = "roulette"
        val defSlots = preset.defaultRoulette()
        slotIds = ArrayList(defSlots.map { it.prize })
        weights = defSlots.map { it.weight }.toIntArray()
        setCaptures(preset.defaultCaptureRules())
        val defCoins = preset.defaultCoins()
        badgeCoins = defCoins.badge
        captureCoins = defCoins.capture
        val defShop = preset.defaultShop()
        shopOpen = defShop.open
        shopProducts = BooleanArray(shopCatalogue.size) { index ->
            defShop.items.any { it.item == shopCatalogue[index].item }
        }
        shopPrices = shopCatalogue.map { entry ->
            defShop.items.firstOrNull { it.item == entry.item }?.price ?: entry.price
        }.toIntArray()
        val defSide = preset.defaultSideRewards()
        missions = defSide.missions
        daily = defSide.daily
        scratch = defSide.scratch
        gacha = defSide.gacha
        gachaPrice = defSide.gachaPrice
        noLegendaries = preset.defaultNoLegendaries()
    }

    fun choice(): RulesChoice {
        val lives = if (livesMode == "none") LivesRule() else LivesRule(livesMode, livesCount)
        val cap = LevelCapRule(capMode, if (capMode == "fixed") capLevel else 0)
        val keep = initial != null && !reset
        val slots = slotIds.zip(weights.toList(), ::RouletteSlot)
        val currentShop = ShopRules(
            open = shopOpen,
            items = shopCatalogue.mapIndexedNotNull { idx, product ->
                ShopEntry(product.item, shopPrices[idx]).takeIf { shopProducts[idx] }
            },
        )
        val currentSide = SideRewards(missions, daily, scratch, gacha, gachaPrice)
        val currentCoins = CoinRules(badgeCoins, captureCoins)

        return RulesChoice(
            preset = base,
            lives = lives.takeIf { keep || it != base.defaultLives() },
            levelCap = cap.takeIf { keep || it != base.defaultLevelCap() },
            ending = ending.takeIf { keep || it != "hall_of_fame" },
            afterBadge = afterBadge.takeIf { keep || it != "roulette" },
            roulette = slots.takeIf { it != (if (keep) savedSlots else base.defaultRoulette()) },
            resetPreset = reset,
            captureRules = captures.takeIf { it != (if (keep) initial?.captureRules else base.defaultCaptureRules()) },
            coins = currentCoins.takeIf { it != (if (keep) initial?.coins else base.defaultCoins()) },
            shop = currentShop.takeIf { it != (if (keep) initial?.shop else base.defaultShop()) },
            sideRewards = currentSide.takeIf { it != (if (keep) initial?.sideRewards else base.defaultSideRewards()) },
            randomizer = randomizer.takeIf { initial == null },
            noLegendaries = noLegendaries.takeIf { it != (if (keep) initial?.noLegendaries else base.defaultNoLegendaries()) },
        )
    }

    BackHandler(onBack = onBack)

    val tabColors = listOf(Section.ADMIN.color, Section.PARTIDA.color, Section.PREMIOS.color)
    val activeColor = tabColors[activeTab]
    val liveLifeLabel = if (livesMode == "none") "Sin vidas" else "$livesCount vidas (${LIVES_MODES.first { it.first == livesMode }.second.lowercase()})"
    val liveRandomLabel = if (initial != null) {
        if (initial.randomizer != null) "Randomizado · ${if (initial.randomizer.personal) "individual" else "semilla ${initial.randomizer.seed}"}" else "Esmeralda original"
    } else if (randomSettings.isEmpty()) {
        "Original"
    } else {
        "${randomPreset.title} · ${if (personalSeed) "individual" else "semilla $seed"}"
    }

    Column(
        Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp).testTag("reglamento"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (initial == null) "PASO 3/3 · CONFIGURAR SALA" else "REGLAMENTO DEL LOCKE",
                        style = gbaText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(base.title, Section.ADMIN.color)
                }
                Text(
                    "$liveLifeLabel · $liveRandomLabel",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF424E47)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        SmallTabs(
            labels = listOf("REGLAS", if (nds) "JUEGO" else "RANDOM", "ECONOMÍA"),
            selected = activeTab,
            color = activeColor,
            tag = { "rules-tab-$it" },
            fillWidth = true,
            onSelect = { activeTab = it },
        )

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                0 -> RulesTabContent(
                    base = base,
                    editable = editable,
                    isEditExisting = initial != null,
                    livesMode = livesMode,
                    livesCount = livesCount,
                    capMode = capMode,
                    capLevel = capLevel,
                    afterBadge = afterBadge,
                    ending = ending,
                    captures = captures,
                    onSelectPreset = ::selectPreset,
                    onLivesMode = { livesMode = it },
                    onLivesCount = { livesCount = it },
                    onCapMode = { capMode = it },
                    onCapLevel = { capLevel = it },
                    onAfterBadge = { afterBadge = it },
                    onEnding = { ending = it },
                    onCaptures = ::setCaptures,
                    onChangeRom = onChangeRom,
                )
                1 -> if (nds) {
                    TabCard("NINTENDO DS · GEN 4", activeColor, Modifier.fillMaxWidth()) {
                        Text("Usa tu volcado original de Diamante, Perla, Platino, Oro HeartGold o Plata SoulSilver. Estas salas juegan sin randomizador integrado.",
                            style = gbaText())
                    }
                } else RandomizerTabContent(
                    existingRandomizer = initial?.randomizer,
                    isExistingRoom = initial != null,
                    editable = editable,
                    randomPreset = randomPreset,
                    randomSettings = randomSettings,
                    randomError = randomError,
                    personalSeed = personalSeed,
                    seed = seed,
                    expandedGroup = expandedRandomGroup,
                    onSelectPreset = ::pickRandomPreset,
                    onSeedMode = { personalSeed = it },
                    onSeedChange = { seed = it },
                    onRerollSeed = { seed = java.security.SecureRandom().nextInt(Int.MAX_VALUE - 1) + 1 },
                    onImport = { settingsPicker.launch(arrayOf("*/*")) },
                    onExport = { exportPicker.launch("lockemon-esmeralda.rnqs") },
                    onToggleGroup = { id -> expandedRandomGroup = if (expandedRandomGroup == id) -1 else id },
                    onEditSettings = ::editRandomSettings,
                )
                else -> EconomyTabContent(
                    editable = editable,
                    badgeCoins = badgeCoins,
                    captureCoins = captureCoins,
                    missions = missions,
                    daily = daily,
                    scratch = scratch,
                    gacha = gacha,
                    gachaPrice = gachaPrice,
                    noLegendaries = noLegendaries,
                    shopOpen = shopOpen,
                    shopCatalogue = shopCatalogue,
                    shopProducts = shopProducts,
                    shopPrices = shopPrices,
                    showRoulette = afterBadge == "roulette",
                    slotIds = slotIds,
                    weights = weights,
                    onBadgeCoins = { badgeCoins = it },
                    onCaptureCoins = { captureCoins = it },
                    onMissions = { missions = it },
                    onDaily = { daily = it },
                    onScratch = { scratch = it },
                    onGacha = { gacha = it },
                    onGachaPrice = { gachaPrice = it },
                    onNoLegendaries = { noLegendaries = it },
                    onShopOpen = { shopOpen = it },
                    onToggleProduct = { idx, enabled -> shopProducts = shopProducts.copyOf().also { it[idx] = enabled } },
                    onPriceChange = { idx, price -> shopPrices = shopPrices.copyOf().also { it[idx] = price } },
                    onWeightChange = { idx, next ->
                        if (next > 0 || weights.indices.any { it != idx && weights[it] > 0 }) {
                            weights = weights.copyOf().also { it[idx] = next }
                        }
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoomAction("VOLVER", "option-back", onBack, Modifier.weight(1f), enabled = !busy)
            if (editable) {
                RoomAction(
                    label = if (initial == null) "CREAR SALA" else "GUARDAR REGLAS",
                    tag = "option-create",
                    onClick = { if (!busy) onChoose(choice()) },
                    modifier = Modifier.weight(1.4f),
                    tone = Section.DIARIO.color,
                    enabled = !busy,
                )
            }
        }
    }
}

@Composable
private fun RulesTabContent(
    base: RulesPreset,
    editable: Boolean,
    isEditExisting: Boolean,
    livesMode: String,
    livesCount: Int,
    capMode: String,
    capLevel: Int,
    afterBadge: String,
    ending: String,
    captures: CaptureRules,
    onSelectPreset: (RulesPreset) -> Unit,
    onLivesMode: (String) -> Unit,
    onLivesCount: (Int) -> Unit,
    onCapMode: (String) -> Unit,
    onCapLevel: (Int) -> Unit,
    onAfterBadge: (String) -> Unit,
    onEnding: (String) -> Unit,
    onCaptures: (CaptureRules) -> Unit,
    onChangeRom: (() -> Unit)?,
) {
    val accent = Section.ADMIN.color
    Text("ESTILO DEL LOCKE", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp))
    RulesPreset.entries.forEach { preset ->
        PresetCard(
            tag = "option-preset-${preset.id}",
            icon = preset.icon,
            title = preset.title,
            blurb = preset.blurb,
            selected = base == preset,
            accent = accent,
            highlights = preset.highlights,
            enabled = editable,
            onClick = { onSelectPreset(preset) },
        )
    }

    TabCard("REGLAS BÁSICAS", accent, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ChipSelector("lives-mode", "Vidas", LIVES_MODES, livesMode, accent, editable, onLivesMode)
            if (livesMode != "none") {
                GbaStepperRow(
                    tag = "lives-count",
                    title = "Número de vidas",
                    valueText = "$livesCount",
                    canDecrement = livesCount > 1,
                    canIncrement = livesCount < 20,
                    enabled = editable,
                    icon = "potion",
                    subtitle = if (isEditExisting) "Al cambiar esta regla se reinician los contadores activos." else null,
                    onStep = { d -> onLivesCount((livesCount + d).coerceIn(1, 20)) },
                )
            }
            ChipSelector("cap-mode", "Nivel máximo", CAP_MODES, capMode, accent, editable, onCapMode)
            if (capMode == "fixed") {
                GbaStepperRow(
                    tag = "cap-level",
                    title = "Tope fijo de nivel",
                    valueText = "Nv. $capLevel",
                    canDecrement = capLevel > 5,
                    canIncrement = capLevel < 100,
                    enabled = editable,
                    icon = "rare-candy",
                    onStep = { d -> onCapLevel((capLevel + d * 5).coerceIn(5, 100)) },
                )
            }
            ChipSelector("after-badge", "Tras cada medalla", AFTER_BADGE, afterBadge, accent, editable, onAfterBadge)
            ChipSelector("ending", "Final del locke", ENDINGS, ending, accent, editable, onEnding)
        }
    }

    TabCard("CAPTURAS Y COMBATE", accent, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GbaToggleRow(
                "capture-first", "Primer encuentro por ruta", captures.firstOnly, accent,
                "Solo cuenta el primer Pokémon salvaje de cada zona.", editable, "poke-ball",
            ) { onCaptures(captures.copy(firstOnly = it)) }
            GbaToggleRow(
                "capture-duplicates", "Cláusula de repetidos", captures.duplicates, accent,
                "Ignora especies o líneas evolutivas ya capturadas.", editable,
            ) { onCaptures(captures.copy(duplicates = it)) }
            GbaToggleRow(
                "capture-shiny", "Excepción por shiny", captures.shiny, accent,
                "Permite capturar cualquier variocolor aunque no sea primero.", editable,
            ) { onCaptures(captures.copy(shiny = it)) }
            GbaToggleRow(
                "capture-nicknames", "Apodos obligatorios", captures.nicknames, accent,
                "Cada captura debe llevar mote.", editable,
            ) { onCaptures(captures.copy(nicknames = it)) }
            GbaToggleRow(
                "capture-battle-items", "Objetos en combate", captures.battleItems, accent,
                "Permite usar pociones o curas de mochila durante un combate.", editable,
            ) { onCaptures(captures.copy(battleItems = it)) }
            GbaToggleRow(
                "capture-set-mode", "Combate en modo Fijo", captures.setMode, accent,
                "Sin cambio gratuito tras debilitar al Pokémon rival.", editable,
            ) { onCaptures(captures.copy(setMode = it)) }

            Text("Normas adicionales del grupo", style = gbaText(), modifier = Modifier.padding(top = 6.dp))
            if (editable) {
                GbaTextField(
                    value = captures.notes,
                    onValueChange = { if (it.length <= 2000) onCaptures(captures.copy(notes = it)) },
                    modifier = Modifier.fillMaxWidth().testTag("capture-notes"),
                    contentDescription = "Normas adicionales del grupo",
                    singleLine = false,
                    minLines = 2,
                )
            } else {
                Text(
                    captures.notes.ifBlank { "Sin normas adicionales." },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("capture-notes"),
                )
            }
        }
    }

    if (editable && onChangeRom != null) {
        RoomAction("CAMBIAR ARCHIVO ROM (.GBA)", "option-change-rom", onChangeRom, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RandomizerTabContent(
    existingRandomizer: RoomRandomizer?,
    isExistingRoom: Boolean,
    editable: Boolean,
    randomPreset: RandomPreset,
    randomSettings: String,
    randomError: String,
    personalSeed: Boolean,
    seed: Int,
    expandedGroup: Int,
    onSelectPreset: (RandomPreset) -> Unit,
    onSeedMode: (Boolean) -> Unit,
    onSeedChange: (Int) -> Unit,
    onRerollSeed: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onToggleGroup: (Int) -> Unit,
    onEditSettings: (String) -> Unit,
) {
    val accent = Section.PARTIDA.color
    if (isExistingRoom) {
        TabCard("RANDOMIZADO DE LA SALA", accent, Modifier.fillMaxWidth()) {
            if (existingRandomizer == null) {
                Text("Esta sala juega con Pokémon Esmeralda original (sin randomizar).", style = gbaText())
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (existingRandomizer.personal) "Semilla individual por jugador (base ${existingRandomizer.seed})"
                        else "Semilla compartida · ${existingRandomizer.seed}",
                        style = gbaText(),
                    )
                    val summary = remember(existingRandomizer.settings) {
                        existingRandomizer.settings?.let(::summarizeRandomSettings) ?: listOfNotNull(
                            "Iniciales al azar".takeIf { existingRandomizer.starters },
                            "Salvajes al azar".takeIf { existingRandomizer.wild },
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        summary.forEach { StatusPill(it, lerpColorLight(accent)) }
                    }
                    Text(
                        "La semilla y los ajustes del randomizado quedan fijados al crear la sala.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF48524C)),
                    )
                }
            }
        }
        return
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("PERFIL DE RANDOMIZADO", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp))
        if (randomPreset == RandomPreset.CUSTOM) {
            StatusPill("PERSONALIZADO", accent, Modifier.testTag("random-custom-badge"))
        }
    }

    RandomPreset.entries.filter { it != RandomPreset.CUSTOM }.forEach { preset ->
        PresetCard(
            tag = "option-random-preset-${preset.name.lowercase()}",
            icon = preset.icon,
            title = preset.title,
            blurb = preset.subtitle,
            selected = randomPreset == preset,
            accent = accent,
            badge = preset.badge,
            highlights = preset.highlights,
            enabled = editable,
            onClick = { onSelectPreset(preset) },
        )
    }

    TabCard("SEMILLA Y ARCHIVO .RNQS", accent, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (randomSettings.isNotEmpty()) {
                ChipSelector(
                    tagPrefix = "seed-mode",
                    label = "Modo de semilla",
                    options = listOf(false to "Compartida", true to "Por jugador"),
                    selectedKey = personalSeed,
                    accent = accent,
                    enabled = editable,
                    onSelect = onSeedMode,
                )
                if (!personalSeed) {
                    var seedText by rememberSaveable(seed) { mutableStateOf(seed.toString()) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GbaTextField(
                            value = seedText,
                            onValueChange = { next ->
                                val parsed = next.toIntOrNull()
                                if (next.length <= 10 && (next.isEmpty() || parsed != null && parsed > 0)) {
                                    seedText = next
                                    if (parsed != null) onSeedChange(parsed)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("random-seed-input"),
                            contentDescription = "Semilla compartida",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        RoomAction("AZAR", "random-reroll", onRerollSeed, enabled = editable)
                    }
                }
            } else {
                Text(
                    "Con «Original» no se modifica tu ROM de Esmeralda. Elige un perfil o importa un .rnqs.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF48524C)),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoomAction("IMPORTAR .RNQS", "random-import", onImport, Modifier.weight(1f), enabled = editable)
                if (randomSettings.isNotEmpty()) {
                    RoomAction("EXPORTAR .RNQS", "random-export", onExport, Modifier.weight(1f), enabled = editable)
                }
            }
            if (randomError.isNotEmpty()) {
                Text(randomError, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFB02A2A)))
            }
        }
    }

    val decodedSettings = remember(randomSettings) {
        randomSettings.takeIf { it.isNotEmpty() }?.let(ZxSettings::decode) ?: ZxSettings.blank()
    }

    if (randomSettings.isNotEmpty()) {
        TabCard("CALIDAD DE VIDA (ESMERALDA)", accent, Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                qolControls(decodedSettings, onEditSettings).forEach { control ->
                    GbaToggleRow(
                        tag = "zx-${control.id}",
                        title = control.label,
                        checked = control.checked,
                        accent = accent,
                        subtitle = control.subtitle,
                        enabled = editable,
                        onToggle = control.onToggle,
                    )
                }
            }
        }
    }

    Text("AJUSTES AVANZADOS POR SECCIÓN", style = gbaText(), modifier = Modifier.padding(horizontal = 4.dp))
    val groups = buildRandomGroups(decodedSettings, onEditSettings)
    groups.forEach { group ->
        val badgeText = if (group.activeCount == 0) "Original" else "${group.activeCount} activas"
        ExpandableSection(
            tag = "random-group-${group.id}",
            title = group.title,
            icon = group.icon,
            accent = accent,
            summaryBadge = badgeText,
            expanded = expandedGroup == group.id,
            onToggle = { onToggleGroup(group.id) },
        ) {
            group.controls.forEach { control ->
                RandomControlView(control, accent, editable)
            }
        }
    }
}

@Composable
private fun RandomControlView(control: RandomControl, accent: Color, editable: Boolean) {
    when (control) {
        is RandomControl.Toggle -> GbaToggleRow(
            tag = "zx-${control.id}",
            title = control.label,
            checked = control.checked,
            accent = accent,
            subtitle = control.subtitle,
            enabled = editable,
            onToggle = control.onToggle,
        )
        is RandomControl.Chips -> ChipSelector(
            tagPrefix = "zx-${control.id}",
            label = control.label,
            options = control.options,
            selectedKey = control.selectedIndex,
            accent = accent,
            enabled = editable,
            onSelect = control.onSelect,
        )
        is RandomControl.Stepper -> GbaStepperRow(
            tag = "zx-${control.id}",
            title = control.label,
            valueText = "${control.value}${control.unit}",
            canDecrement = control.value > control.range.first,
            canIncrement = control.value < control.range.last,
            enabled = editable,
            subtitle = control.subtitle,
            onStep = control.onStep,
        )
    }
}

@Composable
private fun EconomyTabContent(
    editable: Boolean,
    badgeCoins: Int,
    captureCoins: Int,
    missions: Boolean,
    daily: Boolean,
    scratch: Boolean,
    gacha: Boolean,
    gachaPrice: Int,
    noLegendaries: Boolean,
    shopOpen: Boolean,
    shopCatalogue: List<ShopEntry>,
    shopProducts: BooleanArray,
    shopPrices: IntArray,
    showRoulette: Boolean,
    slotIds: List<String>,
    weights: IntArray,
    onBadgeCoins: (Int) -> Unit,
    onCaptureCoins: (Int) -> Unit,
    onMissions: (Boolean) -> Unit,
    onDaily: (Boolean) -> Unit,
    onScratch: (Boolean) -> Unit,
    onGacha: (Boolean) -> Unit,
    onGachaPrice: (Int) -> Unit,
    onNoLegendaries: (Boolean) -> Unit,
    onShopOpen: (Boolean) -> Unit,
    onToggleProduct: (Int, Boolean) -> Unit,
    onPriceChange: (Int, Int) -> Unit,
    onWeightChange: (Int, Int) -> Unit,
) {
    val accent = Section.PREMIOS.color

    TabCard("MONEDAS Y ACTIVIDADES", accent, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GbaStepperRow(
                tag = "economy-coins-badge",
                title = "Monedas por medalla",
                valueText = "$badgeCoins ₽",
                canDecrement = badgeCoins > 0,
                canIncrement = badgeCoins < 100_000,
                enabled = editable,
                icon = "amulet-coin",
                onStep = { d -> onBadgeCoins((badgeCoins + d * 50).coerceIn(0, 100_000)) },
            )
            GbaStepperRow(
                tag = "economy-coins-capture",
                title = "Monedas por captura",
                valueText = "$captureCoins ₽",
                canDecrement = captureCoins > 0,
                canIncrement = captureCoins < 100_000,
                enabled = editable,
                onStep = { d -> onCaptureCoins((captureCoins + d * 5).coerceIn(0, 100_000)) },
            )
            GbaToggleRow("economy-missions", "Misiones por medalla", missions, accent, enabled = editable, onToggle = onMissions)
            GbaToggleRow("economy-daily", "Reto diario", daily, accent, enabled = editable, onToggle = onDaily)
            GbaToggleRow("economy-scratch", "Rasca y gana", scratch, accent, enabled = editable, onToggle = onScratch)
            GbaToggleRow("economy-gacha", "Gachapón de huevos", gacha, accent, enabled = editable, onToggle = onGacha)
            if (gacha) {
                GbaStepperRow(
                    tag = "economy-gacha-price",
                    title = "Precio del gachapón",
                    valueText = "$gachaPrice ₽",
                    canDecrement = gachaPrice > 0,
                    canIncrement = gachaPrice < 100_000,
                    enabled = editable,
                    icon = "lucky-egg",
                    onStep = { d -> onGachaPrice((gachaPrice + d * 50).coerceIn(0, 100_000)) },
                )
            }
            GbaToggleRow(
                "economy-no-legendaries",
                "Excluir legendarios de premios",
                noLegendaries,
                accent,
                "Evita legendarios en gachapón o ruleta.",
                editable,
                onToggle = onNoLegendaries,
            )
        }
    }

    TabCard("TIENDA DE SALA", accent, Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GbaToggleRow("economy-shop-open", "Abrir tienda de sala", shopOpen, accent, enabled = editable, icon = "coin-case", onToggle = onShopOpen)
            if (shopOpen) {
                shopCatalogue.forEachIndexed { idx, product ->
                    val name = shopItemNames[product.item] ?: product.item
                    val sprite = shopItemSprites[product.item]
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF0EFE8), RoundedCornerShape(6.dp))
                            .border(1.5.dp, GbaShadow, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        GbaToggleRow(
                            tag = "economy-stock-${product.item}",
                            title = "Vender $name",
                            checked = shopProducts[idx],
                            accent = accent,
                            enabled = editable,
                            icon = sprite,
                        ) { onToggleProduct(idx, it) }
                        if (shopProducts[idx]) {
                            GbaStepperRow(
                                tag = "economy-price-${product.item}",
                                title = "Precio de $name",
                                valueText = "${shopPrices[idx]} ₽",
                                canDecrement = shopPrices[idx] >= 50,
                                canIncrement = shopPrices[idx] < 100_000,
                                enabled = editable,
                                onStep = { d -> onPriceChange(idx, (shopPrices[idx] + d * 50).coerceIn(0, 100_000)) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRoulette) {
        val totalWeight = weights.sum().coerceAtLeast(1)
        TabCard("PESOS DE LA RULETA", accent, Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Peso 0 desactiva el premio. A mayor peso, mayor probabilidad tras cada medalla.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF48524C)),
                )
                slotIds.forEachIndexed { idx, id ->
                    val w = weights[idx]
                    val pct = (w * 100f / totalWeight).toInt()
                    val canDecrease = w > 0 && (w > 1 || weights.indices.any { it != idx && weights[it] > 0 })
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GbaStepperRow(
                            tag = "roulette-weight-$id",
                            title = prizeNames[id] ?: id,
                            valueText = "$w",
                            canDecrement = canDecrease,
                            canIncrement = w < 9,
                            enabled = editable,
                            icon = prizeSprites[id],
                            trailingBadge = "$pct%",
                            onStep = { d -> onWeightChange(idx, (w + d).coerceIn(0, 9)) },
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(Color(0xFFE2E2DC), RoundedCornerShape(4.dp))
                                .border(1.dp, GbaShadow, RoundedCornerShape(4.dp)),
                        ) {
                            if (w > 0) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((w.toFloat() / totalWeight.toFloat()).coerceIn(0.05f, 1f))
                                        .background(accent, RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun lerpColorLight(color: Color): Color = Color(
    red = color.red + (1f - color.red) * 0.65f,
    green = color.green + (1f - color.green) * 0.65f,
    blue = color.blue + (1f - color.blue) * 0.65f,
    alpha = 1f,
)
