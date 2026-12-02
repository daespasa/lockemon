package dev.lockemon.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun choiceOnlySendsOverrides() {
        assertEquals(
            buildJsonObject { put("preset", "clasico"); putJsonObject("overrides") {} },
            RulesChoice(RulesPreset.CLASICO).toJson(),
        )
        val withLives = RulesChoice(RulesPreset.CLASICO, lives = LivesRule("player", 3)).toJson()
        assertEquals(
            buildJsonObject { put("mode", "player"); put("count", 3) },
            withLives.getValue("overrides").let { it as kotlinx.serialization.json.JsonObject }.getValue("lives"),
        )
    }

    @Test
    fun decodesServerRoom() {
        val room = json.decodeFromString(RoomDto.serializer(), """
            {"id":"r1","name":"Sala","status":"finished","group_lives":2,
             "rules":{"version":1,"preset":"altomando","lives":{"mode":"player","count":3},
                      "levelCap":{"mode":"leader","level":0},"ending":"hall_of_fame"},
             "result":{"reason":"hall_of_fame","winner":"m1",
                       "ranking":[{"member":"m1","place":1,"badges":8,"deaths":2,"playSeconds":3600}]}}
        """.trimIndent())
        assertTrue(room.finished)
        assertEquals("altomando", room.rules?.preset)
        assertEquals(LivesRule("player", 3), room.rules?.lives)
        assertEquals("m1", room.result?.winner)
        assertEquals(1, room.result?.ranking?.single()?.place)
        assertEquals(2, room.groupLives)
    }

    @Test
    fun decodesOldRoomWithoutRules() {
        val room = json.decodeFromString(RoomDto.serializer(), """{"id":"r1","name":"Sala"}""")
        assertNull(room.rules)
        assertNull(room.result)
        assertFalse(room.finished)
    }
}
