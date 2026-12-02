package dev.lockemon.game

import android.util.AtomicFile
import dev.lockemon.data.PendingEdit
import dev.lockemon.gen3.*
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private object ItemsOnly : GameData {
    override fun species(internalId: Int): SpeciesInfo? = null
    override fun item(gen3Id: Int) = if (gen3Id == 13) ItemInfo(13, "Poción", "Potion", "", "items") else null
    override fun move(id: Int): MoveInfo? = null
    override fun ability(id: Int): AbilityInfo? = null
    override fun locationName(mapGroup: Int, mapNum: Int): String? = null
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ApplyPendingTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sav(bytes: ByteArray?): AtomicFile {
        val file = File(tmp.root, "1.sav")
        if (bytes != null) file.writeBytes(bytes)
        return AtomicFile(file)
    }

    @Test
    fun appliesAndWritesOnce() = runBlocking {
        val file = sav(sram(1))
        var writes = 0
        val results = applyPending(file, listOf(PendingEdit("e1", SaveEdit.GiveItem(13, 2))), ItemsOnly) { writes++; it.let { b -> file.baseFile.writeBytes(b) } }
        assertEquals(listOf("e1" to EditResult.Applied), results)
        assertEquals(1, writes)
        val bag = SaveReader.read(file.readFully(), GameVersion.EMERALD_ES) { GrowthRate.MEDIUM_FAST }!!.bag["items"]!!
        assertEquals(BagSlot(13, 2), bag[0])
    }

    @Test
    fun failedEditDoesNotWrite() = runBlocking {
        var writes = 0
        val results = applyPending(sav(sram(1)), listOf(PendingEdit("e1", SaveEdit.RemoveItem(13, 1))), ItemsOnly) { writes++ }
        assertEquals(listOf<Pair<String, EditResult>>("e1" to EditResult.Failed("not_enough")), results)
        assertEquals(0, writes)
    }

    @Test
    fun missingOrUnreadableSaveLeavesEditsPending() = runBlocking {
        var writes = 0
        val edits = listOf(PendingEdit("e1", SaveEdit.GiveItem(13, 1)))
        assertEquals(emptyList<Pair<String, EditResult>>(), applyPending(sav(null), edits, ItemsOnly) { writes++ })
        assertEquals(emptyList<Pair<String, EditResult>>(), applyPending(sav(ByteArray(0x20000) { 0xFF.toByte() }), edits, ItemsOnly) { writes++ })
        assertEquals(0, writes)
    }

    @Test
    fun networkFailureDoesNotStopTheGame() = runBlocking {
        var after = false
        preparingSave { throw IOException("sin red") }
        after = true
        assertEquals(true, after)
        assertThrows(CancellationException::class.java) { runBlocking { preparingSave { throw CancellationException() } } }
        Unit
    }

    @Test
    fun ackFailureDoesNotApplyTwice() = runBlocking {
        val file = sav(sram(1))
        val edit = PendingEdit("e1", SaveEdit.GiveItem(13, 2))
        var acked = mutableListOf<String>()
        var failAck = true
        val ack: suspend (String, EditResult) -> Unit = { id, _ -> if (failAck) throw IOException("sin red") else acked += id }
        preparingSave { syncPending(file, { listOf(edit) }, ack, ItemsOnly) { writeSave(file, it) } }
        failAck = false
        syncPending(file, { listOf(edit) }, ack, ItemsOnly) { writeSave(file, it) }
        val bag = SaveReader.read(file.readFully(), GameVersion.EMERALD_ES) { GrowthRate.MEDIUM_FAST }!!.bag["items"]!!
        assertEquals(BagSlot(13, 2), bag[0])
        assertEquals(listOf("e1"), acked)
    }
}
