package dev.lockemon.game

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.test.*
import org.junit.Test

class PaldeaModTest {
    // Synthetic FlatBuffers 25.2.10 fixture. Five land rows, one water, one fixed sex.
    private val source = Base64.getDecoder().decode(
        "DAAAAAAABgAIAAQABgAAAAQAAAAHAAAAxAEAAFwBAAD0AAAAyAAAAJwAAABwAAAAQAAAADwALAAqAAwAAAAoACYA" +
        "AAAAAAAAAAAAAAAAAAAAAAAAIAAcAAAAAAAHABAAGAAAAAAAAAAAAAAAAAAUADwAAAAAAAABAAAAAAIAAACIAQAA" +
        "lAEAAJABAACMAQAAgAEAAAAADgAGAAsAYP///wAAAAABAAAAYAEAAGwBAABoAQAAZAEAAFgBAAAAAA0ABgAKAIj/" +
        "//8AAAABAAAAADgBAABEAQAAQAEAADwBAAAwAQAAAAAMAAYACQCw////AAAAAQAAAAAQAQAAHAEAABgBAAAUAQAA" +
        "CAEAAAAACwAGAAgA2P///wAAAAEAAAAA6AAAAPQAAADwAAAA7AAAAOAAAAAAAAoABgAHADwAKAAmAAAAAAAkACIA" +
        "AAAAAAAAAAAAAAAAAAAAAAAAHAAYAAAAAAAHAAwAFAAAAAAAAAAAAAAAAAAQADwAAAAAAAABAAAAAIQAAACQAAAA" +
        "jAAAAIgAAAB8AAAAAAAJAAYABgA8ACYAJAAAAAAAIgAgAAAAAAAAAAAAAAAAAAAAAAAAABwAGAAAAAAABwAMABQA" +
        "AAAAAAAAAAAAAAAAEAA8AAAAAAAAAQAAAAAgAAAALAAAACgAAAAkAAAAGAAAAAgABgAFAAYACAAHAAYAAAAAAAAB" +
        "AQAAADEAAAAAAAAAAAAAAA=="
    )
    private val slots = listOf(512, 414, 314, 274, 234)
    private fun patch(seed: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val mod = PaldeaMod.create(source.inputStream(), seed)
        mod.export(out)
        val data = out.toByteArray()
        assertEquals(mod.changes, slots.count { data[it] != source[it] })
        return data
    }

    @Test fun onlyCompatibleIdsChangeAndTheirMultisetIsPreserved() {
        val original = source.copyOf()
        val first = patch(47)
        assertContentEquals(first, patch(47))
        assertFalse(first.contentEquals(patch(48)))
        assertFalse(first.contentEquals(original))
        assertEquals((5..9).toList(), slots.map { first[it].toInt() }.sorted())
        for (i in slots) first[i] = original[i]
        assertContentEquals(original, first)
        assertContentEquals(original, source)
    }

    @Test fun rejectsSharedRowsOversizedVectorsTruncatedStringsAndNoMix() {
        fun reject(data: ByteArray) {
            assertFailsWith<IllegalArgumentException> { PaldeaMod.create(data.inputStream(), 1) }
        }
        for (n in listOf(0, 4, 36, 200, 320, 480, 520, 536)) reject(source.copyOf(n))
        for ((pos, value) in listOf(20 to Int.MAX_VALUE, 24 to -4, 28 to 0, 0 to Int.MIN_VALUE)) {
            reject(ByteBuffer.wrap(source.copyOf()).order(ByteOrder.LITTLE_ENDIAN).putInt(pos, value).array())
        }
        reject(source.copyOf().also { data -> slots.forEach { data[it] = 5 } })
        reject(source.copyOf(4 * 1024 * 1024 + 1))
    }
}
