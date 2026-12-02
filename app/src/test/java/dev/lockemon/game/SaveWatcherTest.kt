package dev.lockemon.game

import dev.lockemon.gen3.SaveFile

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaveWatcherTest {
    @Test
    fun watcherWaitsForStableSram() = runBlocking {
        var current = sram(1)
        val watcher = SaveWatcher(read = { current.copyOf() })
        assertNull(watcher.sample())
        current = sram(2)
        assertNull(watcher.sample())
        assertArrayEquals(current, watcher.sample())
    }

    @Test
    fun watcherIgnoresUnparseableSram() = runBlocking {
        // Nombre heredado: la SRAM ilegible no se sube, pero sí se guarda en local.
        val bytes = ByteArray(SaveFile.SRAM_SIZE + 16) { 0xff.toByte() }
        val watcher = SaveWatcher(read = { bytes })
        assertNull(watcher.sample())
        val stable = watcher.sample()
        assertArrayEquals(bytes, stable)
        val written = mutableListOf<ByteArray>()
        val uploaded = mutableListOf<ByteArray>()
        persistSram(stable!!, { written += it }, { uploaded += it })
        assertEquals(listOf(bytes), written)
        assertEquals(emptyList<ByteArray>(), uploaded)
        assertNull(watcher.sample())
    }

    private val bad get() = ByteArray(SaveFile.SRAM_SIZE) { 0xff.toByte() }

    @Test
    fun unreadableSramKeepsReadableSaveAsPrev() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val sav = File(dir, "1.sav")
        val original = sram(1)
        sav.writeBytes(original)
        keepReadableBackup(sav, original, bad)
        assertArrayEquals(original, File(dir, "1.sav.prev").readBytes())
        assertArrayEquals(original, sav.readBytes())
        dir.deleteRecursively()
    }

    @Test
    fun secondUnreadableWriteKeepsFirstPrev() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val sav = File(dir, "1.sav")
        val original = sram(1)
        keepReadableBackup(sav, original, bad)
        keepReadableBackup(sav, bad, bad)
        assertArrayEquals(original, File(dir, "1.sav.prev").readBytes())
        dir.deleteRecursively()
    }

    @Test
    fun olderPrevIsReplacedByNewerReadableSave() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val sav = File(dir, "1.sav")
        keepReadableBackup(sav, sram(1), bad)
        keepReadableBackup(sav, sram(2), bad)
        assertArrayEquals(sram(2), File(dir, "1.sav.prev").readBytes())
        dir.deleteRecursively()
    }

    @Test
    fun readableSramDoesNotTouchSave() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val sav = File(dir, "1.sav")
        keepReadableBackup(sav, sram(1), sram(2))
        assertEquals(false, File(dir, "1.sav.prev").exists())
        dir.deleteRecursively()
    }

    @Test
    fun parseableSramIsWrittenAndUploaded() = runBlocking {
        val bytes = sram(1)
        val written = mutableListOf<ByteArray>()
        val uploaded = mutableListOf<ByteArray>()
        persistSram(bytes, { written += it }, { uploaded += it })
        assertEquals(listOf(bytes), written)
        assertEquals(listOf(bytes), uploaded)
    }

    @Test
    fun watcherSkipsUnchanged() = runBlocking {
        var bytes = sram(1)
        val watcher = SaveWatcher(read = { bytes.copyOf() })
        assertNull(watcher.sample())
        assertArrayEquals(bytes, watcher.sample())
        assertNull(watcher.sample())
        bytes = sram(2)
        assertNull(watcher.sample())
        assertArrayEquals(bytes, watcher.sample())
        assertNull(watcher.sample())
    }

    @Test
    fun seededWatcherDoesNotReemitInitialSram() = runBlocking {
        var bytes = sram(1)
        val watcher = SaveWatcher(read = { bytes.copyOf() }, seed = bytes.copyOf())
        assertNull(watcher.sample())
        assertNull(watcher.sample())
        bytes = sram(2)
        assertNull(watcher.sample())
        assertArrayEquals(bytes, watcher.sample())
    }
}
