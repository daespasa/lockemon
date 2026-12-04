package dev.lockemon.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.Json

private val rulesJson = Json { encodeDefaults = true }

/** Vidas: `none`, `player` (cada jugador) o `group` (compartidas). */
@Serializable
data class LivesRule(val mode: String = "none", val count: Int = 0)

/** Nivel máximo: `free`, `leader` (as del próximo líder) o `fixed` (con `level`). */
@Serializable
data class LevelCapRule(val mode: String = "leader", val level: Int = 0)

@Serializable
data class CaptureRules(
    val firstOnly: Boolean = true,
    val duplicates: Boolean = true,
    val shiny: Boolean = true,
    val nicknames: Boolean = true,
    val battleItems: Boolean = true,
    val setMode: Boolean = false,
    val notes: String = "",
)

@Serializable
data class CoinRules(val badge: Int = 300, val capture: Int = 20)

@Serializable
data class ShopEntry(val item: String, val price: Int)

@Serializable
data class ShopRules(val open: Boolean = true, val items: List<ShopEntry> = defaultShopItems)

val defaultShopItems = listOf(
    ShopEntry("potion", 300), ShopEntry("rare-candy", 1200),
    ShopEntry("revive", 1500), ShopEntry("mystery-egg", 3000),
)

@Serializable
data class RoomRandomizer(
    val seed: Int,
    val wild: Boolean = false,
    val starters: Boolean = false,
    val version: Int = 1,
    val seedMode: String = "shared",
    val settings: String? = null,
) {
    val personal: Boolean get() = seedMode == "personal"
}

@Serializable
data class SideRewards(
    val missions: Boolean = true,
    val daily: Boolean = true,
    val scratch: Boolean = true,
    val gacha: Boolean = true,
    val gachaPrice: Int = 400,
)

/**
 * Reglamento resuelto por el servidor (`rooms.rules`).
 */
@Serializable
data class Rules(
    val version: Int = 1,
    val preset: String = RulesPreset.CLASICO.id,
    val lives: LivesRule = LivesRule(),
    val levelCap: LevelCapRule = LevelCapRule(),
    val ending: String = "hall_of_fame",
    val afterBadge: String = "roulette",
    val roulette: List<RouletteSlot> = emptyList(),
    val captureRules: CaptureRules = CaptureRules(),
    val coins: CoinRules = CoinRules(),
    val shop: ShopRules = ShopRules(),
    val sideRewards: SideRewards = SideRewards(),
    val noLegendaries: Boolean = true,
    val randomizer: RoomRandomizer? = null,
)

@Serializable
data class RouletteSlot(val prize: String, val weight: Int)

@Serializable
data class RankEntry(val member: String, val place: Int, val badges: Int = 0, val deaths: Int = 0, val playSeconds: Long = 0)

/** Resultado del locke terminado: `reason` es `hall_of_fame`, `all_eliminated` o `admin`; `winner` puede ir vacío. */
@Serializable
data class RoomResult(val reason: String = "", val winner: String = "", val ranking: List<RankEntry> = emptyList())

/** Reglamentos de serie (los mismos ids que `server/pb_hooks/lib/rules.js`). */
enum class RulesPreset(val id: String, val title: String, val blurb: String) {
    TRANQUILA("tranquila", "Ruta tranquila", "Sin vidas ni nivel máximo."),
    CLASICO("clasico", "Nuzlocke clásico", "El de siempre."),
    ALTOMANDO("altomando", "Alto Mando", "Tres vidas. Sin tienda."),
}

/** Lo que el jugador elige al crear la sala: un reglamento de serie y, si toca opciones avanzadas, sus cambios. */
data class RulesChoice(
    val preset: RulesPreset,
    val lives: LivesRule? = null,
    val levelCap: LevelCapRule? = null,
    val ending: String? = null,
    val afterBadge: String? = null,
    val roulette: List<RouletteSlot>? = null,
    val resetPreset: Boolean = false,
    val captureRules: CaptureRules? = null,
    val coins: CoinRules? = null,
    val shop: ShopRules? = null,
    val sideRewards: SideRewards? = null,
    val noLegendaries: Boolean? = null,
    val randomizer: RoomRandomizer? = null,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("preset", preset.id)
        if (resetPreset) put("resetPreset", true)
        randomizer?.let { put("randomizer", rulesJson.encodeToJsonElement(it)) }
        putJsonObject("overrides") {
            lives?.let { putJsonObject("lives") { put("mode", it.mode); put("count", it.count) } }
            levelCap?.let { putJsonObject("levelCap") { put("mode", it.mode); put("level", it.level) } }
            ending?.let { put("ending", it) }
            afterBadge?.let { put("afterBadge", it) }
            roulette?.let { put("roulette", rulesJson.encodeToJsonElement(it)) }
            captureRules?.let { put("captureRules", rulesJson.encodeToJsonElement(it)) }
            coins?.let { put("coins", rulesJson.encodeToJsonElement(it)) }
            shop?.let { put("shop", rulesJson.encodeToJsonElement(it)) }
            sideRewards?.let { put("sideRewards", rulesJson.encodeToJsonElement(it)) }
            noLegendaries?.let { put("noLegendaries", it) }
        }
    }
}
