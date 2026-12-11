package dev.lockemon.nds

object ShowdownExport {
    private val forms = mapOf(
        386 to listOf("", "Attack", "Defense", "Speed"),
        413 to listOf("", "Sandy", "Trash"),
        479 to listOf("", "Heat", "Wash", "Frost", "Fan", "Mow"),
        487 to listOf("", "Origin"),
        492 to listOf("", "Sky"),
        550 to listOf("", "Blue-Striped"),
        555 to listOf("", "Zen"),
        641 to listOf("", "Therian"),
        642 to listOf("", "Therian"),
        645 to listOf("", "Therian"),
        646 to listOf("", "White", "Black"),
        647 to listOf("", "Resolute"),
        648 to listOf("", "Pirouette"),
        649 to listOf("", "Douse", "Shock", "Burn", "Chill"),
        493 to listOf("", "Fighting", "Flying", "Poison", "Ground", "Rock", "Bug", "Ghost", "Steel",
            "", "Fire", "Water", "Grass", "Electric", "Psychic", "Ice", "Dragon", "Dark"),
    )

    fun team(party: List<NdsPokemon?>): String =
        party.filterNotNull().filterNot(NdsPokemon::isEgg).joinToString("\n\n", transform = ::pokemon)

    fun pokemon(mon: NdsPokemon): String {
        require(!mon.isEgg) { "Un huevo no puede formar parte del equipo Showdown" }
        val name = speciesName(mon)
        val nickname = mon.nickname.replace(Regex("[\\r\\n@()]"), "").trim()
        return buildString {
            append(if (mon.isNicknamed && nickname.isNotEmpty()) "$nickname ($name)" else name)
            if (mon.gender == 0) append(" (M)")
            if (mon.gender == 1) append(" (F)")
            if (mon.heldItem != 0) NdsData.items.getOrNull(mon.heldItem)?.let { append(" @ ").append(it) }
            NdsData.abilities.getOrNull(mon.ability)?.takeIf { mon.ability != 0 }?.let {
                append("\nAbility: ").append(it)
            }
            append("\nLevel: ").append(mon.level)
            if (mon.shiny) append("\nShiny: Yes")
            val evs = stats(mon.evs, 0)
            if (evs.isNotEmpty()) append("\nEVs: ").append(evs)
            append('\n').append(NdsData.natures[mon.nature]).append(" Nature")
            val ivs = stats(mon.ivs, 31)
            if (ivs.isNotEmpty()) append("\nIVs: ").append(ivs)
            for (move in mon.moves) {
                if (move != 0) NdsData.moves.getOrNull(move)?.let { append("\n- ").append(it) }
            }
        }
    }

    fun speciesName(mon: NdsPokemon): String {
        val species = when (mon.species) {
            29 -> "Nidoran-F"
            32 -> "Nidoran-M"
            in 494..649 -> Gen5Data.name(mon.species, 2)
            else -> NdsData.names[mon.species]
        }
        val suffix = forms[mon.species]?.getOrNull(mon.form).orEmpty()
        return if (suffix.isEmpty()) species else "$species-$suffix"
    }

    private fun stats(values: List<Int>, default: Int): String =
        listOf(0 to "HP", 1 to "Atk", 2 to "Def", 4 to "SpA", 5 to "SpD", 3 to "Spe")
            .mapNotNull { (index, label) -> values.getOrNull(index)?.takeIf { it != default }?.let { "$it $label" } }
            .joinToString(" / ")
}
