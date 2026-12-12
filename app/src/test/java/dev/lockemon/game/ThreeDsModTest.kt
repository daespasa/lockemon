package dev.lockemon.game

import dev.lockemon.ui.sala.RandomPreset
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.test.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThreeDsModTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun cleanupOnlyRemovesPrivateWorkspacesFromOtherProcesses() {
        val old = temp.newFolder("zx-3ds-" + java.util.UUID.randomUUID())
        File(old, "working").mkdir()
        val other = temp.newFile("unrelated.zip")
        kotlinx.coroutines.runBlocking { cleanOldMods(temp.root) }
        assertFalse(old.exists())
        assertTrue(other.exists())
    }

    @Test fun unknownFilesCannotReachTheParser() {
        assertFailsWith<IllegalArgumentException> {
            ThreeDsMod.prepare(ByteArray(64).inputStream(), temp.newFile()) {}
        }
    }

    @Test fun alpha() = verify(ThreeDsBase.ALPHA)
    @Test fun moon() = verify(ThreeDsBase.MOON)

    private fun verify(game: ThreeDsBase) {
        val path = System.getenv("LOCKEMON_TEST_" + game.name)
        assumeTrue(path != null)
        val file = File(requireNotNull(path))
        val copy = File(temp.root, "game.cia")
        assertEquals(game, file.inputStream().use { ThreeDsMod.prepare(it, copy) {} })
        fun patch(seed: Int): String {
            val folder = temp.newFolder()
            ThreeDsMod.generate(game, copy, folder, seed, RandomPreset.ROUTES)
            val zip = temp.newFile()
            ThreeDsMod.pack(game, folder, zip.outputStream())
            ZipFile(zip).use { archive ->
                assertTrue(archive.size() > 1)
                assertTrue(archive.entries().asSequence().all { it.name.startsWith(game.titleId + "/") && it.size > 0 })
                println("entries=${archive.size()} bytes=${zip.length()}")
            }
            File(temp.root, "working").deleteRecursively()
            val digest = MessageDigest.getInstance("SHA-256")
            zip.inputStream().use { input ->
                val buffer = ByteArray(131072)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            folder.deleteRecursively()
            zip.delete()
            return digest.digest().contentToString()
        }
        val first = patch(47)
        assertEquals(first, patch(47))
        assertNotEquals(first, patch(48))
    }
}
