package dev.lockemon.game

import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

// Citra a0483e9 opens this cache with "ab+". The libretro VFS requires an existing file.
internal fun prepareCitraShaderCache(storage: File, titleId: Long): Boolean {
    val directory = File(storage, "Citra/shaders/opengl/precompiled/conventional")
    val cache = File(directory, titleId.toString(16).uppercase().padStart(16, '0') + ".bin")
    return try {
        (directory.isDirectory || directory.mkdirs()) && (cache.isFile || cache.createNewFile())
    } catch (_: IOException) {
        false
    }
}

internal fun citraImage(cache: File) = File(cache, "local-3ds/game.cxi")

internal fun clearCitraImage(cache: File): Boolean {
    val file = citraImage(cache)
    return !file.exists() || file.delete()
}

internal val ConsoleDocument.playable3ds: Boolean
    get() = platform == "3DS" && kind in setOf("Juego", "Imagen") && extension in setOf("cia", "3ds", "cci", "cxi")

internal fun supportsCitra(abi: String?, gles: Int) = abi == "arm64-v8a" && gles >= 0x30002

private const val MAX_IMAGE = 4L shl 30

/** Stream only the first executable NCCH. Never install a CIA or touch encrypted contents. */
internal class ThreeDsImage private constructor(
    private val source: DataInputStream,
    private val header: ByteArray,
    val length: Long,
    val titleId: Long,
    private val digest: ByteArray?,
) {
    fun copyTo(output: OutputStream, progress: (Long) -> Unit) {
        val sha = digest?.let { MessageDigest.getInstance("SHA-256") }
        sha?.update(header)
        output.write(header)
        var copied = header.size.toLong()
        val block = ByteArray(256 * 1024)
        while (copied < length) {
            progress(copied)
            val n = source.read(block, 0, minOf(block.size.toLong(), length - copied).toInt())
            if (n <= 0) throw EOFException("Imagen de 3DS incompleta")
            sha?.update(block, 0, n)
            output.write(block, 0, n)
            copied += n
        }
        if (sha != null && !sha.digest().contentEquals(digest)) throw DamagedCia()
        progress(copied)
    }

    companion object {
        fun read(stream: InputStream, ext: String, size: Long?): ThreeDsImage {
            val input = DataInputStream(stream)
            fun read(count: Int) = ByteBuffer.wrap(ByteArray(count).also(input::readFully)).order(ByteOrder.LITTLE_ENDIAN)
            fun ByteBuffer.units(index: Int) = getInt(index).toLong() * 512
            fun ByteBuffer.magic(value: String) = value.indices.all { get(256 + it).toInt() == value[it].code }
            var offset = 0L
            var limit = MAX_IMAGE
            var expected: Long? = null
            var digest: ByteArray? = null
            when (ext) {
                "cia" -> {
                    val h = read(32)
                    require(h.getInt(0) == 0x2020)
                    fun aligned(i: Int) = (h.getInt(i).also { require(it in 1..65536) } + 63) and -64
                    val start = aligned(0) + aligned(8) + aligned(12) - 32
                    val tmd = read(start + aligned(16)).order(ByteOrder.BIG_ENDIAN)
                    val body = start + when (tmd.getInt(start)) {
                        0x10000, 0x10003 -> 0x240
                        0x10001, 0x10004 -> 0x140
                        0x10002, 0x10005 -> 0x80
                        else -> throw IllegalArgumentException("Firma TMD incompatible")
                    }
                    val first = body + 0x9c4
                    require(first + 48 <= start + h.getInt(16))
                    require(tmd.getShort(body + 0x9e) > 0 && tmd.getShort(first + 4).toInt() == 0)
                    require(tmd.getShort(first + 6).toInt() and 1 == 0)
                    limit = tmd.getLong(first + 8)
                    require(limit in 512..MAX_IMAGE && limit <= h.getLong(24))
                    digest = tmd.array().copyOfRange(first + 16, first + 48)
                    expected = tmd.getLong(body + 0x4c)
                    offset = 32L + tmd.capacity()
                }
                "3ds", "cci" -> {
                    val cart = read(512)
                    require(cart.magic("NCSD"))
                    offset = cart.units(0x120)
                    limit = cart.units(0x124)
                    require(offset in 512..1048576 && limit in 512..MAX_IMAGE)
                    input.readFully(ByteArray(offset.toInt() - 512))
                }
                "cxi" -> Unit
                else -> throw IllegalArgumentException("Formato incompatible")
            }
            val image = read(512)
            require(image.magic("NCCH"))
            val length = image.units(0x104)
            val id = image.getLong(0x118)
            require(id ushr 32 == 0x40000L && (expected == null || id == expected))
            require(image.get(0x18d).toInt() and 2 != 0 && image.get(0x18f).toInt() and 4 != 0)
            require(length in 1024..limit && (size == null || offset + length <= size))
            if (digest != null) require(length == limit)
            return ThreeDsImage(input, image.array(), length, id, digest)
        }
    }
}

internal class DamagedCia : IllegalArgumentException("La huella del contenido no coincide con el TMD")
