package dev.lockemon.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.GrowthRate
import dev.lockemon.gen3.SaveReader
import dev.lockemon.gen3.SaveSummary
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.gen3.BagSlot
import dev.lockemon.gen3.Pokemon
import dev.lockemon.gen3.Stats
import dev.lockemon.nds.NdsSummary
import dev.lockemon.nds.NdsPokemon
import dev.lockemon.nds.NdsSaveFile
import dev.lockemon.nds.NdsSaveReader
import io.ktor.client.engine.okhttp.OkHttp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

@Entity(tableName = "pending_snapshots", primaryKeys = ["endpoint", "userId", "memberId"])
class PendingSnapshot(
    val endpoint: String, val userId: String, val memberId: String,
    val saveIndex: Long, val summary: String, val sram: ByteArray,
)

/** 409: el servidor tiene una partida igual o más reciente para este miembro. */
@Entity(tableName = "upload_conflicts", primaryKeys = ["endpoint", "userId", "memberId"])
class UploadConflict(val endpoint: String, val userId: String, val memberId: String)

const val UPLOAD_CONFLICT_MESSAGE =
    "La nube tiene un guardado igual o más reciente. Puedes restaurarlo o pedir al admin que reinicie la base de guardado."

@Dao
interface PendingSnapshotDao {
    @Query("SELECT * FROM pending_snapshots WHERE endpoint = :endpoint AND userId = :userId AND memberId = :memberId")
    suspend fun get(endpoint: String, userId: String, memberId: String): PendingSnapshot?

