package dev.lockemon.ui.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lockemon.game.EmulatorApp
import dev.lockemon.game.ExternalEmulators
import dev.lockemon.ui.gba.ChoiceMenu
import dev.lockemon.ui.gba.GbaMenuSky
import dev.lockemon.ui.gba.GbaWindow
import dev.lockemon.ui.gba.MenuOption
import dev.lockemon.ui.gba.gbaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun EmulatorPicker(selected: String?, onSelect: (String?) -> Unit, document: android.net.Uri? = null, onBack: () -> Unit) {
    var otherApps by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var emulators by remember(context, document) { mutableStateOf<List<EmulatorApp>?>(null) }
    LaunchedEffect(context, document) {
        emulators = withContext(Dispatchers.IO) { ExternalEmulators(context).installed(document) }
    }
    fun back() {
        if (otherApps) otherApps = false else onBack()
    }
    BackHandler { back() }

    val apps = emulators.orEmpty()
    val choices = buildList {
        if (!otherApps) {
            add(MenuOption(activeLabel(if (document == null) "INTERNO DE LOCKEMON" else "SIN ASIGNAR", selected == null), "internal") { onSelect(null) })
        }
        apps.filter { it.opensRom == !otherApps }.forEach { app ->
            add(MenuOption(activeLabel(app.label, app.packageName == selected), app.packageName) {
                onSelect(app.packageName)
            })
        }
        if (!otherApps && apps.any { !it.opensRom }) {
            add(MenuOption("OTRA APP INSTALADA", "other") { otherApps = true })
        }
        add(MenuOption("VOLVER", "back", ::back))
    }
    Column(
        Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(if (otherApps) "APPS INSTALADAS" else "EMULADOR", style = gbaText())
                Text(
                    if (otherApps) "Elige tu emulador y abre la ROM desde esa app."
                    else if (document != null) "Elige solo una app de confianza. Comprueba el paquete antes de abrir el archivo."
                    else "Con un emulador externo, los guardados y premios de Lockemon quedan aparte.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (selected != null && emulators != null && apps.none { it.packageName == selected }) {
                    Text("La app elegida ya no está disponible.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        key(otherApps) {
            val scroll = rememberScrollState()
            ChoiceMenu(choices.map { it.label }, onChoose = { choices[it].onClick() }, onB = ::back,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(scroll),
                tags = choices.map { "emulator-${it.tag}" }, followCursor = true)
        }
    }
}

private fun activeLabel(label: String, active: Boolean): String = if (active) "$label · ACTIVO" else label
