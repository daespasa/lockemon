package dev.lockemon.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

@Serializable
enum class Part { SCREEN, PAD, A, B, X, Y, L, R, SELECT, START, SPEED, PAUSE }

@Serializable
enum class Display(val core: String, val title: String, val ratio: Float) {
    STACK("top-bottom", "Apiladas", 2f / 3),
    REVERSE("bottom-top", "Invertidas", 2f / 3),
    SIDE("left-right", "En paralelo", 8f / 3),
    SWAP("right-left", "Táctil izquierda", 8f / 3),
    TOP("top", "Superior", 4f / 3),
    BOTTOM("bottom", "Táctil", 4f / 3),
}

@Serializable
data class Placement(
    val x: Float? = null, val y: Float? = null, val scale: Float = 1f,
    val opacity: Int = 100, val hidden: Boolean = false,
) {
    fun valid() = listOfNotNull(x, y).all { it in 0f..1f } && scale in .25f..10f &&
        opacity in 20..100
}

@Serializable
data class ConsoleDesign(
    val parts: Map<Part, Placement> = emptyMap(),
    val theme: Int = 0,
    val rounded: Boolean = false,
    val display: Display = Display.STACK,
    val stick: Boolean = false,
    val autoHide: Boolean = false,
) {
    operator fun get(part: Part) = parts[part] ?: Placement()
    fun change(part: Part, placement: Placement) = copy(parts = parts + (part to placement))
    fun valid(ds: Boolean) = theme in 0..4 && (ds || display == Display.STACK) &&
        parts.all { (key, p) ->
            p.valid() && (ds || key !in listOf(Part.X, Part.Y)) &&
                (key !in listOf(Part.PAUSE, Part.SCREEN) || (!p.hidden && p.opacity == 100))
        }
}

@Serializable
data class ConsoleProfiles(val active: Int = 0, val slots: Map<Int, ConsoleDesign> = emptyMap()) {
    val current get() = slots[active] ?: ConsoleDesign()
    fun save(design: ConsoleDesign) = copy(slots = slots + (active to design))
    fun valid(ds: Boolean) = active in 0..3 && slots.all { (slot, d) -> slot in 0..3 && d.valid(ds) }
}

@Serializable
data class Consoles(val profiles: Map<String, ConsoleProfiles> = emptyMap()) {
    fun encode() = Json.encodeToString(this)

    companion object {
        fun key(ds: Boolean, wide: Boolean) = (if (ds) "nds" else "gba") + if (wide) "-h" else "-v"
        private val codec = Json { ignoreUnknownKeys = true }
        fun read(raw: String?): Consoles {
            if (raw == null || raw.length > 98304) return Consoles()
            return try {
                val profiles = codec.parseToJsonElement(raw).jsonObject["profiles"]?.jsonObject ?: return Consoles()
                Consoles(buildMap {
                    for (id in listOf("gba-v", "gba-h", "nds-v", "nds-h", "gb-v", "gb-h")) {
                        val value = profiles[id] ?: continue
                        val group = try {
                            codec.decodeFromJsonElement<ConsoleProfiles>(value)
                        } catch (_: IllegalArgumentException) {
                            continue
                        }
                        if (group.valid(id.startsWith("nds"))) put(id, group)
                    }
                })
            } catch (_: IllegalArgumentException) {
                Consoles()
            }
        }
    }
}
