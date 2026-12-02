package dev.lockemon.ui.diario

import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.RegionBox
import dev.lockemon.gen3.SaveSummary

/** La rejilla del juego empieza en la tesela (1, 2) de la imagen del PokéNav (MAPCURSOR_X_MIN/Y_MIN de pret). */
internal fun RegionBox.center() = (x + 1 + w / 2f) to (y + 2 + h / 2f)

/**
 * Centro, en teselas de `hoenn.webp`, de la sección donde guardó el jugador. Interiores y mapas sin sección
 * devuelven [last] (su última posición conocida); sin partida, no hay pin.
 */
internal fun pinTile(summary: SaveSummary?, data: GameData, last: Pair<Float, Float>?): Pair<Float, Float>? {
    summary ?: return null
    return data.regionBox(summary.mapGroup, summary.mapNum)?.center() ?: last
}
