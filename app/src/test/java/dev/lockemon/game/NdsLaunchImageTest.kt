package dev.lockemon.game

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlinx.coroutines.*
import kotlin.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NdsLaunchImageTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun padsCompactOutputWithoutChangingTheSource() = runBlocking {
        val bytes = ByteArray(131073) { (it + 1).toByte() }
        val rom = folder.newFile("random.nds").apply { writeBytes(bytes) }
        val cache = folder.newFolder()
        NdsLaunchImage(rom).use {
            val boot = it.prepare(cache, Long.MAX_VALUE)
            assertEquals(cache, boot.parentFile)
            assertContentEquals(bytes.copyOf(262144), boot.readBytes())
        }
        assertContentEquals(bytes, rom.readBytes())
        assertTrue(cache.listFiles()!!.isEmpty())
    }

    @Test fun checksPeakBeforeLoadingLargeOrCompactImages() = runBlocking {
        val rom = folder.newFile("negra.nds")
        RandomAccessFile(rom, "rw").use { f ->
            for (length in listOf(288431164L, 536870912L)) {
                f.setLength(length)
                NdsLaunchImage(rom).use {
                    assertFailsWith<NdsMemoryLimit> { it.prepare(folder.root, 1400L * 1024 * 1024) }
                }
            }
            NdsLaunchImage(rom).use { assertEquals(rom, it.prepare(folder.root, 2L shl 30)) }
            for (length in listOf(536870913L, 0L)) {
                f.setLength(length)
                NdsLaunchImage(rom).use { assertFailsWith<IOException> { it.prepare(folder.root, Long.MAX_VALUE) } }
            }
        }
        assertTrue(rom.exists())
    }

    @Test fun removesOrphanImagesWithoutAffectingConcurrentLaunches() = runBlocking {
        val rom = folder.newFile("compact.nds").apply { writeBytes(ByteArray(32769)) }
        val cache = folder.newFolder()
        NdsLaunchImage(rom).use { first ->
            val active = first.prepare(cache, Long.MAX_VALUE)
            val orphan = File(cache, "nds-boot-765.nds").apply { createNewFile() }
            NdsLaunchImage(rom).use { second ->
                val sibling = second.prepare(cache, Long.MAX_VALUE)
                assertFalse(orphan.exists())
                assertTrue(sibling.isFile && active.isFile)
            }
            assertTrue(active.isFile)
        }
        assertTrue(cache.listFiles()!!.isEmpty())
    }

    @Test fun cancellationRemovesOnlyTheTemporaryCopy() = runBlocking {
        val rom = folder.newFile("compact.nds").apply { writeBytes(ByteArray(32769)) }
        val cache = folder.newFolder()
        val sentinel = File(cache, "existing.nds").apply { createNewFile() }
        val job = launch {
            NdsLaunchImage(rom).use {
                currentCoroutineContext().cancel()
                it.prepare(cache, Long.MAX_VALUE)
            }
        }
        job.join()
        assertTrue(job.isCancelled)
        assertTrue(rom.exists())
        assertEquals(listOf(sentinel), cache.listFiles()!!.toList())
    }
}
