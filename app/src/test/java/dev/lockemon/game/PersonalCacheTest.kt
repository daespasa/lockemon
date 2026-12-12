package dev.lockemon.game

import dev.lockemon.data.RoomRandomizer
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PersonalCacheTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun cleanupLeavesOtherFilesAndRecentWorkAlone() {
        val temp = folder.newFile("random-123.nds")
        val dir = folder.newFolder("zx-321")
        val piece = File(dir, "NDSFile-3").apply { createNewFile() }
        val unknown = File(dir, "other").apply { createNewFile() }
        val game = folder.newFile("a".repeat(40) + ".nds")
        val active = folder.newFile("import-45.tmp")
        for (f in listOf(dir, temp, game, piece, unknown)) f.setLastModified(1000)
        cleanOldImports(folder.root, 2000)
        assertEquals(listOf(game, active, unknown), listOf(temp, piece, game, active, unknown).filter { it.exists() })
    }

    @Test fun legacyPersonalNoOpReturnsVerifiedSourceOnReopen() = runBlocking {
        val importer = RomImporter(RuntimeEnvironment.getApplication())
        val options = RoomRandomizer(42, version = 2, seedMode = "personal", settings = "test")
        val base = folder.newFile(options.originalHash() + ".gba")
        var runs = 0
        repeat(2) {
            assertEquals(base, importer.cachedPersonal(base, options, "legacy:alice") { runs++; base })
        }
        assertEquals(1, runs)
    }

    @Test fun randomizeValidatesSourceBeforeUsingTheCache() = runBlocking {
        val source = folder.newFile("original.gba").apply { writeBytes(ByteArray(1024)) }
        val target = folder.newFile("target").apply { writeBytes(ByteArray(1024) { 1 }) }
        fun hash(file: File) = MessageDigest.getInstance("SHA-1").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        val cached = File(folder.root, hash(target) + ".gba")
        target.copyTo(cached)
        val options = RoomRandomizer(42, version = 3, seedMode = "personal", settings = "test", sourceSha1 = hash(source))
        val importer = RomImporter(RuntimeEnvironment.getApplication(), mapOf(hash(source) to "BPRE"))
        importer.cachedPersonal(source, options, "room:member") { cached }
        assertEquals(cached, importer.randomize(source, options, playerKey = "room:member"))
        source.writeBytes(ByteArray(1024) { 2 })
        kotlin.test.assertFailsWith<IllegalArgumentException> { importer.randomize(source, options, playerKey = "room:member") }
        Unit
    }

    @Test fun reopenOnlyRegeneratesForDamagedOrDifferentInputs() = runBlocking {
        val importer = RomImporter(RuntimeEnvironment.getApplication())
        val base = folder.newFile("base.nds")
        val recipe = RoomRandomizer(42, version = 3, seedMode = "personal", settings = "test", sourceSha1 = "a".repeat(40))
        var runs = 0
        suspend fun open(member: String = "alice", seed: Int = 42) =
            importer.cachedPersonal(base, recipe.copy(seed = seed), "room:$member") {
                runs++
                val bytes = ByteArray(16 * 1024 * 1024)
                bytes[0] = runs.toByte()
                val hash = MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
                File(folder.root, "$hash.nds").apply { writeBytes(bytes) }
            }
        val first = open()
        repeat(2) { open() }
        assertEquals(1, runs)
        first.outputStream().use { it.write(ByteArray(16 * 1024 * 1024)) }
        val repaired = open()
        assertEquals(2, runs)
        repaired.delete()
        open()
        open("bob")
        open(seed = 17)
        assertEquals(5, runs)
    }
}
