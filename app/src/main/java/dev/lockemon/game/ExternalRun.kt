package dev.lockemon.game

import java.security.MessageDigest
import kotlinx.serialization.Serializable

@Serializable
internal enum class Position(val title: String) {
    TEAM("Equipo"), BOX("Caja"), DEAD("Cementerio"), MISSED("Sin captura")
}

@Serializable
internal data class Encounter(val area: String, val name: String, val place: Position)

@Serializable
internal data class ExternalRun(
    val seed: Int,
    val milestones: Int = 0,
    val encounters: List<Encounter> = emptyList(),
    val uniqueNames: Boolean = false,
    val fullTeamReached: Boolean = false,
    val tenSafeReached: Boolean = false,
) {
    val captures get() = encounters.count { it.place != Position.MISSED }
    val survivors get() = encounters.count { it.place == Position.TEAM || it.place == Position.BOX }
    val achievements get() = buildList {
        if (captures > 0) add("Primera captura")
        if (fullTeamReached || !space) add("Equipo completo")
        if (milestones >= 8) add("Ocho hitos")
        if (tenSafeReached || (captures >= 10 && survivors == captures)) add("Diez sin bajas")
    }
    private fun allowed(name: String) = !uniqueNames || encounters.none { it.name.equals(name, ignoreCase = true) }
    val space get() = encounters.count { it.place == Position.TEAM } < 6
    fun record(area: String, name: String): ExternalRun {
        val zone = area.trim()
        require(zone.length in 1..36 && name.trim().length <= 36) { "Escribe la zona y usa nombres de hasta 36 caracteres." }
        require(encounters.none { it.area.equals(zone, ignoreCase = true) }) { "Ya registraste un encuentro en esa zona." }
        require(encounters.size < 512) { "Este diario admite 512 encuentros." }
        require(name.isBlank() || allowed(name.trim())) { "Ese nombre ya figura en tu diario." }
        val place = when {
            name.isBlank() -> Position.MISSED
            space -> Position.TEAM
            else -> Position.BOX
        }
        return copy(encounters = encounters + Encounter(zone, name.trim(), place))
    }

    fun move(index: Int, place: Position): ExternalRun {
        val current = encounters[index]
        require(current.place == Position.TEAM || current.place == Position.BOX)
        require(place != Position.MISSED && (place != Position.TEAM || space))
        return copy(fullTeamReached = fullTeamReached || !space,
            tenSafeReached = tenSafeReached || (captures >= 10 && survivors == captures),
            encounters = encounters.mapIndexed { i, e -> if (i == index) e.copy(place = place) else e })
    }

    fun draw(area: String, input: String): String {
        require(area.isNotBlank()) { "Escribe primero la zona del sorteo." }
        val names = input.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
        require(names.size >= 2 && names.all { it.length <= 36 }) { "Escribe dos o más nombres distintos separados por comas." }
        val candidates = names.filter(::allowed)
        require(candidates.isNotEmpty()) { "Todos los candidatos están repetidos." }
        val bytes = MessageDigest.getInstance("SHA-256").digest("$seed|${area.trim().lowercase()}".toByteArray())
        val index = java.nio.ByteBuffer.wrap(bytes).int.toUInt() % candidates.size.toUInt()
        return candidates[index.toInt()]
    }
}
