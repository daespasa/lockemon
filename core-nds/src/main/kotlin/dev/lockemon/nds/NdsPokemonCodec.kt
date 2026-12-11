package dev.lockemon.nds

data class NdsPokemon(
    val pid: Long, val trainerId: Int, val secretId: Int, val species: Int, val form: Int,
    val nickname: String, val isNicknamed: Boolean, val trainerName: String, val gender: Int,
    val heldItem: Int, val ability: Int, val experience: Long, val level: Int,
    val metLocation: Int, val eggLocation: Int, val metLevel: Int, val isEgg: Boolean,
    val moves: List<Int>, val evs: List<Int>, val ivs: List<Int>, val currentHp: Int?,
    val friendship: Int = 0, val pp: List<Int> = List(4) { 0 }, val ppBonuses: Int? = null,
    val stats: dev.lockemon.gen3.Stats? = null,
    val storedNature: Int? = null, val hiddenAbility: Boolean = false,
) {
    val nature: Int get() = storedNature ?: (pid % 25).toInt()
    val shiny: Boolean get() = trainerId xor secretId xor (pid.toInt() and 0xffff) xor (pid ushr 16).toInt() < 8
}

object NdsPokemonCodec {
    const val STORED_SIZE = 136
    const val PARTY_SIZE = 236
    internal const val GEN5_PARTY_SIZE = 220
    private const val HEADER = 8
    private const val SUB_BLOCK = 32

    // Physical position of each canonical block A through D after shuffling.
    private val positions = listOf(
        "0123", "0132", "0213", "0312", "0231", "0321",
        "1023", "1032", "2013", "3012", "2031", "3021",
        "1203", "1302", "2103", "3102", "2301", "3201",
        "1230", "1320", "2130", "3120", "2310", "3210",
    )

    fun decrypt(encrypted: ByteArray): ByteArray? {
        if (encrypted.size != STORED_SIZE && encrypted.size != PARTY_SIZE && encrypted.size != GEN5_PARTY_SIZE) return null
        if (encrypted.u16(4) != 0) return null
        val pid = encrypted.u32(0)
        val expected = encrypted.u16(6)
        val shuffled = encrypted.copyOf()
        crypt(shuffled, HEADER, STORED_SIZE, expected)
        if (checksum(shuffled) != expected) return null
        crypt(shuffled, STORED_SIZE, shuffled.size, pid.toInt())
        return permute(shuffled, pid, encrypt = false)
    }

    /** Encrypts canonical PK4 bytes and recomputes their checksum. */
    fun encrypt(canonical: ByteArray): ByteArray {
        require(canonical.size == STORED_SIZE || canonical.size == PARTY_SIZE || canonical.size == GEN5_PARTY_SIZE)
        require(canonical.u16(4) == 0)
        val pid = canonical.u32(0)
        val checksum = checksum(canonical)
        val shuffled = permute(canonical, pid, encrypt = true)
        shuffled.put16(6, checksum)
        crypt(shuffled, HEADER, STORED_SIZE, checksum)
        crypt(shuffled, STORED_SIZE, shuffled.size, pid.toInt())
        return shuffled
    }

    internal fun isEmpty(encrypted: ByteArray): Boolean =
        encrypted.all { it == 0.toByte() } || decrypt(encrypted)?.u16(8) == 0

    fun decode(encrypted: ByteArray, game: NdsGame): NdsPokemon? {
        val gen5 = game is Gen5Game
        val partySize = if (gen5) GEN5_PARTY_SIZE else PARTY_SIZE
        if (encrypted.size != STORED_SIZE && encrypted.size != partySize) return null
        if (encrypted.all { it == 0.toByte() }) return null
        val data = decrypt(encrypted) ?: return null
        val species = data.u16(8)
        if (species !in 1..(if (gen5) 649 else 493)) return null
        val ivs = data.u32(0x38).toInt()
        val exp = data.u32(0x10)
        val formGender = data.u8(0x40)
        val isParty = data.size == partySize
        val growth = when (game) {
            is Gen4Game -> NdsData.species(game, species).growth
            is Gen5Game -> Gen5Data.species(game, species).growth
        }
        fun name(offset: Int, length: Int): String =
            if (gen5) Gen5Charset.decode(data, offset, length) else NdsCharset.decode(data, offset, length)
        val level = if (isParty) data.u8(0x8c) else 0
        return NdsPokemon(
            data.u32(0), data.u16(0xc), data.u16(0xe), species, formGender ushr 3,
            name(0x48, 22), ivs < 0, name(0x68, 16),
            (formGender ushr 1) and 3, data.u16(0xa), data.u8(0x15), exp,
            if (level in 1..100) level else NdsData.level(exp, growth),
            data.u16(0x46).takeIf { !gen5 && it != 0 } ?: data.u16(0x80),
            data.u16(0x44).takeIf { !gen5 && it != 0 } ?: data.u16(0x7e),
            data.u8(0x84) and 0x7f, ivs and (1 shl 30) != 0,
            List(4) { data.u16(0x28 + it * 2) }, List(6) { data.u8(0x18 + it) },
            List(6) { (ivs ushr (5 * it)) and 31 }, if (isParty) data.u16(0x8e) else null,
            data.u8(0x14), List(4) { data.u8(0x30 + it) },
            (0..3).sumOf { (data.u8(0x34 + it) and 3) shl (2 * it) },
            if (isParty) dev.lockemon.gen3.Stats(data.u16(0x90), data.u16(0x92), data.u16(0x94),
                data.u16(0x96), data.u16(0x98), data.u16(0x9a)) else null,
            data.u8(0x41).takeIf { gen5 && it < 25 }, gen5 && data.u8(0x42) and 1 != 0,
        )
    }

    private fun checksum(data: ByteArray): Int =
        (HEADER until STORED_SIZE step 2).sumOf { data.u16(it) } and 0xffff

    private fun crypt(data: ByteArray, start: Int, end: Int, seed: Int) {
        var state = seed
        for (i in start until end step 2) {
            state = state * 0x41c64e6d + 0x6073
            data.put16(i, data.u16(i) xor (state ushr 16))
        }
    }

    private fun permute(source: ByteArray, pid: Long, encrypt: Boolean): ByteArray {
        val positions = positions[((pid ushr 13) and 31).toInt() % 24]
        return source.copyOf().also { target ->
            for ((canonical, physical) in positions.withIndex()) {
                val canonicalStart = HEADER + canonical * SUB_BLOCK
                val physicalStart = HEADER + physical.digitToInt() * SUB_BLOCK
                val from = if (encrypt) canonicalStart else physicalStart
                val to = if (encrypt) physicalStart else canonicalStart
                source.copyInto(target, to, from, from + SUB_BLOCK)
            }
        }
    }
}
