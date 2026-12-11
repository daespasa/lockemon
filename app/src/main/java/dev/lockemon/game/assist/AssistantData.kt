package dev.lockemon.game.assist

import dev.lockemon.data.RoomState
import dev.lockemon.data.asSaveSummary
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.GrowthRate
import dev.lockemon.gen3.SaveReader
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.nds.Gen5Edition
import dev.lockemon.nds.NdsEdition
import dev.lockemon.ui.diario.recordedLocations
import java.text.Normalizer
import java.util.Locale

internal data class RouteSave(val name: String?, val captures: Set<Int>?)

internal class GameAssistantData(
    val catalog: GameData, private val version: GameVersion, private val edition: NdsEdition?,
    private val room: RoomState?,
) {
    private val member = room?.members?.firstOrNull { it.isMe }
    private val original = room?.room?.rules?.randomizer == null
    val hasCaptureRule = room?.room?.rules?.captureRules?.firstOnly ?: true
    val encounterEdition = if (original) when (edition) {
        Gen4Edition.DIAMOND -> "diamond"
        Gen4Edition.PEARL -> "pearl"
        Gen4Edition.PLATINUM -> "platinum"
        Gen4Edition.HEART_GOLD -> "heartgold"
        Gen4Edition.SOUL_SILVER -> "soulsilver"
        Gen5Edition.BLACK -> "black"
        Gen5Edition.WHITE -> "white"
        Gen5Edition.BLACK_2 -> "black-2"
        Gen5Edition.WHITE_2 -> "white-2"
        Gen5Edition.BOUNDLESS_BLACK_2 -> null
        null -> when (version) {
            GameVersion.RUBY -> "ruby"
            GameVersion.SAPPHIRE -> "sapphire"
            GameVersion.FIRE_RED -> "firered"
            GameVersion.LEAF_GREEN -> "leafgreen"
            else -> "emerald"
        }
    } else null

    private val usesEmeraldMaps = edition == null && version in
        setOf(GameVersion.EMERALD_ES, GameVersion.EMERALD_EN, GameVersion.EMERALD)
    private val usesKnownMaps = usesEmeraldMaps || (edition != null && edition != Gen5Edition.BOUNDLESS_BLACK_2)
    private val trackedRoutes by lazy {
        if (usesKnownMaps) catalog.routes().associateBy { placeKey(it.name) } else emptyMap()
    }

    fun liveMap(map: MapPosition?): String? =
        if (usesEmeraldMaps && map != null) catalog.locationName(map.group, map.number) else null

    fun savedRoute(bytes: ByteArray? = null): RouteSave {
        val summary = bytes?.let {
            if (edition == null) SaveReader.read(it, version) { id ->
                catalog.species(id)?.growthRate ?: GrowthRate.MEDIUM_FAST
            } else edition.read(it)?.asSaveSummary()
        } ?: member?.summary
        val name = summary?.takeIf { usesKnownMaps }?.let { catalog.locationName(it.mapGroup, it.mapNum) }
        val captures = member?.copy(summary = summary)?.recordedLocations()
        return RouteSave(name, captures)
    }

    fun captured(place: String, snapshot: RouteSave): Boolean? =
        trackedRoutes[placeKey(place)]?.let { route -> snapshot.captures?.contains(route.metLocation) }
}

internal fun placeKey(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKD)
    .lowercase(Locale.ROOT).replace(Regex("\\p{M}"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

internal data class EncounterEntry(val species: Int, val minLevel: Int, val maxLevel: Int)
internal data class EncounterGroup(val method: String, val pokemon: List<EncounterEntry>)

internal class EncounterGuide private constructor(private val places: Map<String, List<EncounterGroup>>) {
    val hasZones: Boolean get() = places.isNotEmpty()
    val routes: List<String> = places.keys.mapNotNull { it.removePrefix("ruta ").toIntOrNull() }
        .distinct().sorted().map { "Ruta $it" }

    fun matchingZones(query: String): List<String> {
        val key = placeKey(query)
        if (key.isEmpty()) return routes
        return places.keys.asSequence().filter { it.contains(key) }.sorted().take(30)
            .map { it.replaceFirstChar(Char::uppercaseChar) }.toList()
    }

    fun at(place: String): List<EncounterGroup> = places[placeKey(place)].orEmpty()

    companion object {
        fun read(lines: Sequence<String>, edition: String): EncounterGuide {
            val places = mutableMapOf<String, MutableList<EncounterGroup>>()
            for (line in lines) {
                if (!line.startsWith("$edition\t")) continue
                val fields = line.split('\t', limit = 4)
                if (fields.size != 4) continue
                val (_, place, method, slots) = fields
                val pokemon = slots.split(',').mapNotNull { slot ->
                    val (id, low, high) = slot.split(':', '-').takeIf { it.size == 3 } ?: return@mapNotNull null
                    val species = id.toIntOrNull() ?: return@mapNotNull null
                    val minimum = low.toIntOrNull() ?: return@mapNotNull null
                    val maximum = high.toIntOrNull() ?: return@mapNotNull null
                    EncounterEntry(species, minimum, maximum)
                }
                places.getOrPut(place) { mutableListOf() } += EncounterGroup(method, pokemon)
            }
            return EncounterGuide(places)
        }
    }
}
