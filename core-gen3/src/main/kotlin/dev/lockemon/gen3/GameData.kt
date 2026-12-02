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
}

data class SpeciesInfo(val internalId: Int, val nationalId: Int, val nameEs: String, val nameEn: String, val types: List<String>, val growthRate: GrowthRate, val abilityIds: List<Int>, val eggCycles: Int = 20)
data class ItemInfo(val gen3Id: Int, val nameEs: String, val nameEn: String, val sprite: String, val pocket: String = "items")
data class MoveInfo(val id: Int, val nameEs: String, val nameEn: String, val pp: Int = 0)
data class AbilityInfo(val id: Int, val nameEs: String, val nameEn: String)
