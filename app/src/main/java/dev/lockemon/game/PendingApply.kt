package dev.lockemon.game

import android.util.AtomicFile
import android.util.Log
import dev.lockemon.data.PendingEdit
import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.SaveEditor
import dev.lockemon.gen3.SaveFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Aplica las ediciones pendientes a la partida local antes de arrancar el juego (spec 5.2): una sola
 * escritura con [write] (que guarda la copia `.sav.prev`) y una lectura de vuelta para confirmar.
 * Sin partida legible (aún no ha guardado) no se toca nada y las ediciones siguen pendientes.
 */
suspend fun applyPending(
    sav: AtomicFile, edits: List<PendingEdit>, data: GameData, write: (ByteArray) -> Unit,
): List<Pair<String, EditResult>> = withContext(Dispatchers.IO) {
    if (edits.isEmpty()) return@withContext emptyList()
    val current = try {
        if (sav.baseFile.exists() || File(sav.baseFile.path + ".bak").exists()) sav.readFully() else null
    } catch (e: IOException) { null } ?: return@withContext emptyList()
    val out = SaveEditor.apply(current, edits.map { it.edit }, data) ?: return@withContext emptyList()
    var results = out.results
    if (results.any { it == EditResult.Applied }) {
        write(out.sram)
        val back = try { SaveFile.parse(sav.readFully()) } catch (e: IOException) { null }
        if (back == null) results = results.map { if (it == EditResult.Applied) EditResult.Failed("write_failed") else it }
    }
    edits.map { it.id }.zip(results)
}

/** Preparar la partida nunca impide jugar: sin red o con el servidor caído, el juego arranca igual. */
internal suspend fun preparingSave(block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("EmulatorScreen", "No se pudieron preparar las recompensas pendientes", e)
    }
}
