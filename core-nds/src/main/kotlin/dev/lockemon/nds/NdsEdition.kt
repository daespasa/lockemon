package dev.lockemon.nds

import dev.lockemon.gen3.EditOutcome
import dev.lockemon.gen3.SaveEdit

sealed interface NdsEdition : java.io.Serializable {
    val game: NdsGame

    fun saveIndex(bytes: ByteArray): Long? = when (this) {
        is Gen4Edition -> NdsSaveFile.parse(bytes, game)?.saveIndex
        is Gen5Edition -> Gen5SaveFile.saveIndex(bytes, game)
    }

    fun read(bytes: ByteArray): NdsSummary? = when (this) {
        is Gen4Edition -> NdsSaveFile.parse(bytes, game)?.let(NdsSaveReader::read)
        is Gen5Edition -> Gen5SaveFile.parse(bytes, game)?.let(Gen5SaveReader::read)
    }

    fun apply(bytes: ByteArray, edits: List<SaveEdit>): EditOutcome? = when (this) {
        is Gen4Edition -> NdsSaveFile.parse(bytes, game)?.let { NdsSaveEditor.apply(it, edits, this) }
        is Gen5Edition -> Gen5SaveFile.parse(bytes, game)?.let { Gen5SaveEditor.apply(it, edits, this) }
    }
}

enum class Gen5Edition(override val game: Gen5Game, internal val origin: Int) : NdsEdition {
    BLACK(Gen5Game.BW, 21),
    WHITE(Gen5Game.BW, 20),
    BLACK_2(Gen5Game.B2W2, 23),
    WHITE_2(Gen5Game.B2W2, 22),
    BOUNDLESS_BLACK_2(Gen5Game.B2W2, 23),
}
