package dev.lockemon.ui.text

import java.text.Normalizer

private val marks = Regex("\\p{Mn}+")

/** Minúsculas y sin tildes, pero la ñ sigue siendo ñ. */
private fun fold(s: String) = s.lowercase().split('ñ')
    .joinToString("ñ") { Normalizer.normalize(it, Normalizer.Form.NFD).replace(marks, "") }

/** Búsqueda por nombre que ignora mayúsculas y tildes («pocion» encuentra Poción). */
fun matchesSearch(name: String, query: String): Boolean = fold(name).contains(fold(query.trim()))
