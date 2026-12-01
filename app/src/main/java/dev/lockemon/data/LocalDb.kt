package dev.lockemon.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex

@Entity(tableName = "room_cache", primaryKeys = ["endpoint", "userId", "roomId"])
data class CachedRoom(val endpoint: String, val userId: String, val roomId: String, val stateJson: String)

@Dao
interface RoomCacheDao {
    @Query("SELECT * FROM room_cache WHERE endpoint = :endpoint AND userId = :userId AND roomId = :roomId")
    suspend fun get(endpoint: String, userId: String, roomId: String): CachedRoom?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(room: CachedRoom)

    @Query("DELETE FROM room_cache WHERE endpoint = :endpoint AND userId = :userId AND roomId = :roomId")
    suspend fun remove(endpoint: String, userId: String, roomId: String)
}

@Database(entities = [CachedRoom::class, PendingSnapshot::class, UploadConflict::class], version = 3, exportSchema = false)
abstract class LocalDb : RoomDatabase() {
    private val refreshLocks = ConcurrentHashMap<Triple<String, String, String>, Mutex>()

    internal fun refreshLock(endpoint: String, userId: String, roomId: String): Mutex =
        refreshLocks.computeIfAbsent(Triple(endpoint, userId, roomId)) { Mutex() }

    internal fun uploadLock(endpoint: String, userId: String, memberId: String): Mutex =
        refreshLocks.computeIfAbsent(Triple(endpoint, userId, "upload/$memberId")) { Mutex() }

    companion object {
        @Volatile private var instance: LocalDb? = null

        fun open(context: Context): LocalDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LocalDb::class.java, "lockemon.db")
                .addMigrations(object : Migration(1, 2) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("""CREATE TABLE pending_snapshots (
                            endpoint TEXT NOT NULL, userId TEXT NOT NULL, memberId TEXT NOT NULL,
                            saveIndex INTEGER NOT NULL, summary TEXT NOT NULL, sram BLOB NOT NULL,
                            PRIMARY KEY(endpoint, userId, memberId))""")
                    }
                }, object : Migration(2, 3) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL("""CREATE TABLE upload_conflicts (
                            endpoint TEXT NOT NULL, userId TEXT NOT NULL, memberId TEXT NOT NULL,
                            PRIMARY KEY(endpoint, userId, memberId))""")
                    }
                }).build().also { instance = it }
        }
    }

    abstract fun pendingSnapshots(): PendingSnapshotDao
    abstract fun roomCache(): RoomCacheDao
}
