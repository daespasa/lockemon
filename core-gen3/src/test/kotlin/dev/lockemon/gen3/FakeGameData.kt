package dev.lockemon.gen3

/** GameData mínimo para tests: solo conoce lo que se le pasa. */
class FakeGameData(
    private val species: Map<Int, SpeciesInfo> = emptyMap(),
    private val items: Map<Int, ItemInfo> = emptyMap(),
    private val moves: Map<Int, MoveInfo> = emptyMap(),
    private val abilities: Map<Int, AbilityInfo> = emptyMap(),
    private val learnsets: Map<Int, List<Pair<Int, Int>>> = emptyMap(),
) : GameData {
    override fun species(internalId: Int) = species[internalId]
    override fun item(gen3Id: Int) = items[gen3Id]
    override fun move(id: Int) = moves[id]
    override fun ability(id: Int) = abilities[id]
    override fun locationName(mapGroup: Int, mapNum: Int): String? = null
    override fun learnset(internalId: Int) = learnsets[internalId].orEmpty()
}
