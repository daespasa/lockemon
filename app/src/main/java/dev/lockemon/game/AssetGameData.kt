package dev.lockemon.game

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import dev.lockemon.gen3.*
import java.io.File

/** Construir en Dispatchers.IO. El Diario consulta después estos índices en memoria. */
class AssetGameData(context: Context) : GameData {
    private val species = mutableMapOf<Int, SpeciesInfo>()
    private val items = mutableMapOf<Int, ItemInfo>()
    private val moves = mutableMapOf<Int, MoveInfo>()
    private val abilities = mutableMapOf<Int, AbilityInfo>()
    private val locations = mutableMapOf<Pair<Int, Int>, String>()

    init {
        val copy = File.createTempFile("emerald-", ".db", context.cacheDir)
        try {
            context.assets.open("gamedata/emerald.db").use { input -> copy.outputStream().use { input.copyTo(it) } }
            SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                fun rows(sql: String, read: Cursor.() -> Unit) {
                    db.rawQuery(sql, null).use { while (it.moveToNext()) it.read() }
                }
                rows("SELECT internal_id,national_id,name_es,name_en,type1,type2,growth_rate,ability1,ability2 FROM species") {
                    species[getInt(0)] = SpeciesInfo(getInt(0), getInt(1), getString(2), getString(3),
                        listOfNotNull(getString(4), getString(5)), GrowthRate.valueOf(getString(6)),
                        listOf(getInt(7), getInt(8)).filter { it > 0 })
                }
                rows("SELECT gen3_id,name_es,name_en,sprite FROM items") {
                    items[getInt(0)] = ItemInfo(getInt(0), getString(1), getString(2), getString(3).orEmpty())
                }
                rows("SELECT id,name_es,name_en FROM moves") {
                    moves[getInt(0)] = MoveInfo(getInt(0), getString(1), getString(2))
                }
                rows("SELECT id,name_es,name_en FROM abilities") {
                    abilities[getInt(0)] = AbilityInfo(getInt(0), getString(1), getString(2))
                }
                rows("SELECT map_group,map_num,name_es FROM locations") {
                    locations[getInt(0) to getInt(1)] = getString(2)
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
    override fun locationName(mapGroup: Int, mapNum: Int) = locations[mapGroup to mapNum]
}
