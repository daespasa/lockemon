package dev.lockemon.gen3

/** Convierte un equipo a texto de importación de Pokémon Showdown. */
object ShowdownExport {
    private val natures = listOf("Hardy", "Lonely", "Brave", "Adamant", "Naughty", "Bold", "Docile", "Relaxed", "Impish",
        "Lax", "Timid", "Hasty", "Serious", "Jolly", "Naive", "Modest", "Mild", "Quiet", "Bashful", "Rash", "Calm",
        "Gentle", "Sassy", "Careful", "Quirky")

    fun team(party: List<Pokemon>, data: GameData): String =
        party.filter { !it.isEgg }.mapNotNull { one(it, data) }.joinToString("\n\n")

    // Pokémon con especie desconocida se omite (nunca se imprime un id).
    private fun one(p: Pokemon, data: GameData): String? {
        val sp = data.species(p.species) ?: return null
        val lines = mutableListOf<String>()
        val species = p.showdownSpecies ?: sp.nameEn
        val nickname = p.nickname.replace(Regex("[\\r\\n@()]"), "").trim()
        val name = if (nickname.isBlank() || nickname.equals(sp.nameEs, true) || nickname.equals(sp.nameEn, true) || nickname.equals(species, true)) species
            else "$nickname ($species)"
        val item = data.item(p.heldItem)?.nameEn
        lines += name + (item?.let { " @ $it" } ?: "")
        val ability = p.abilityId ?: sp.abilityIds.getOrNull(p.abilitySlot) ?: sp.abilityIds.firstOrNull()
        ability?.let(data::ability)?.let { lines += "Ability: ${it.nameEn}" }
        p.level?.let { lines += "Level: $it" }
        stats(p.evs, 0)?.let { lines += "EVs: $it" }
        lines += "${natures[p.nature]} Nature"
        stats(p.ivs, 31)?.let { lines += "IVs: $it" }
        p.moves.filter { it != 0 }.mapNotNull { data.move(it)?.nameEn }.forEach { lines += "- $it" }
        return lines.joinToString("\n")
    }

    private fun stats(s: Stats, default: Int): String? =
        listOf("HP" to s.hp, "Atk" to s.atk, "Def" to s.def, "SpA" to s.spa, "SpD" to s.spd, "Spe" to s.spe)
            .filter { it.second != default }.joinToString(" / ") { "${it.second} ${it.first}" }.ifEmpty { null }
}
