package dev.lockemon.game

import dev.lockemon.gen3.SaveFile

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
