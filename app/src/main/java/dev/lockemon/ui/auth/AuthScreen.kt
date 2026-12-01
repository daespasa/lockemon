package dev.lockemon.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.lockemon.ui.theme.InkButton

@Composable
fun AuthScreen(endpoint: String, busy: Boolean, onSubmit: (String, String, String, String?) -> Unit) {
    var server by rememberSaveable { mutableStateOf(endpoint) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var registering by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Diario de entrenador", style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(server, { server = it }, singleLine = true, label = { Text("Servidor") })
        OutlinedTextField(email, { email = it }, singleLine = true, label = { Text("Correo") })
        OutlinedTextField(password, { password = it }, singleLine = true, label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation())
        if (registering) OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Nombre de entrenador") })
        InkButton(if (registering) "Crear cuenta" else "Iniciar sesión",
            { onSubmit(server.trim().trimEnd('/'), email.trim(), password, if (registering) name.trim() else null) },
            primary = true, enabled = !busy && email.isNotBlank() && password.isNotEmpty() && (!registering || name.isNotBlank()))
        TextButton(onClick = { registering = !registering }, enabled = !busy) {
            Text(if (registering) "Ya tengo cuenta" else "Registrarme")
        }
    }
}
