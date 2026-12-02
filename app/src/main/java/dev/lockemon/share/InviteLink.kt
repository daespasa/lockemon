package dev.lockemon.share

import kotlinx.coroutines.flow.MutableStateFlow

private val LINK = Regex("https://lockemon\\.es/s/([A-HJ-NP-Z2-9]{6})/?", RegexOption.IGNORE_CASE)

/** Código de una invitación `https://lockemon.es/s/<CÓDIGO>`, en mayúsculas; null si no lo es. */
fun codeFromLink(link: String?): String? = link?.trim()?.let { LINK.matchEntire(it) }?.groupValues?.get(1)?.uppercase()

/** Código recibido por un enlace; AppNav se une en cuanto hay sesión y no se está jugando. */
object PendingInvite {
    val code = MutableStateFlow<String?>(null)
}
