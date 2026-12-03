package dev.lockemon.ui.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.lockemon.data.Release
import dev.lockemon.ui.gba.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** «hoy, 18:20», «ayer, 9:05» o «28/11, 18:20»; «nunca» si [time] es 0. */
fun lastCheckText(time: Long, now: Long = System.currentTimeMillis()): String {
    if (time <= 0) return "nunca"
    fun day(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.let { it.get(Calendar.YEAR) * 400 + it.get(Calendar.DAY_OF_YEAR) }
    val hour = SimpleDateFormat("H:mm", Locale("es")).format(time)
    return when (day(now) - day(time)) {
        0 -> "hoy, $hour"
        1 -> "ayer, $hour"
        else -> "${SimpleDateFormat("d/M", Locale("es")).format(time)}, $hour"
    }
}

/**
 * OPCIONES → VERSIÓN. [onCheck] pregunta al servidor sin esperar las 12 h; devuelve la versión nueva
 * (el aviso para instalarla lo abre quien llama) o `null`, y lanza si no hay conexión.
 */
@Composable
fun VersionScreen(versionName: String, lastCheck: () -> Long, onCheck: suspend () -> Release?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableLongStateOf(lastCheck()) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) { Text("VERSIÓN", style = gbaText()) }
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("Versión $versionName", style = gbaText())
                Text("Última comprobación: ${lastCheckText(checked)}", style = gbaText())
            }
        }
        notice?.let { DialogBox(listOf(it), LocalTextSpeed.current, {}, requestFocusOnStart = false) }
        ChoiceMenu(listOf("BUSCAR ACTUALIZACIÓN", "SALIR"), {
            if (it != 0) onBack() else if (!checking) {
                checking = true
                notice = "Buscando…"
                scope.launch {
                    notice = try {
                        val release = onCheck()
                        if (release == null) "Tienes la última versión." else "Versión ${release.versionName} descargada."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        "No se ha podido comprobar. Inténtalo más tarde."
                    } finally { checking = false; checked = lastCheck() }
                }
            }
        }, onB = onBack)
    }
}
