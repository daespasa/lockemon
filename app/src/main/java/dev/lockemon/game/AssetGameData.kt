package dev.lockemon.game

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import dev.lockemon.gen3.*
import dev.lockemon.nds.Gen4Game
import dev.lockemon.nds.Gen5Game
import dev.lockemon.nds.NdsGame
import java.io.File

/** Construir en Dispatchers.IO. El Diario consulta después estos índices en memoria. */
class AssetGameData(context: Context, private val ndsGame: NdsGame? = null) : GameData {
    private val species = mutableMapOf<Int, SpeciesInfo>()
    private val items = mutableMapOf<Int, ItemInfo>()
    private val moves = mutableMapOf<Int, MoveInfo>()
    private val abilities = mutableMapOf<Int, AbilityInfo>()
    private val locations = mutableMapOf<Pair<Int, Int>, String>()
    private val mapSections = mutableMapOf<Pair<Int, Int>, String>()
    private val sections = mutableMapOf<String, RegionBox>()
    private val metLocations = mutableMapOf<Int, String>()
    private val routes = mutableListOf<HoennRoute>()
    private val learnsets = mutableMapOf<Int, MutableList<Pair<Int, Int>>>()

    init {
        val name = when (ndsGame) {
            is Gen4Game -> "gen4"
            is Gen5Game -> "gen5"
            null -> "emerald"
        }
        val copy = File.createTempFile("$name-", ".db", context.cacheDir)
        try {
            context.assets.open("gamedata/$name.db").use { input -> copy.outputStream().use { input.copyTo(it) } }
            SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                fun rows(sql: String, read: Cursor.() -> Unit) {
                    db.rawQuery(sql, null).use { while (it.moveToNext()) it.read() }
                }
                rows("SELECT internal_id,national_id,name_es,name_en,type1,type2,growth_rate,ability1,ability2,egg_cycles,hp,atk,def,spe,spa,spd FROM species") {
                    species[getInt(0)] = SpeciesInfo(getInt(0), getInt(1), getString(2), getString(3),
                        listOfNotNull(getString(4), getString(5)), GrowthRate.valueOf(getString(6)),
                        listOf(getInt(7), getInt(8)).filter { it > 0 }, getInt(9),
                        Stats(getInt(10), getInt(11), getInt(12), getInt(13), getInt(14), getInt(15)).takeIf { it.hp > 0 })
                }
                rows("SELECT gen3_id,name_es,name_en,sprite,pocket FROM items") {
                    items[getInt(0)] = ItemInfo(getInt(0), getString(1), getString(2), getString(3).orEmpty(), getString(4))
                }
                rows("SELECT id,name_es,name_en,pp,power,accuracy,type,desc_es FROM moves") {
                    moves[getInt(0)] = MoveInfo(getInt(0), getString(1), getString(2), getInt(3), getInt(4), getInt(5),
                        getString(6).orEmpty(), getString(7).orEmpty())
                }
                rows("SELECT species,level,move FROM learnsets ORDER BY rowid") {
                    learnsets.getOrPut(getInt(0)) { mutableListOf() } += getInt(1) to getInt(2)
                }
                rows("SELECT id,name_es,name_en,desc_es FROM abilities") {
                    abilities[getInt(0)] = AbilityInfo(getInt(0), getString(1), getString(2), getString(3).orEmpty())
                }
                rows("SELECT map_group,map_num,name_es,section FROM locations") {
                    locations[getInt(0) to getInt(1)] = getString(2)
                    getString(3)?.let { mapSections[getInt(0) to getInt(1)] = it }
                }
                rows("SELECT id,x,y,w,h FROM region_sections") {
                    sections[getString(0)] = RegionBox(getInt(1), getInt(2), getInt(3), getInt(4))
                }
                rows("SELECT id,name_es,route FROM met_locations ORDER BY route") {
                    metLocations[getInt(0)] = getString(1)
                    if (!isNull(2)) routes += HoennRoute(getInt(2), getInt(0), getString(1))
                }
            }
        } finally {
            SQLiteDatabase.deleteDatabase(copy)
        }
    }

    override fun species(internalId: Int) = species[internalId]
    override fun item(gen3Id: Int) = items[gen3Id]
    override fun move(id: Int) = moves[id]
    override fun ability(id: Int) = abilities[id]
    override fun locationName(mapGroup: Int, mapNum: Int) = locations[(when (ndsGame) {
        is Gen4Game -> ndsGame.ordinal
        is Gen5Game -> ndsGame.ordinal
        null -> mapGroup
    }) to mapNum]
    override fun regionBox(mapGroup: Int, mapNum: Int) = mapSections[mapGroup to mapNum]?.let(sections::get)
    override fun sectionBox(section: String) = sections[section]
    override fun metLocationName(id: Int) = if (ndsGame != null) metLocations[id] else when (id) {
        0xfd -> "Huevo especial"
        0xfe -> "Intercambio"
        0xff -> "Encuentro fatídico"
        else -> metLocations[id]
    }
    override fun routes(): List<HoennRoute> = when (ndsGame) {
        Gen4Game.DP, Gen4Game.PT -> routes.filter { it.number >= 201 }
        Gen4Game.HGSS -> routes.filter { it.number < 201 }
        Gen5Game.BW -> routes.filter { it.number <= 18 }
        Gen5Game.B2W2 -> routes.filter { it.number != 10 }
        null -> routes
    }
    override fun learnset(internalId: Int): List<Pair<Int, Int>> = learnsets[internalId].orEmpty()
    override fun allSpecies(): List<SpeciesInfo> = species.values.toList()
    override fun allItems(): List<ItemInfo> = items.values.toList()
}
