package dev.lockemon.game

import android.net.Uri
import dev.lockemon.data.Platform
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class RomImporterTest {
    @get:Rule val folder = TemporaryFolder()
    private val context get() = RuntimeEnvironment.getApplication()
    private val roms get() = File(context.filesDir, "roms")

    private fun fixture(code: String): ByteArray = ByteArray(512).also {
        code.toByteArray(Charsets.US_ASCII).copyInto(it, 0xAC)
    }

    private fun uri(bytes: ByteArray): Uri = Uri.fromFile(folder.newFile().also { it.writeBytes(bytes) })

    private fun sha1(bytes: ByteArray): String = MessageDigest.getInstance("SHA-1")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun importRejectsWrongSha1() = runBlocking {
        val bytes = fixture("BPES")
        val result = RomImporter(context).import(uri(bytes), "0".repeat(40))
        assertEquals(ImportResult.WrongRom(sha1(bytes)), result)
        assertTrue(roms.list().isNullOrEmpty())
    }

    @Test
    fun importRejectsUnknownDumpEvenWithSupportedGameCode() = runBlocking {
        val bytes = fixture("BPEE")
        val result = RomImporter(context).import(uri(bytes), sha1(bytes))
        assertEquals(ImportResult.WrongRom(sha1(bytes)), result)
        assertTrue(roms.list().isNullOrEmpty())
    }

    @Test
    fun importRejectsNonGba() = runBlocking {
        val bytes = "Esto no es una cabecera GBA".encodeToByteArray()
        assertEquals(ImportResult.NotGba, RomImporter(context).import(uri(bytes), sha1(bytes)))
        assertTrue(roms.list().isNullOrEmpty())
    }

    @Test
    fun legacyRoomCanReimportTheExactPreviouslyPinnedRom() = runBlocking {
        val bytes = fixture("BPES")
        val digest = sha1(bytes)
        val importer = RomImporter(context, emptyMap())
        assertEquals(ImportResult.WrongRom(digest), importer.import(uri(bytes), digest))
        assertEquals(ImportResult.Ok(File(roms, "$digest.gba"), "BPES"),
            importer.import(uri(bytes), digest, legacyRoom = true))
    }

    private fun ndsFixture(marker: String): ByteArray = ByteArray(0x8100).also {
        "CPUS".encodeToByteArray().copyInto(it, 0x0c)
        ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x20, 0x4000)
            putInt(0x2c, 0x4000)
            putInt(0x30, 0x8000)
            putInt(0x3c, 0x100)
        }
        marker.encodeToByteArray().copyInto(it, 0x4000)
    }

    @Test
    fun ndsNewRoomsRequireCatalogButPinnedRoomsKeepTheirDump() = runBlocking {
        val bytes = ndsFixture("encryObj")
        val digest = sha1(bytes)
        val expected = ImportResult.Ok(File(roms, "$digest.nds"), "CPUS")
        val unknown = RomImporter(context, emptyMap(), emptyMap())
        assertEquals(ImportResult.WrongRom(digest), unknown.import(uri(bytes), null, platform = Platform.NDS))
        assertEquals(expected, unknown.import(uri(bytes), digest, platform = Platform.NDS))
        val catalog = RomImporter(context, emptyMap(), mapOf(digest to "CPUS"))
        assertEquals(expected, catalog.import(uri(bytes), null, platform = Platform.NDS))
        assertEquals(ImportResult.NotGba, catalog.import(uri(bytes), null, platform = Platform.GBA))
        assertEquals(ImportResult.NotGba, catalog.import(uri(bytes), digest, legacyRoom = true))
    }

    @Test
    fun ndsEncryptedAreaRequiresLocalBiosEvenForPinnedDump() = runBlocking {
        val bytes = ndsFixture("encrypted")
        assertEquals(ImportResult.NdsBiosRequired,
            RomImporter(context).import(uri(bytes), sha1(bytes), platform = Platform.NDS))
    }

    @Test
    fun ndsCatalogAcceptsEncryptedDumpWithLocalBios() = runBlocking {
        val bytes = ndsFixture("encrypted")
        val digest = sha1(bytes)
        val system = NdsSystem(context)
        try {
            for (file in NdsSystemFile.entries) system.install(file, ByteArray(file.sizes.min()).inputStream())
            val importer = RomImporter(context, emptyMap(), mapOf(digest to "CPUS"))
            assertEquals(ImportResult.Ok(File(roms, "$digest.nds"), "CPUS"),
                importer.import(uri(bytes), null, platform = Platform.NDS))
        } finally {
            system.clear()
        }
    }

    @Test
    fun onlyApprovedBoundlessHashGetsHackRoomCode() = runBlocking {
        val bytes = ndsFixture("encryObj").also { "IMWE".encodeToByteArray().copyInto(it, 0x0c) }
        val digest = sha1(bytes)
        val approved = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val importer = RomImporter(context, emptyMap(), emptyMap(), setOf(approved))
        assertEquals(ImportResult.Ok(File(roms, "$digest.nds"), "boundless-b2"),
            importer.import(uri(bytes), digest, platform = Platform.NDS))
        bytes[0x4100] = 9
        assertEquals(ImportResult.NotGba, importer.import(uri(bytes), null, platform = Platform.NDS))
    }

    @Test
    fun importCopiesValidRom() = runBlocking {
        val bytes = fixture("BPRE")
        val digest = sha1(bytes)
        val expected = File(roms, "$digest.gba")
        val importer = RomImporter(context, mapOf(digest to "BPRE"))
        assertEquals(ImportResult.Ok(expected, "BPRE"), importer.import(uri(bytes), digest))
        assertArrayEquals(bytes, expected.readBytes())
        assertEquals(listOf(expected.name), roms.list()?.toList())
    }
}