    @Query("SELECT memberId FROM pending_snapshots WHERE endpoint = :endpoint AND userId = :userId")
    suspend fun members(endpoint: String, userId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(snapshot: PendingSnapshot)

    @Query("""DELETE FROM pending_snapshots WHERE endpoint = :endpoint AND userId = :userId
        AND memberId = :memberId AND saveIndex = :saveIndex""")
    suspend fun acknowledge(endpoint: String, userId: String, memberId: String, saveIndex: Long)

    @Query("DELETE FROM pending_snapshots WHERE endpoint = :endpoint AND userId = :userId AND memberId = :memberId")
    suspend fun discard(endpoint: String, userId: String, memberId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markConflict(conflict: UploadConflict)

    @Query("SELECT EXISTS(SELECT 1 FROM upload_conflicts WHERE endpoint = :endpoint AND userId = :userId AND memberId = :memberId)")
    fun hasConflict(endpoint: String, userId: String, memberId: String): Flow<Boolean>

    @Query("DELETE FROM upload_conflicts WHERE endpoint = :endpoint AND userId = :userId AND memberId = :memberId")
    suspend fun clearConflict(endpoint: String, userId: String, memberId: String)
}

class SnapshotUploader internal constructor(
    private val pb: PocketBaseClient,
    private val db: LocalDb,
    private val memberId: String,
    private val growth: (Int) -> GrowthRate,
    private val schedule: suspend () -> Unit,
    private val version: GameVersion = GameVersion.EMERALD_ES,
    private val edition: Gen4Edition? = null,
) {
    private val userId = requireNotNull(pb.session).userId

    companion object {
        fun forMember(context: Context, pb: PocketBaseClient, db: LocalDb, memberId: String, version: GameVersion, edition: Gen4Edition? = null, growth: (Int) -> GrowthRate): SnapshotUploader {
            val userId = requireNotNull(pb.session).userId
            val app = context.applicationContext
            return SnapshotUploader(pb, db, memberId, growth, {
                SnapshotWorker.enqueue(app, pb.endpoint, userId, memberId)
            }, version, edition)
        }

        suspend fun resume(context: Context, pb: PocketBaseClient, db: LocalDb) {
            val userId = pb.session?.userId ?: return
            for (memberId in db.pendingSnapshots().members(pb.endpoint, userId)) {
                SnapshotWorker.enqueue(context, pb.endpoint, userId, memberId)
            }
        }
    }

    /** El emulador espera el guardado local y la programación persistente, sin esperar a la red. */
    suspend fun enqueue(sram: ByteArray) {
        persist(sram)
    }

    private suspend fun persist(sram: ByteArray): Boolean {
        if (pb.session?.userId != userId) return false
        val row = withContext(Dispatchers.Default) {
            val progress = if (edition == null) {
                val summary = SaveReader.read(sram, version, growth) ?: return@withContext null
                if (summary.party.isEmpty() && summary.boxes.all { box -> box.all { it == null } }) return@withContext null
                summary.saveIndex to Json.encodeToString(SaveSummary.serializer(), summary)
            } else {
                val save = NdsSaveFile.parse(sram, edition.game) ?: return@withContext null
                val summary = NdsSaveReader.read(save)
                if (summary.party.isEmpty() && summary.boxes.all { box -> box.all { it == null } }) return@withContext null
                summary.saveIndex to Json.encodeToString(SaveSummary.serializer(), summary.asSaveSummary())
            }
            PendingSnapshot(pb.endpoint, userId, memberId, progress.first, progress.second, sram)
        } ?: return false
        val queue = db.pendingSnapshots()
        db.withTransaction {
            val previous = queue.get(pb.endpoint, userId, memberId)
            // El contador de SRAM es un entero sin signo de 32 bits con vuelta a cero.
            if (previous == null || ((row.saveIndex - previous.saveIndex) and 0xffffffffL) in 1..0x7fffffffL) {
                queue.put(row)
            }
        }
        schedule()
        return true
    }

    suspend fun offer(sram: ByteArray) {
        if (!persist(sram)) return
        try {
            flush()
        } catch (e: IOException) {
            if (!e.isRetryablePocketBaseFailure()) throw e
            // El trabajo persistido reintentará con red disponible.
        }
    }

    suspend fun flush() {
        flushPending(pb, db, userId, memberId)
    }
}

private suspend fun flushPending(pb: PocketBaseClient, db: LocalDb, userId: String, memberId: String) =
    db.uploadLock(pb.endpoint, userId, memberId).withLock {
        if (pb.session?.userId != userId) return@withLock
        val queue = db.pendingSnapshots()
        val pending = queue.get(pb.endpoint, userId, memberId) ?: return@withLock
        val accepted = try {
            pb.create("snapshots", buildJsonObject {
                put("member", memberId)
                put("summary", Json.parseToJsonElement(pending.summary))
            }, "sav" to pending.sram)
            true
        } catch (e: PocketBaseException) {
            if (e.status != 409) throw e
            false
        }
        db.withTransaction {
            if (accepted) queue.clearConflict(pb.endpoint, userId, memberId)
            else queue.markConflict(UploadConflict(pb.endpoint, userId, memberId))
            // Otro guardado puede haber reemplazado la fila mientras se subía esta copia.
            queue.acknowledge(pb.endpoint, userId, memberId, pending.saveIndex)
        }
    }

class SnapshotWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    companion object {
        internal suspend fun enqueue(context: Context, endpoint: String, userId: String, memberId: String) {
            val work = OneTimeWorkRequestBuilder<SnapshotWorker>()
                .setInputData(workDataOf("endpoint" to endpoint, "user" to userId, "member" to memberId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("snapshot/$endpoint/$userId/$memberId", ExistingWorkPolicy.REPLACE, work).await()
        }
    }

    override suspend fun doWork(): Result {
        val endpoint = inputData.getString("endpoint") ?: return Result.failure()
        val userId = inputData.getString("user") ?: return Result.failure()
        val memberId = inputData.getString("member") ?: return Result.failure()
        PocketBaseClient(endpoint, OkHttp.create()).use { pb ->
            try {
                // Sin sesión (o caducada, o de otro usuario) la cola espera: reintentar, no fallar.
                if (AuthRepository(pb, applicationContext).restore()?.userId != userId) return Result.retry()
                flushPending(pb, LocalDb.open(applicationContext), userId, memberId)
                return Result.success()
            } catch (e: IOException) {
                val expired = e is PocketBaseException && e.status == 401
                return if (expired || e.isRetryablePocketBaseFailure()) Result.retry() else Result.failure()
            }
        }
    }
}

private fun NdsSummary.asSaveSummary(): SaveSummary = SaveSummary(
    version = null, trainerName = trainerName, trainerId = trainerId, secretId = secretId,
    playSeconds = playSeconds.toLong(), money = money.toLong(), badges = badges, pokedexOwned = 0,
    mapGroup = 0, mapNum = location, party = party.filterNotNull().map { it.asPokemon() },
    boxes = boxes.map { box -> box.map { it?.asPokemon() } }, boxNames = boxNames, undecodable = undecodable,
    bag = bag.entries.associate { (pocket, items) ->
        pocket.name.lowercase() to items.map { BagSlot(it.id, it.count) }
    },
    saveIndex = saveIndex, daycare = daycare.filterNotNull().map { it.asPokemon() }, hallOfFame = hallOfFame,
)

private fun NdsPokemon.asPokemon(): Pokemon = Pokemon(
    pid, trainerId.toLong() or (secretId.toLong() shl 16), nickname, trainerName,
    species, heldItem, experience, friendship, moves, pp, evs.asStats(), ivs.asStats(),
    isEgg, 0, metLocation, level, currentHp, stats?.hp, stats,
    ppBonuses = ppBonuses, metLevel = metLevel, abilityId = ability,
)

private fun List<Int>.asStats() = Stats(this[0], this[1], this[2], this[3], this[4], this[5])
