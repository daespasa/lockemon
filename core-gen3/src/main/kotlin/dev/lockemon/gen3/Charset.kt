package dev.lockemon.gen3

/** Tabla internacional (europea/española) de texto Gen 3, según pret/pokeemerald charmap.txt. */
object Gen3Charset {
    private const val TERMINATOR = 0xFF
    private const val QUESTION = 0xAC

    private val byteToChar = HashMap<Int, Char>().apply {
        fun put(start: Int, chars: String) = chars.forEachIndexed { i, c -> put(start + i, c) }
        put(0x00, " ÀÁÂÇÈÉÊËÌ")           // 0x00..0x09
        put(0x0B, "ÎÏÒÓÔŒÙÚÛÑß")          // 0x0B..0x15
        put(0x16, "àá"); put(0x19, "çèéêëì")   // 0x16, 0x17, 0x19..0x1E
        put(0x20, "îïòóôœùúûñºª")          // 0x20..0x2B
        put(0x2D, "&+"); put(0x35, "=;")
        put(0x51, "¿¡"); put(0x5A, "Í%()")
        put(0x68, "â"); put(0x6F, "í")
        put(0x85, "<>")
        put(0xA1, "0123456789!?.-·…“”‘’♂♀¥,×/")  // 0xA1..0xBA
        put(0xBB, "ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        put(0xD5, "abcdefghijklmnopqrstuvwxyz▶:ÄÖÜäöü")
    }

    private val charToByte: Map<Char, Int> =
        byteToChar.entries.associate { (b, c) -> c to b } + ('\'' to 0xB4)

    /** Lee hasta [maxLen] bytes desde [offset]; 0xFF termina; códigos sin carácter se ignoran. */
    fun decode(bytes: ByteArray, offset: Int, maxLen: Int): String {
        val sb = StringBuilder()
        for (i in offset until minOf(offset + maxLen, bytes.size)) {
            val b = bytes[i].toInt() and 0xFF
            if (b == TERMINATOR) break
            byteToChar[b]?.let(sb::append)
        }
        return sb.toString()
    }

    /** Codifica [text] a [maxLen] bytes (truncado), relleno con 0xFF; carácter sin código -> '?'. */
    fun encode(text: String, maxLen: Int): ByteArray {
        val out = ByteArray(maxLen) { TERMINATOR.toByte() }
        for (i in 0 until minOf(text.length, maxLen)) out[i] = (charToByte[text[i]] ?: QUESTION).toByte()
        return out
    }
}
