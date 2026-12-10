package dev.lockemon.game

import android.util.AtomicFile
import dev.lockemon.data.CloudSave
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class SaveRestoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun restoresReadableSramAndKeepsLocalVersion() {
        val file = folder.newFile("game.sav")
        val local = sram(1)
        val cloud = sram(2)
        file.writeBytes(local)

        restoreCloudSave(AtomicFile(file), CloudSave(2, cloud))

        assertArrayEquals(cloud, file.readBytes())
        assertArrayEquals(local, folder.root.resolve("game.sav.prev").readBytes())
    }

    @Test
    fun rejectsCorruptSramOrMismatchedIndexWithoutTouchingLocalSave() {
        val file = folder.newFile("game.sav")
        val local = sram(1)
        file.writeBytes(local)
        for (invalid in listOf(CloudSave(2, ByteArray(local.size)), CloudSave(3, sram(2)))) {
            assertThrows(IllegalArgumentException::class.java) { restoreCloudSave(AtomicFile(file), invalid) }
            assertArrayEquals(local, file.readBytes())
        }
    }
}
