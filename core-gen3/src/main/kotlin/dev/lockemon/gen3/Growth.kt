package dev.lockemon.gen3

/** Curvas de experiencia estándar de Gen 3 (Bulbapedia, "Experience"). */
enum class GrowthRate {
    ERRATIC, FAST, MEDIUM_FAST, MEDIUM_SLOW, SLOW, FLUCTUATING;

    /** Experiencia mínima del nivel [n] (1..100). */
    fun expAt(n: Int): Long {
        val c = n.toLong() * n * n
        val l = n.toLong()
        return when (this) {
            FAST -> 4 * c / 5
            MEDIUM_FAST -> c
            MEDIUM_SLOW -> 6 * c / 5 - 15 * l * l + 100 * l - 140
            SLOW -> 5 * c / 4
            ERRATIC -> when {
                n <= 50 -> c * (100 - l) / 50
                n <= 68 -> c * (150 - l) / 100
                n <= 98 -> c * ((1911 - 10 * l) / 3) / 500
                else -> c * (160 - l) / 100
            }
            FLUCTUATING -> when {
                n <= 15 -> c * ((l + 1) / 3 + 24) / 50
                n <= 35 -> c * (l + 14) / 50
                else -> c * (l / 2 + 32) / 50
            }
        }
    }

    /** Nivel más alto cuyo mínimo de experiencia es ≤ [exp]; entre 1 y 100. */
    fun levelFor(exp: Long): Int = (100 downTo 2).firstOrNull { expAt(it) <= exp } ?: 1
}
