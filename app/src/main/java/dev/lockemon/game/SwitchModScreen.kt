package dev.lockemon.game

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.gba.*
import kotlinx.coroutines.*

@Composable
internal fun SwitchModScreen(initial: GalarEdition?, paldea: Boolean, exit: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var edition by rememberSaveable { mutableStateOf(initial ?: GalarEdition.SWORD) }
    var seed by rememberSaveable { mutableStateOf(kotlin.random.Random.nextInt(1, Int.MAX_VALUE).toString()) }
    var source by remember { mutableStateOf<Uri?>(null) }
    var mod by remember { mutableStateOf<SwitchMod?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val number = seed.toIntOrNull()?.takeIf { it > 0 }
    fun valid(uri: Uri) = uri.scheme == "content" && !uri.authority.isNullOrBlank() &&
        uri.authority != "${context.packageName}.roms"
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && number != null && !busy) {
            busy = true
            notice = "Comprobando la tabla…"
            scope.launch {
                try {
                    mod = withContext(Dispatchers.IO) {
                        require(valid(uri))
                        requireNotNull(resolver.openInputStream(uri)).use { stream ->
                            if (paldea) PaldeaMod.create(stream, number) else GalarMod.create(stream, number)
                        }
                    }
                    source = uri
                    notice = when (val ready = mod) {
                        is PaldeaMod -> "${ready.changes} encuentros modificados. Huella de entrada · ${ready.fingerprint}. Comparad huella y semilla antes de jugar."
                        else -> "Tres iniciales preparados. Guarda el ZIP para usarlo en tu emulador."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    notice = if (paldea) "Elige la tabla original pokedata_array.bin de Paldea con encuentros compatibles."
                    else "No se pudo leer la tabla original. Elige add_poke.bin de Espada o Escudo sin modificar."
                } finally {
                    busy = false
                }
            }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(if (paldea) "application/octet-stream" else "application/zip")) { target ->
        val ready = mod
        if (target != null && ready == null) notice = "Se perdió la tabla temporal. Descarta el archivo vacío y vuelve a elegir la tabla."
        if (target != null && ready != null && !busy) {
            busy = true
            notice = "Guardando…"
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        require(valid(target) && target != source)
                        // Reject a nonempty document even if the provider returns an alias for the input.
                        requireNotNull(resolver.openAssetFileDescriptor(target, "r")).use { require(it.length == 0L) }
                        requireNotNull(resolver.openOutputStream(target, "wt")).use { output ->
                            when (ready) {
                                is GalarMod -> ready.export(edition, output)
                                is PaldeaMod -> ready.export(output)
                            }
                        }
                    }
                    notice = if (paldea) "Guarda el original aparte. Renombra la copia a pokedata_array.bin antes de empaquetarla."
                    else "ZIP guardado. Extrae la carpeta del título en los mods del emulador y activa Lockemon."
                    mod = null
                    source = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    notice = "No se pudo guardar. Descarta el archivo incompleto y elige otro destino."
                } finally {
                    busy = false
                }
            }
        }
    }
    BackHandler { if (!busy) exit() }
    Column(Modifier.fillMaxSize().background(GbaMenuSky).safeDrawingPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TabCard("RANDOM SWITCH · EN PRUEBAS", Section.TORNEOS.color, Modifier.fillMaxWidth()) {
            if (paldea) {
                Text("Escarlata y Púrpura · Mezcla encuentros de forma base en hábitats compatibles. Conserva niveles y frecuencias.", style = gbaText())
                Text("Elige el pokedata_array.bin original de Paldea. La tabla resultante necesita empaquetado externo. Falta probarla en partida.", style = gbaText())
            } else {
                Text("Espada y Escudo · Cambia los tres iniciales que recibes. La escena muestra los originales. Falta probarlo en partida.", style = gbaText())
                Text("Usa tu tabla original de RomFS en bin/script_event_data/add_poke.bin. Los paquetes NSP, NSZ y XCI no sirven aquí.", style = gbaText())
            }
            Text("Haz una copia de tu partida. Usa el mod en privado.", style = gbaText())
            if (mod != null || busy) Text("Semilla $seed" + if (paldea) "" else " · ${edition.title}", style = gbaText())
            else GbaTextField(seed, {
                if (it.length <= 10 && it.all(Char::isDigit)) { seed = it; notice = "" }
            }, placeholder = "Semilla", contentDescription = "Semilla de Switch",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        if (notice.isNotEmpty()) GbaWindow {
            Text(notice, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText())
        }
        if (mod == null) {
            if (!paldea) RoomAction("EDICIÓN · ${edition.title.uppercase()}", "edition", {
                edition = if (edition == GalarEdition.SWORD) GalarEdition.SHIELD else GalarEdition.SWORD
                notice = ""
            }, Modifier.fillMaxWidth(), enabled = !busy)
            RoomAction("ELEGIR TABLA", "open-gift", { open.launch(arrayOf("*/*")) },
                Modifier.fillMaxWidth(), enabled = number != null && !busy)
        } else {
            RoomAction(if (paldea) "GUARDAR TABLA" else "GUARDAR ZIP", "save-gift", {
                val ready = mod
                if (ready != null) save.launch(if (ready is PaldeaMod) ready.filename else "Lockemon-${edition.title}-$seed.zip")
            },
                Modifier.fillMaxWidth(), enabled = !busy)
            RoomAction("DESCARTAR", "reset-gift", { mod = null; source = null; notice = "" },
                Modifier.fillMaxWidth(), enabled = !busy)
        }
        RoomAction("VOLVER", "back", exit, Modifier.fillMaxWidth(), enabled = !busy)
    }
}
