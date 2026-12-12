package dev.lockemon.game

import android.net.Uri
import dev.lockemon.data.RoomRandomizer
import dev.lockemon.gen3.EmeraldRandomizer
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LocalRomTest {
    private fun fingerprint(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val block = ByteArray(65536)
            while (true) {
                val count = input.read(block)
                if (count < 0) break
                digest.update(block, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Test fun allLocalPresetsAreReproducibleWithAnOriginalDump() = runBlocking {
        val path = System.getenv("LOCKEMON_TEST_LOCAL_ROM")
        assumeTrue("Falta LOCKEMON_TEST_LOCAL_ROM", !path.isNullOrBlank())
        val original = File(requireNotNull(path))
        val importer = RomImporter(RuntimeEnvironment.getApplication())
        val source = assertIs<ImportResult.Ok>(importer.import(Uri.fromFile(original), null, local = true))
        val hash = fingerprint(original)
        assertEquals(hash, source.file.nameWithoutExtension)
        val local = LocalGame(source.file, source.gameCode)
        for (preset in localPresets) {
            suspend fun generate(seed: Int): String {
                val output = if (local.classic) {
                    importer.randomizeClassic(source.file, seed, classicSettings(preset).toString())
                } else {
                    val version = if (hash == EmeraldRandomizer.BASE_SHA1) 2 else 3
                    importer.randomize(source.file, RoomRandomizer(seed, version = version,
                        sourceSha1 = hash, settings = preset.settings().toString()))
                }
                val result = fingerprint(output)
                assertNotEquals(hash, result)
                assertEquals(result, output.nameWithoutExtension)
                // Only discard the disposable output inside the test application.
                check(output.parentFile == source.file.parentFile && output.delete())
                return result
            }
            val first = generate(194)
            assertEquals(first, generate(194), preset.title)
            assertNotEquals(first, generate(976), preset.title)
        }
        assertEquals(hash, fingerprint(source.file))
        assertEquals(hash, fingerprint(original))
    }
}
