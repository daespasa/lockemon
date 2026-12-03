package dev.lockemon.data

import kotlinx.serialization.Serializable

enum class RoomMode(val id: String) {
    PRIVATE("private"), PUBLIC("public"), SOLO("solo");

    companion object {
        fun from(id: String): RoomMode = entries.firstOrNull { it.id == id } ?: PRIVATE
    }
}

enum class RoomEmblem(val id: String) {
    LEAF("leaf"), FLAME("flame"), WAVE("wave"), STAR("star");

    companion object {
        fun from(id: String): RoomEmblem = entries.firstOrNull { it.id == id } ?: LEAF
    }
}

data class RoomSetup(val name: String, val mode: RoomMode, val emblem: RoomEmblem)

@Serializable
data class WorldRoom(val id: String, val name: String, val emblem: String = "")

@Serializable
data class WorldPage(val rooms: List<WorldRoom>, val next: String? = null)
