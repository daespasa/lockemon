package dev.lockemon.ui.ajustes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.lockemon.data.Legal
import dev.lockemon.data.PocketBaseException
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.welcome.Field
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Abre un enlace legal en el navegador; sin navegador instalado avisa en vez de cerrar la app. */
fun openLegalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No hay navegador para abrir $url", Toast.LENGTH_LONG).show()
    }
}

private const val MENU = 0
private const val PASSWORD = 1
private const val CONFIRM = 2
private const val WORKING = 3

private fun deleteError(e: Exception) = when ((e as? PocketBaseException)?.status) {
    400 -> "La contraseña no es correcta."
    429 -> "Demasiados intentos. Espera unos segundos."
    else -> "No se ha podido borrar la cuenta. Inténtalo de nuevo."
}

/**
 * LEGAL: enlaces a los textos de la web y BORRAR CUENTA (contraseña con el teclado GBA y confirmación).
 * [onDelete] lanza la excepción del servidor si falla; [onDeleted] cierra la sesión.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun LegalScreen(onDelete: suspend (String) -> Unit, onDeleted: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(MENU) }
    // Sin rememberSaveable: la contraseña no debe acabar en el estado guardado.
    var password by remember { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler { if (mode == MENU) onBack() else if (mode != WORKING) { mode = MENU; password = "" } }
    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GbaWindow(modifier = Modifier.fillMaxWidth()) { Text("LEGAL", style = gbaText()) }
        when (mode) {
            MENU -> {
                notice?.let { DialogBox(listOf(it), LocalTextSpeed.current, {}, requestFocusOnStart = false) }
                ChoiceMenu(listOf("AVISO LEGAL", "PRIVACIDAD", "CONDICIONES", "COOKIES", "BORRAR CUENTA", "SALIR"), {
                    when (it) {
                        0 -> openLegalUrl(context, Legal.NOTICE)
                        1 -> openLegalUrl(context, Legal.PRIVACY)
                        2 -> openLegalUrl(context, Legal.TERMS)
                        3 -> openLegalUrl(context, Legal.COOKIES)
                        4 -> { notice = null; mode = PASSWORD }
                        else -> onBack()
                    }
                }, onB = onBack)
            }
            PASSWORD -> {
                notice?.let { DialogBox(listOf(it), LocalTextSpeed.current, {}, requestFocusOnStart = false) }
                    ?: DialogBox(listOf("Escribe tu contraseña para borrar la cuenta."), LocalTextSpeed.current, {},
                        requestFocusOnStart = false)
                Field(password, { password = it }, "delete-password", "Contraseña", KeyboardType.Password, ImeAction.Done,
                    hidden = true, onDone = { if (password.isNotEmpty()) mode = CONFIRM })
                ChoiceMenu(listOf("CONTINUAR", "CANCELAR"), {
                    if (it == 0 && password.isNotEmpty()) mode = CONFIRM else if (it == 1) { mode = MENU; password = "" }
                }, requestFocusOnStart = false)
            }
            CONFIRM -> {
                DialogBox(listOf("Se borrarán tu cuenta y tus partidas. Las salas que lleves pasan a otro jugador."),
                    LocalTextSpeed.current, {}, requestFocusOnStart = false)
                ChoiceMenu(listOf("SÍ", "NO"), {
                    if (it != 0) { mode = MENU; password = "" } else {
                        mode = WORKING
                        scope.launch {
                            try {
                                onDelete(password)
                                onDeleted()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                notice = deleteError(e)
                                mode = if (e is PocketBaseException && e.status == 400) PASSWORD else MENU
                                password = ""
                            }
                        }
                    }
                }, initial = 1)
            }
            else -> DialogBox(listOf("Borrando la cuenta…"), LocalTextSpeed.current, {}, requestFocusOnStart = false)
        }
    }
}

/** Antes de la sala, cuando las condiciones vigentes no están aceptadas: leer, aceptar o cerrar sesión. */
@Composable
fun TermsGate(onAccept: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(GbaMenuSky).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DialogBox(listOf("Hemos actualizado las condiciones y la privacidad. Léelas y acéptalas para seguir jugando. " +
            "Tienes que tener 14 años o más."), LocalTextSpeed.current, {}, requestFocusOnStart = false)
        ChoiceMenu(listOf("LEER CONDICIONES", "LEER PRIVACIDAD", "ACEPTAR", "CERRAR SESIÓN"), {
            when (it) {
                0 -> openLegalUrl(context, Legal.TERMS)
                1 -> openLegalUrl(context, Legal.PRIVACY)
                2 -> onAccept()
                else -> onLogout()
            }
        }, tags = listOf("terms-read", "privacy-read", "terms-accept", "terms-logout"))
    }
}
