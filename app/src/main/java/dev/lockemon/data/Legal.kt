package dev.lockemon.data

/** Versión de condiciones y enlaces legales; la versión debe coincidir con `server/pb_hooks/lib/legal.js`. */
object Legal {
    const val TERMS_VERSION = "2026-12-03"
    const val BASE = "https://lockemon.es"
    const val TERMS = "$BASE/condiciones"
    const val PRIVACY = "$BASE/privacidad"
    const val NOTICE = "$BASE/aviso-legal"
    const val COOKIES = "$BASE/cookies"
}
