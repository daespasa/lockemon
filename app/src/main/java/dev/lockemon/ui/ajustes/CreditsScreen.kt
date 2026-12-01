package dev.lockemon.ui.ajustes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.theme.InkButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CreditsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val credits by produceState("") {
        value = withContext(Dispatchers.IO) {
            context.assets.open("gamedata/CREDITS.md").bufferedReader().use { it.readText() }
                .substringAfter('\n').replace("**", "").trim()
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Créditos", style = MaterialTheme.typography.headlineLarge)
        Text(credits)
        Text("Emulación con LibretroDroid y mGBA. Tipografías Pixelify Sans y Lexend.")
        InkButton("Volver a la sala", onBack)
    }
}
