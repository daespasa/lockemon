package dev.lockemon.data

import androidx.room.Room
import dev.lockemon.game.platinumSram
import dev.lockemon.game.sram
import dev.lockemon.gen3.*
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.nds.NdsSaveEditor
import dev.lockemon.nds.NdsSaveFile
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class SnapshotUploaderTest {
    private lateinit var db: LocalDb
    private lateinit var pb: PocketBaseClient
    private lateinit var uploader: SnapshotUploader
    private val payloads = mutableListOf<ByteArray>()
    private var beforeResponse: suspend () -> Unit = {}
    private var online = true
    private var status = HttpStatusCode.OK
    private val memberId = "testmemberid"

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LocalDb::class.java).build()
        pb = PocketBaseClient("https://lockemon.test", MockEngine { request ->
            if (!online) throw IOException("Sin conexión")
            assertEquals("/api/collections/snapshots/records", request.url.encodedPath)
            payloads += request.body.toByteArray()
            beforeResponse()
            respond("{}", status)
        }).apply { session = Session("test", "user") }
        uploader = SnapshotUploader(pb, db, memberId, { GrowthRate.MEDIUM_FAST }, {})
    }

    @After
    fun close() {
        db.close()
        pb.close()
    }

    private fun started(index: Int): ByteArray {
        val save = requireNotNull(SaveFile.parse(sram(index - 1)))
        val stats = Stats(20, 10, 10, 10, 10, 10)
        val mon = Pokemon(1L, 2L, "Luz", "Sol", 25, 0, 1000L, 50, listOf(1, 0, 0, 0),
            listOf(20, 0, 0, 0), stats, stats, false, 0, 0, 10, 20, 20, stats)
        val block = save.block1.copyOf()
        block[0x234] = 1
        PokemonCodec.encode(mon, true).copyInto(block, 0x238)
        return save.withBlocks(block1 = block)
    }

    private fun summary(upload: ByteArray): JsonObject {
        val body = upload.toString(Charsets.ISO_8859_1)
        val json = body.substringAfter("name=summary").substringAfter("\r\n\r\n").substringBefore("\r\n--")
        return Json.parseToJsonElement(json).jsonObject
    }

    @Test
    fun uploadsSummaryAndSav() = runBlocking {
        val bytes = started(4)
        uploader.offer(bytes)
        val body = payloads.single()
        assertEquals(4, summary(body).getValue("saveIndex").jsonPrimitive.int)
        assertTrue(body.toString(Charsets.ISO_8859_1).contains(bytes.toString(Charsets.ISO_8859_1)))
        assertNull(db.pendingSnapshots().get(pb.endpoint, "user", memberId))
    }

    @Test
    fun unstartedNdsSaveDoesNotQueueOrUpload() = runBlocking {
        var scheduled = false
        val nds = SnapshotUploader(pb, db, memberId, { GrowthRate.MEDIUM_FAST },
            { scheduled = true }, edition = Gen4Edition.PLATINUM)

        nds.offer(platinumSram())

        assertFalse(scheduled)
        assertTrue(payloads.isEmpty())
        assertNull(db.pendingSnapshots().get(pb.endpoint, "user", memberId))
    }

    @Test
    fun ndsUploadsReadableBoxesAndBag() = runBlocking {
        val edition = Gen4Edition.PLATINUM
        val save = requireNotNull(NdsSaveFile.parse(platinumSram(), edition.game))
        val sram = NdsSaveEditor.apply(save, listOf(SaveEdit.GivePokemon(387, 5), SaveEdit.GiveItem(17, 2)), edition).sram
        val nds = SnapshotUploader(pb, db, memberId, { GrowthRate.MEDIUM_FAST }, {}, edition = edition)

        nds.offer(sram)

        val decoded = Json.decodeFromJsonElement(SaveSummary.serializer(), summary(payloads.single()))
        assertNull(decoded.version)
        assertEquals(18, decoded.boxes.size)
        assertEquals(387, decoded.boxes.first().first()?.species)
        assertEquals(listOf(BagSlot(17, 2)), decoded.bag["medicine"])
    }

    @Test
    fun offlineQueueKeepsOnlyNewest() = runBlocking {
        online = false
        uploader.offer(started(4))
        uploader.offer(started(5))
        uploader.offer(started(3))
        online = true
        uploader.flush()
        assertEquals(5, summary(payloads.single()).getValue("saveIndex").jsonPrimitive.int)
    }

    @Test
    fun newerSaveSurvivesEarlierAcknowledgement() = runBlocking {
        val inFlight = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        beforeResponse = { inFlight.complete(Unit); finish.await() }
        val first = launch { uploader.offer(started(2)) }
        withTimeout(10_000) { inFlight.await() }
        uploader.enqueue(started(3))
        finish.complete(Unit)
        first.join()
        assertEquals(3L, db.pendingSnapshots().get(pb.endpoint, "user", memberId)?.saveIndex)
    }

    @Test
    fun failedUploadKeepsPending() = runBlocking {
        status = HttpStatusCode.ServiceUnavailable
        uploader.offer(started(2))
        assertEquals(2L, db.pendingSnapshots().get(pb.endpoint, "user", memberId)?.saveIndex)
    }

    @Test
    fun conflictDiscardsObsoleteAndUnstartedSaveIsSilent() = runBlocking {
        uploader.offer(sram(1))
        assertTrue(payloads.isEmpty())
        status = HttpStatusCode.Conflict
        uploader.offer(started(2))
        assertEquals(1, payloads.size)
        assertNull(db.pendingSnapshots().get(pb.endpoint, "user", memberId))
        // El 409 no se traga en silencio: queda un aviso para la UI hasta que se muestra.
        assertTrue(db.pendingSnapshots().hasConflict(pb.endpoint, "user", memberId).first())
        db.pendingSnapshots().clearConflict(pb.endpoint, "user", memberId)
        assertEquals(false, db.pendingSnapshots().hasConflict(pb.endpoint, "user", memberId).first())
    }

    @Test
    fun successfulUploadClearsPriorConflict() = runBlocking {
        val queue = db.pendingSnapshots()
        status = HttpStatusCode.Conflict
        uploader.offer(started(2))
        assertTrue(queue.hasConflict(pb.endpoint, "user", memberId).first())

        status = HttpStatusCode.OK
        uploader.offer(started(3))

        assertEquals(2, payloads.size)
        assertFalse(queue.hasConflict(pb.endpoint, "user", memberId).first())
    }
}
