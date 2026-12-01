package dev.lockemon.ui.ajustes

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.theme.InkButton

@Composable
fun AjustesScreen(onCredits: () -> Unit, onLogout: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ajustes", style = MaterialTheme.typography.headlineLarge)
        InkButton("Ver créditos", onCredits)
        InkButton("Cerrar sesión", onLogout)
        InkButton("Volver a la sala", onBack)
    }
}
