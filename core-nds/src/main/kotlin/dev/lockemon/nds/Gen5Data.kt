package dev.lockemon.nds

internal object Gen5Charset {
    fun decode(bytes: ByteArray, offset: Int, length: Int): String = buildString {
        for (i in offset until offset + length step 2) {
            when (val glyph = bytes.u16(i)) {
                0, 0xffff -> break
                0x246d -> append('♂')
                0x246e -> append('♀')
                else -> append(glyph.toChar())
            }
        }
    }

    fun encode(text: String, length: Int): ByteArray = ByteArray(length) { -1 }.also { bytes ->
        text.take(length / 2 - 1).forEachIndexed { index, char ->
            bytes.put16(index * 2, when (char) {
                '♂' -> 0x246d
                '♀' -> 0x246e
                else -> char.code
            })
        }
    }
}

internal object Gen5Data {
    val pp by lazy { dataLines("gen5-pp.txt").single().split(',').map(String::toInt) }
    private val basePockets by lazy {
        listOf(NdsPocket.ITEMS, NdsPocket.MACHINES, NdsPocket.MEDICINE, NdsPocket.BERRIES)
            .zip(dataLines("gen5-items.txt").map { line -> line.split(',').map(String::toInt).toSet() }).toMap()
    }
    private val keyItems by lazy {
        Gen5Game.entries.associateWith { game ->
            dataLines("${game.name.lowercase()}-key-items.txt").single().split(',').map(String::toInt).toSet()
        }
    }
    private val species by lazy {
        Gen5Game.entries.associateWith { game ->
            dataLines(game.name.lowercase() + ".tsv").map { line ->
                val fields = line.substringBefore('\t').split(',').map(String::toInt)
                val moves = line.substringAfter('\t').takeIf(String::isNotEmpty)?.split(',')?.map {
                    it.substringBefore(':').toInt() to it.substringAfter(':').toInt()
                }.orEmpty()
                SpeciesData(fields[0], fields[1], fields[2], fields[3], fields[4], fields[5], moves)
            }
        }
    }

    private val localized by lazy {
        mapOf(1 to "ja", 2 to "en", 3 to "fr", 4 to "it", 5 to "de", 7 to "es", 8 to "ko")
            .mapValues { (_, tag) -> dataLines("gen5-species-$tag.txt") }
    }

    fun name(species: Int, language: Int): String = (localized[language] ?: localized.getValue(2))[species]

    fun species(game: Gen5Game, id: Int): SpeciesData = species.getValue(game)[id]

    val pockets: Map<NdsPocket, PocketLayout> by lazy { mapOf(
        NdsPocket.ITEMS to PocketLayout(0x18400, 0x4d8 / 4),
        NdsPocket.KEY_ITEMS to PocketLayout(0x188d8, (0x624 - 0x4d8) / 4, 1),
        NdsPocket.MACHINES to PocketLayout(0x18a24, (0x7d8 - 0x624) / 4, 1),
        NdsPocket.MEDICINE to PocketLayout(0x18bd8, (0x898 - 0x7d8) / 4),
        NdsPocket.BERRIES to PocketLayout(0x18c98, basePockets.getValue(NdsPocket.BERRIES).size),
    ) }

    fun pocketFor(game: Gen5Game, item: Int): NdsPocket? =
        if (item in keyItems.getValue(game)) NdsPocket.KEY_ITEMS
        else basePockets.entries.firstOrNull { (_, ids) -> item in ids }?.key
}
