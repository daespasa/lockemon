package dev.lockemon.gen3

interface GameData {
    fun species(internalId: Int): SpeciesInfo?
    fun item(gen3Id: Int): ItemInfo?
    fun move(id: Int): MoveInfo?
    fun ability(id: Int): AbilityInfo?
    fun locationName(mapGroup: Int, mapNum: Int): String?
    /** Movimientos por nivel en el orden del juego: (nivel, movimiento). */
    fun learnset(internalId: Int): List<Pair<Int, Int>> = emptyList()
    fun allSpecies(): List<SpeciesInfo> = emptyList()
    fun allItems(): List<ItemInfo> = emptyList()
    /** Rectángulo de la sección del mapa de región donde está ese mapa; null si no tiene (interiores, bases…). */
    fun regionBox(mapGroup: Int, mapNum: Int): RegionBox? = null
    fun sectionBox(section: String): RegionBox? = null
    fun metLocationName(id: Int): String? = null
    fun routes(): List<HoennRoute> = emptyList()
}

data class HoennRoute(val number: Int, val metLocation: Int, val name: String)

/** En teselas de 8 px de la rejilla del mapa de región (28×15). */
data class RegionBox(val x: Int, val y: Int, val w: Int, val h: Int)

data class SpeciesInfo(val internalId: Int, val nationalId: Int, val nameEs: String, val nameEn: String, val types: List<String>, val growthRate: GrowthRate, val abilityIds: List<Int>, val eggCycles: Int = 20, val base: Stats? = null)
data class ItemInfo(val gen3Id: Int, val nameEs: String, val nameEn: String, val sprite: String, val pocket: String = "items")
data class MoveInfo(val id: Int, val nameEs: String, val nameEn: String, val pp: Int = 0,
    val power: Int = 0, val accuracy: Int = 0, val type: String = "", val desc: String = "")
data class AbilityInfo(val id: Int, val nameEs: String, val nameEn: String, val desc: String = "")
