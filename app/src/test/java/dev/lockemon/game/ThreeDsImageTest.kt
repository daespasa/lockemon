package dev.lockemon.game

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*
import kotlinx.coroutines.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class ThreeDsImageTest {
    private val id = 0x400000011c500L
    private fun cxi() = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN).apply {
        putInt(0x100, 0x4843434e)
        putInt(0x104, 2)
        putLong(0x118, id)
        put(0x18d, 3)
        put(0x18f, 4)
        put(1023, 42)
    }.array()

    @Test fun onlyArm64WithGles32CanStart() {
        assertTrue(supportsCitra("arm64-v8a", 0x30002))
        assertFalse(supportsCitra("arm64-v8a", 0x30001))
        assertFalse(supportsCitra("x86_64", 0x30002))
        assertFalse(ConsoleDocument("a", "patch.cia", "3DS", "Actualización", 7).playable3ds)
        assertFalse(ConsoleDocument("a", "game.xci", "Switch", "Juego", 8).playable3ds)
    }

    @Test fun touchRejectsSideBarsAndButtonsStayOutsideBothDisplays() {
        for ((w, h) in listOf(320f to 640f, 640f to 320f, 360f to 360f)) {
            val (screen, controls) = ndsLayout(w, h, 5f / 6)
            assertEquals(400f / 480, screen.width / screen.height, 0.001f)
            assertTrue(controls.values.none { it.overlaps(screen) })
        }
        assertNull(ndsPointer(39f, 320f, 400f, 480f, .1f))
        assertNull(ndsPointer(360f, 320f, 400f, 480f, .1f))
        assertNull(ndsPointer(200f, 239f, 400f, 480f, .1f))
        assertEquals(.5f, ndsPointer(200f, 320f, 400f, 480f, .1f)?.x)
    }

    @Test fun cartridgeCopiesOnlyTheExecutableWithoutTrailingBytes() {
        val cart = ByteBuffer.allocate(2048).order(ByteOrder.LITTLE_ENDIAN)
        cart.putInt(0x100, 0x4453434e).putInt(0x120, 2).putInt(0x124, 2)
        cxi().copyInto(cart.array(), 1024)
        val game = ThreeDsImage.read((cart.array() + byteArrayOf(99)).inputStream(), "cci", null)
        val out = ByteArrayOutputStream()
        game.copyTo(out) {}
        assertContentEquals(cxi(), out.toByteArray())
        cart.putInt(0x120, Int.MAX_VALUE)
        assertFailsWith<IllegalArgumentException> { ThreeDsImage.read(cart.array().inputStream(), "3ds", null) }
    }

    @Test fun rejectsEncryptedUpdatesAndTruncatedImages() {
        for (invalid in listOf(cxi().apply { set(0x18f, 0) }, cxi().apply { set(0x11c, 14) })) {
            assertFailsWith<IllegalArgumentException> { ThreeDsImage.read(invalid.inputStream(), "cxi", null) }
        }
        assertFailsWith<IllegalArgumentException> { ThreeDsImage.read(cxi().inputStream(), "cxi", 1023) }
        val truncated = ThreeDsImage.read(cxi().copyOf(900).inputStream(), "cxi", null)
        assertFailsWith<EOFException> { truncated.copyTo(ByteArrayOutputStream()) {} }
    }

    @Test fun ciaChecksTitleAndBoundsBeforeCopying() {
        val start = 0x2040 + 128
        val body = start + 0x140
        val header = ByteBuffer.allocate(start + 0xb40).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(0, 0x2020).putInt(8, 64).putInt(12, 64).putInt(16, 0xb40).putLong(24, 1024)
        header.order(ByteOrder.BIG_ENDIAN).putInt(start, 0x10004).putLong(body + 0x4c, id)
            .putShort(body + 0x9e, 1).putLong(body + 0x9cc, 1024)
        fun read() = ThreeDsImage.read((header.array() + cxi()).inputStream(), "cia", null)
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(cxi())
        hash.copyInto(header.array(), body + 0x9d4)
        assertEquals(id, read().titleId)
        read().copyTo(ByteArrayOutputStream()) {}
        header.put(body + 0x9d4, hash.first().inc())
        assertFailsWith<DamagedCia> { read().copyTo(ByteArrayOutputStream()) {} }
        header.putLong(body + 0x9cc, 512)
        assertFailsWith<IllegalArgumentException> { read() }
        header.putLong(body + 0x9cc, 1024).putLong(body + 0x4c, id + 1)
        assertFailsWith<IllegalArgumentException> { read() }
    }

    @Test fun reopeningWaitsForPreviousCoreAndImageCleanup() = runBlocking {
        val events = mutableListOf<String>()
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            withCitraSession({ events.add("closed") }) {
                events.add("first")
                awaitCancellation()
            }
        }
        val next = launch(start = CoroutineStart.UNDISPATCHED) {
            withCitraSession({ events.add("finished") }) { events.add("second") }
        }
        assertEquals(listOf("first"), events)
        first.cancelAndJoin()
        next.join()
        assertEquals(listOf("first", "closed", "second", "finished"), events)
    }

    @Test fun crashCleanupOnlyRemovesTheTemporaryImage() {
        val dir = java.nio.file.Files.createTempDirectory("citra-test").toFile()
        try {
            val image = citraImage(dir)
            requireNotNull(image.parentFile).mkdirs()
            image.writeText("interrupted")
            val other = File(image.parentFile, "other.cxi").apply { writeText("keep") }
            assertTrue(clearCitraImage(dir))
            assertTrue(clearCitraImage(dir))
            assertFalse(image.exists())
            assertEquals("keep", other.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun initializesConventionalCachePerTitleWithoutTruncating() {
        val root = java.nio.file.Files.createTempDirectory("citra-shaders").toFile()
        try {
            assertTrue(prepareCitraShaderCache(root, id))
            val folder = File(root, "Citra/shaders/opengl/precompiled/conventional")
            val alpha = File(folder, "000400000011C500.bin")
            assertTrue(alpha.isFile)
            alpha.writeText("cache")
            assertTrue(prepareCitraShaderCache(root, id))
            assertTrue(prepareCitraShaderCache(root, 0x40000001b5100L))
            assertTrue(File(folder, "00040000001B5100.bin").isFile)
            assertFalse(prepareCitraShaderCache(alpha, id))
            assertEquals("cache", alpha.readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun streamLocalGames() {
        val dir = System.getenv("LOCKEMON_TEST_3DS_IMAGES")
        assumeTrue(dir != null)
        for (game in ThreeDsBase.entries) {
            val file = File(requireNotNull(dir)).listFiles().orEmpty().single { it.extension == "cia" && it.length() == game.size }
            file.inputStream().use {
                val image = ThreeDsImage.read(it, "cia", file.length())
                assertEquals(game.titleId.toLong(16), image.titleId)
                var bytes = 0L
                image.copyTo(OutputStream.nullOutputStream()) { count -> bytes = count }
                assertEquals(if (game == ThreeDsBase.ALPHA) 1892798464L else 3706138624L, bytes)
            }
        }
    }
}
