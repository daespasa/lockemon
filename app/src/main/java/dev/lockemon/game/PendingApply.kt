package dev.lockemon.game

import android.util.AtomicFile
import android.util.Log
import dev.lockemon.data.PendingEdit
import dev.lockemon.data.PocketBaseException
import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.SaveEditor
import dev.lockemon.gen3.SaveFile
import dev.lockemon.nds.Gen4Edition
import dev.lockemon.nds.NdsSaveEditor
import dev.lockemon.nds.NdsSaveFile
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
    sav: AtomicFile, edits: List<PendingEdit>, data: GameData, version: GameVersion = GameVersion.EMERALD_ES, edition: Gen4Edition? = null, write: (ByteArray) -> Unit,
): List<Pair<String, EditResult>> = withContext(Dispatchers.IO) {
    if (edits.isEmpty()) return@withContext emptyList()
    val current = try {
        if (sav.baseFile.exists() || File(sav.baseFile.path + ".bak").exists()) sav.readFully() else null
    } catch (e: IOException) { null } ?: return@withContext emptyList()
    val operations = edits.map { it.edit }
    val out = (if (edition == null) SaveEditor.apply(current, operations, data, version = version)
        else NdsSaveFile.parse(current, edition.game)?.let { NdsSaveEditor.apply(it, operations, edition) })
        ?: return@withContext emptyList()
    var results = out.results
    if (results.any { it == EditResult.Applied }) {
        write(out.sram)
        val back = try {
            val bytes = sav.readFully()
            if (edition == null) SaveFile.parse(bytes, version)?.saveIndex else saveIndex(bytes, edition)
        } catch (e: IOException) { null }
        if (back == null) results = results.map { if (it == EditResult.Applied) EditResult.Failed("write_failed") else it }
    }
    edits.map { it.id }.zip(results)
}

/**
 * Ciclo completo antes de jugar: reintenta las confirmaciones que quedaron sin enviar, aplica las
 * pendientes nuevas y las confirma. Las ya aplicadas se apuntan en `<partida>.acks` hasta que el
 * servidor las confirma, así un fallo de red tras escribir no hace que un regalo se aplique dos veces.
 */
suspend fun syncPending(
    sav: AtomicFile, fetch: suspend () -> List<PendingEdit>, ack: suspend (String, EditResult) -> Unit,
    data: GameData, version: GameVersion = GameVersion.EMERALD_ES, edition: Gen4Edition? = null, write: (ByteArray) -> Unit,
) {
    val ledger = File(sav.baseFile.path + ".acks")
    suspend fun unacked() = withContext(Dispatchers.IO) { if (ledger.exists()) ledger.readLines().filter { it.isNotBlank() }.toSet() else emptySet() }
    suspend fun keep(ids: Set<String>) = withContext(Dispatchers.IO) { if (ids.isEmpty()) ledger.delete() else ledger.writeText(ids.joinToString("\n")) }
    val alreadyApplied = unacked()
    var waiting = alreadyApplied
    for (id in alreadyApplied) {
        try { ack(id, EditResult.Applied) } catch (e: PocketBaseException) { if (e.status != 409) continue }
        waiting = waiting - id
        keep(waiting)
    }
    val results = applyPending(sav, fetch().filter { it.id !in alreadyApplied }, data, version, edition, write)
    waiting = waiting + results.filter { it.second == EditResult.Applied }.map { it.first }
    keep(waiting)
    for ((id, result) in results) {
        ack(id, result)
        if (id in waiting) { waiting = waiting - id; keep(waiting) }
    }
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
