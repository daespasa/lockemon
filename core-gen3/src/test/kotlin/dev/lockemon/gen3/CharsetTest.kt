package dev.lockemon.gen3

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class CharsetTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun decodesSpanishNickname() =
        assertEquals("Ñandú", Gen3Charset.decode(bytes(0x14, 0xD5, 0xE2, 0xD8, 0x27, 0xFF), 0, 10))

    @Test fun roundTripsAccentsAndPunctuation() {
        val s = "¿Ñandú? ¡Sí!"
        assertEquals(s, Gen3Charset.decode(Gen3Charset.encode(s, 12), 0, 12))
    }

    @Test fun stopsAtTerminator() =
        assertEquals("AB", Gen3Charset.decode(bytes(0xBB, 0xBC, 0xFF, 0xBB), 0, 4))

    @Test fun respectsOffsetAndMaxLen() =
        assertEquals("AB", Gen3Charset.decode(bytes(0xD5, 0xBB, 0xBC, 0xBD), 1, 2))

    @Test fun encodePadsWithFF() =
        assertContentEquals(bytes(0xBB, 0xFF, 0xFF), Gen3Charset.encode("A", 3))

    @Test fun encodeTruncatesToMaxLen() =
        assertContentEquals(bytes(0xBB, 0xBC), Gen3Charset.encode("ABC", 2))

    @Test fun unknownCharEncodesAsQuestionMark() =
        assertContentEquals(bytes(0xAC, 0xFF), Gen3Charset.encode("€", 2))

    @Test fun tableValuesMatchPretCharmap() {
        val expected = mapOf(
            ' ' to 0x00, '0' to 0xA1, '9' to 0xAA, 'A' to 0xBB, 'Z' to 0xD4, 'a' to 0xD5, 'z' to 0xEE,
            '!' to 0xAB, '?' to 0xAC, '.' to 0xAD, '-' to 0xAE, ',' to 0xB8, '/' to 0xBA,
            '♂' to 0xB5, '♀' to 0xB6, '¿' to 0x51, '¡' to 0x52, 'Ñ' to 0x14, 'ñ' to 0x29,
            'Á' to 0x02, 'É' to 0x06, 'Í' to 0x5A, 'Ó' to 0x0E, 'Ú' to 0x12,
            'á' to 0x17, 'é' to 0x1B, 'í' to 0x6F, 'ó' to 0x23, 'ú' to 0x27, 'ü' to 0xF6, 'Ü' to 0xF3,
        )
        for ((c, b) in expected) assertContentEquals(bytes(b), Gen3Charset.encode("$c", 1), "encode $c")
        for ((c, b) in expected) assertEquals("$c", Gen3Charset.decode(bytes(b), 0, 1), "decode $c")
    }
}
