package dev.lockemon.gen3

/**
 * Naturalezas en el orden de Gen 3 (`pid % 25`). [up]/[down]: 1 At, 2 Def, 3 Vel, 4 AtEsp, 5 DefEsp
 * (índices de [Stats.toList]); null en las neutras.
 */
enum class Nature(val nameEs: String) {
    FUERTE("Fuerte"), HURANA("Huraña"), AUDAZ("Audaz"), FIRME("Firme"), PICARA("Pícara"),
    OSADA("Osada"), DOCIL("Dócil"), PLACIDA("Plácida"), AGITADA("Agitada"), FLOJA("Floja"),
    MIEDOSA("Miedosa"), ACTIVA("Activa"), SERIA("Seria"), ALEGRE("Alegre"), INGENUA("Ingenua"),
    MODESTA("Modesta"), AFABLE("Afable"), MANSA("Mansa"), TIMIDA("Tímida"), ALOCADA("Alocada"),
    SERENA("Serena"), AMABLE("Amable"), GROSERA("Grosera"), CAUTA("Cauta"), RARA("Rara");

    // Fila = estadística que sube, columna = la que baja, en el orden At, Def, Vel, AtEsp, DefEsp.
    val up: Int? get() = (ordinal / 5 + 1).takeIf { ordinal / 5 != ordinal % 5 }
    val down: Int? get() = (ordinal % 5 + 1).takeIf { ordinal / 5 != ordinal % 5 }
}

fun natureOf(pid: Long): Nature = Nature.entries[(pid % 25).toInt()]

fun Stats.toList() = listOf(hp, atk, def, spe, spa, spd)
private fun statsOf(v: List<Int>) = Stats(v[0], v[1], v[2], v[3], v[4], v[5])

fun calcStats(base: Stats, ivs: Stats, evs: Stats, level: Int, nature: Nature, shedinja: Boolean = false): Stats {
    val b = base.toList(); val iv = ivs.toList(); val ev = evs.toList()
    return statsOf((0..5).map { i ->
        val core = (2 * b[i] + iv[i] + ev[i] / 4) * level / 100
        when {
            i == 0 -> if (shedinja) 1 else core + level + 10
            i == nature.up -> (core + 5) * 110 / 100
            i == nature.down -> (core + 5) * 90 / 100
            else -> core + 5
        }
    })
}

private const val SHEDINJA = 303 // índice interno de Gen 3

/** Las guardadas (equipo) o, en caja, calculadas; null si falta la especie, su base o el nivel. */
fun Pokemon.effectiveStats(data: GameData): Stats? {
    stats?.let { return it }
    val base = data.species(species)?.base ?: return null
    return calcStats(base, ivs, evs, level ?: return null, natureOf(pid), species == SHEDINJA)
}
