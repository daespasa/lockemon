package dev.lockemon.game

import dev.lockemon.gen3.SaveFile

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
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
        val bytes = ByteArray(SaveFile.SRAM_SIZE) { 0xff.toByte() }
        val watcher = SaveWatcher(read = { bytes })
        repeat(3) { assertNull(watcher.sample()) }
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
