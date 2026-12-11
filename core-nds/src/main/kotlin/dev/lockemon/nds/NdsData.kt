package dev.lockemon.nds

import dev.lockemon.gen3.GrowthRate

internal fun dataLines(name: String): List<String> =
    checkNotNull(Gen4Game::class.java.getResourceAsStream("/dev/lockemon/nds/$name")) { "Missing Nintendo DS data: $name" }
        .bufferedReader(Charsets.UTF_8).use { it.readLines() }

object NdsCharset {
    private val tables by lazy { dataLines("charset.txt") }
    private val encodeMap: Map<Char, Int> by lazy {
        buildMap {
            for ((table, offset) in listOf(tables[0] to 0, tables[1] to 0x400)) {
                table.forEachIndexed { index, char ->
                    if (char != '\uffff') putIfAbsent(char, offset + index)
                }
            }
        }
    }

    fun decode(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): String {
        require(offset >= 0 && length >= 0 && length % 2 == 0 && offset <= bytes.size - length)
        return buildString {
            for (i in offset until offset + length step 2) {
                val glyph = bytes.u16(i)
                if (glyph == 0xffff || glyph == 0) break
                val char = if (glyph >= 0x400) tables[1].getOrNull(glyph - 0x400) else tables[0].getOrNull(glyph)
                append(char?.takeUnless { it == '\uffff' } ?: '\ufffd')
            }
        }
    }

    fun encode(text: String, bytes: Int): ByteArray {
        require(bytes >= 2 && bytes % 2 == 0)
        return ByteArray(bytes) { -1 }.also { output ->
            text.take(bytes / 2 - 1).forEachIndexed { index, char ->
                val glyph = encodeMap[if (char == '’') '\'' else char] ?: encodeMap.getValue('?')
                output.put16(2 * index, glyph)
            }
        }
    }
}

internal data class SpeciesData(
    val genderRatio: Int, val hatchCycles: Int, val friendship: Int, val growth: Int,
    val ability1: Int, val ability2: Int, val moves: List<Pair<Int, Int>>,
)

internal object NdsData {
    val names by lazy { dataLines("species-en.txt") }
    val abilities by lazy { dataLines("abilities.txt") }
    val items by lazy { dataLines("items.txt") }
    val moves by lazy { dataLines("moves.txt") }
    val natures by lazy { dataLines("natures.txt") }
    val pp by lazy { dataLines("pp.txt").single().split(',').map(String::toInt) }
    private val localized by lazy {
        mapOf(1 to "ja", 2 to "en", 3 to "fr", 4 to "it", 5 to "de", 7 to "es", 8 to "ko")
            .mapValues { (_, tag) -> dataLines("species-$tag.txt") }
    }
    private val species by lazy {
        Gen4Game.entries.associateWith { game ->
            dataLines(game.name.lowercase() + ".tsv").map { line ->
                val fields = line.substringBefore('\t').split(',').map(String::toInt)
                val moves = line.substringAfter('\t').takeIf(String::isNotEmpty)?.split(',')?.map {
                    it.substringBefore(':').toInt() to it.substringAfter(':').toInt()
                }.orEmpty()
                SpeciesData(fields[0], fields[1], fields[2], fields[3], fields[4], fields[5], moves)
            }
        }
    }

    fun name(species: Int, language: Int): String =
        (localized[language] ?: names)[species].let { if (species == 0) it else it.uppercase() }

    fun speciesOrNull(game: Gen4Game, id: Int): SpeciesData? = species.getValue(game).getOrNull(id)

    fun species(game: Gen4Game, id: Int): SpeciesData = checkNotNull(speciesOrNull(game, id))

    private val growthRates = listOf(
        GrowthRate.MEDIUM_FAST, GrowthRate.ERRATIC, GrowthRate.FLUCTUATING,
        GrowthRate.MEDIUM_SLOW, GrowthRate.FAST, GrowthRate.SLOW,
    )

    fun experience(level: Int, growth: Int): Long = if (level <= 1) 0 else growthRates[growth].expAt(level)

    fun level(exp: Long, growth: Int): Int = growthRates[growth].levelFor(exp)
}
