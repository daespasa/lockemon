package dev.lockemon.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.lockemon.data.PocketBaseException
import dev.lockemon.ui.title.ImmersiveWhileShown
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.gba.EmeraldFont
import dev.lockemon.ui.theme.TrainerSprite
import dev.lockemon.ui.welcome.WelcomeFlow.Step
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlinx.coroutines.launch

private val Lab = Color(0xFF182030)
private val SpotRing = Color(0xFF586888)
private val Spot = Color(0xFFE8E8D0)
private val Ink = Color(0xFF383838)

/** Sin sala todavía no hay juego: habla Oak. Con varios juegos el profesor dependerá del de la sala. */
private const val PROFESSOR = "oak"

/**
 * Bienvenida del profesor como en la introducción de Gen 3: registro o inicio de sesión.
 * [register] y [login] lanzan la excepción del servidor si fallan; el profesor la cuenta y se
 * reintenta desde las credenciales. [onDone] llega tras la despedida y el fundido; [onExit]
 * vuelve a la pantalla de título (atrás en el saludo o en la primera pregunta).
 */
@Composable
fun WelcomeScreen(
    server: String,
    register: suspend (server: String, email: String, password: String, name: String, avatar: Avatar) -> Unit,
    login: suspend (server: String, email: String, password: String) -> Unit,
    onDone: () -> Unit,
    onExit: () -> Unit,
    resetPassword: (suspend (server: String, email: String) -> Unit)? = null,
) {
    ImmersiveWhileShown()
    var flow by rememberSaveable(stateSaver = WelcomeFlow.Saver) { mutableStateOf(WelcomeFlow(server)) }
    // El diálogo ya terminó y está activa la respuesta (menú, teclado o ventana de credenciales).
    var answering by rememberSaveable { mutableStateOf(false) }
    // La contraseña no va al estado guardado: tras girar el móvil se vuelve a escribir.
    var password by remember { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var resetStatus by remember(flow.step, flow.email, flow.server) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val speed = LocalTextSpeed.current

    fun go(next: WelcomeFlow, answer: Boolean = false) {
        if (next.step != flow.step) answering = answer
        flow = next
    }
    fun requestReset() {
        val reset = resetPassword ?: return
        if (resetting) return
        val server = flow.server.trim().trimEnd('/')
        val email = flow.email.trim()
        if (!validServer(server) || !email.contains('@')) {
            resetStatus = "Revisa el correo y la dirección del servidor."
            return
        }
        resetting = true
        resetStatus = "Solicitando el enlace…"
        scope.launch {
            val message = try {
                reset(server, email)
                "Si existe una cuenta con ese correo, recibirás un enlace para cambiar la contraseña."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "No se pudo solicitar el enlace. Comprueba la conexión o inténtalo más tarde."
            } finally {
                resetting = false
            }
            if (flow.step == Step.Credentials && flow.email.trim() == email && flow.server.trim().trimEnd('/') == server) {
                resetStatus = message
            }
        }
    }

    fun submit() {
        if (flow.step == Step.Credentials && flow.registering && !flow.accepted) {
            go(flow.copy(step = Step.Error, error = ACCEPT_FIRST)); return
        }
        val sending = flow.submitted()
        if (sending.step != Step.Submitting) return
        checkCredentials(sending.server, sending.email, password, sending.needsRegister)?.let {
            go(sending.failed(it)); return
        }
        go(sending)
        val url = sending.server.trim().trimEnd('/')
        val email = sending.email.trim()
        val secret = password
        scope.launch {
            var registering = sending.needsRegister
            try {
                if (registering) {
                    register(url, email, secret, sending.name, sending.avatar ?: Avatar.BOY)
                    flow = flow.created()
                    registering = false
                }
                login(url, email, secret)
                go(flow.succeeded())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                go(if (registering && e is PocketBaseException && e.status == 400 && !e.isTermsRefusal()) flow.emailTaken()
                    else flow.failed(professorSays(e, registering)))
            }
        }
    }

    // Atrás (o B): el paso anterior, ya con su respuesta a la vista; desde el principio, al título.
    fun back() {
        val previous = flow.back()
        if (previous == null) onExit() else go(previous, answer = true)
    }
    BackHandler(onBack = ::back)

    val shrinkToMap = rememberShrinkToMap(leaving, onDone)

    val sprite = when {
        flow.step == Step.Name || flow.step == Step.Done && flow.registering -> flow.avatar?.id ?: PROFESSOR
        else -> PROFESSOR
    }
    val pages: List<String> = when (flow.step) {
        Step.Intro -> listOf("¡Hola! ¡Bienvenido al mundo de los lockes!")
        Step.AskAccount -> listOf("¿Ya tienes una cuenta de entrenador?")
        Step.Gender -> listOf("¿Eres chico o chica?")
        Step.Name -> listOf("¿Cómo te llamas?")
        // Como en Gen 3, cada página cabe en las dos líneas del diálogo.
        Step.Credentials -> if (flow.registering) listOf("¡${flow.name}! Apunta tu correo", "y una contraseña para tu ficha de entrenador.")
            else listOf("¡Me alegro de verte!", "Dime tu correo y tu contraseña.")
        Step.Submitting -> listOf("Un momento…")
        Step.Error -> flow.error.orEmpty().split(Regex("(?<=[.!?])\\s+"))
        Step.EmailTaken -> listOf("Parece que ya tienes una cuenta.", "¿Iniciamos sesión?")
        Step.Done -> listOfNotNull(if (flow.registering) "¡Muy bien, ${flow.name}!" else null, "¡Tu aventura está a punto de comenzar!")
    }
    val onDialogEnd: () -> Unit = when (flow.step) {
        Step.Intro -> { { go(flow.greeted()) } }
        Step.Error -> { { go(flow.retry(), answer = true) } }
        Step.Done -> { { leaving = true } }
        Step.Submitting -> { {} }
        else -> { { answering = true } }
    }
    val fullScreenAnswer = answering && (flow.step == Step.Name || flow.step == Step.Credentials)

    Box(Modifier.fillMaxSize().background(Lab)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    answering && flow.step == Step.Name -> GbaKeyboard(flow.name, TRAINER_NAME_LENGTH,
                        { go(flow.typing(it)) }, { go(flow.named()) })
                    answering && flow.step == Step.Credentials -> CredentialsWindow(
                        flow, password, { password = it }, { email, srv -> flow = flow.edit(email, srv) },
                        { flow = flow.accept(it) }, ::submit, ::back,
                        onReset = if (resetPassword != null && !flow.registering) ::requestReset else null,
                        resetting = resetting, resetStatus = resetStatus)
                    else -> Spotlight(sprite, shrinkToMap.modifier)
                }
                if (answering && flow.step == Step.AskAccount) Box(Modifier.align(Alignment.BottomEnd)) {
                    ChoiceMenu(listOf("SÍ", "NO"), { go(flow.hasAccount(it == 0)) })
                }
                if (answering && flow.step == Step.EmailTaken) Box(Modifier.align(Alignment.BottomEnd)) {
                    ChoiceMenu(listOf("SÍ", "NO"), { go(flow.loginInstead(it == 0), answer = true) })
                }
                if (answering && flow.step == Step.Gender) Box(Modifier.align(Alignment.BottomEnd)) {
                    ChoiceMenu(listOf("CHICO", "CHICA"), { go(flow.chose(if (it == 0) Avatar.BOY else Avatar.GIRL)) })
                }
            }
            if (!fullScreenAnswer) {
                Spacer(Modifier.height(8.dp))
                DialogBox(pages, speed, onDialogEnd, requestFocusOnStart = !answering)
            }
        }
        shrinkToMap.Veil()
    }
}

/** Foco circular del laboratorio con el sprite centrado, a escala entera. */
@Composable
private fun Spotlight(sprite: String, modifier: Modifier) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scale = (with(density) { minOf(maxWidth, maxHeight).toPx() } * 0.7f / 80).toInt().coerceAtLeast(1)
        val sizeDp = with(density) { ceil((80 * scale).toDp().value).toInt() }
        Box(Modifier.size(sizeDp.dp).testTag("spotlight").drawBehind {
            val r = size.minDimension / 2
            drawCircle(SpotRing, r * 1.12f, center)
            drawCircle(Spot, r, center)
            drawOval(SpotRing.copy(alpha = 0.5f), Offset(size.width * 0.2f, size.height * 0.86f),
                androidx.compose.ui.geometry.Size(size.width * 0.6f, size.height * 0.1f))
        }, contentAlignment = Alignment.Center) {
            Box(modifier) { TrainerSprite(sprite, sizeDp) }
        }
    }
}

/** Correo y contraseña con campos reales de Android (teclado, autocompletar) dentro de una ventana GBA. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CredentialsWindow(
    flow: WelcomeFlow, password: String, onPassword: (String) -> Unit,
    onEdit: (email: String, server: String) -> Unit, onAccept: (Boolean) -> Unit,
    onSubmit: () -> Unit, onBack: () -> Unit,
    onReset: (() -> Unit)?, resetting: Boolean, resetStatus: String?,
) {
    // Abierta si la dirección no vale (vacía o tras el error del profesor sobre ella).
    var advanced by rememberSaveable { mutableStateOf(!validServer(flow.server)) }
    GbaWindow(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label("CORREO")
            Field(flow.email, { onEdit(it, flow.server) }, "email", "Correo", KeyboardType.Email, ImeAction.Next,
                autofill = AutofillType.EmailAddress)
            Label("CONTRASEÑA")
            Field(password, onPassword, "password", "Contraseña", KeyboardType.Password, ImeAction.Done,
                autofill = if (flow.registering) AutofillType.NewPassword else AutofillType.Password,
                hidden = true, onDone = onSubmit)
            if (flow.registering) TermsRow(flow.accepted, onAccept)
            onReset?.let {
                GbaButton("¿OLVIDASTE LA CLAVE?", "password-reset", Modifier.fillMaxWidth(), enabled = !resetting, onClick = it)
            }
            resetStatus?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = gbaText()) }
            GbaButton((if (advanced) "▼ " else "▶ ") + "Opciones avanzadas", "advanced",
                Modifier.semantics { stateDescription = if (advanced) "Abiertas" else "Cerradas" }) { advanced = !advanced }
            if (advanced) {
                Label("SERVIDOR")
                Field(flow.server, { onEdit(flow.email, it) }, "server", "Dirección del servidor", KeyboardType.Uri, ImeAction.Done, onDone = onSubmit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GbaButton("ACEPTAR", "accept", onClick = onSubmit)
                GbaButton("VOLVER", "back", onClick = onBack)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Field(
    value: String, onChange: (String) -> Unit, tag: String, label: String, type: KeyboardType, ime: ImeAction,
    autofill: AutofillType? = null, hidden: Boolean = false, onDone: () -> Unit = {},
) {
    val autofillHandle = LocalAutofill.current
    // El nodo vive mientras el campo; el autocompletado llama siempre al último onChange.
    val fill by rememberUpdatedState(onChange)
    val node = remember(autofill) { autofill?.let { AutofillNode(listOf(it), onFill = { value -> fill(value) }) } }
    val tree = LocalAutofillTree.current
    if (node != null) DisposableEffect(node) { tree += node; onDispose { tree.children.remove(node.id) } }
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(fontFamily = EmeraldFont, fontSize = 18.sp, color = Ink),
        cursorBrush = SolidColor(Ink),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag(tag).semantics { contentDescription = label }
            .onGloballyPositioned { node?.boundingBox = it.boundsInWindow() }
            .onFocusChanged {
                if (node == null || autofillHandle == null) return@onFocusChanged
                if (it.isFocused) autofillHandle.requestAutofillForNode(node) else autofillHandle.cancelAutofillForNode(node)
            }
            .drawBehind { drawRect(Ink, Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) }
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

/** Rótulo visible de un campo; TalkBack lee el nombre en el propio campo. */
@Composable
private fun Label(text: String) = Text(text, style = gbaText(), modifier = Modifier.clearAndSetSemantics {})

/** Opción de la ventana: se toca, o se enfoca con la cruceta y se pulsa A. */
@Composable
private fun GbaButton(
    label: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit,
) {
    val activate = { if (enabled) onClick() }
    // El mismo nodo conserva el foco del mando mientras se espera la respuesta.
    Box(modifier.heightIn(min = 44.dp).testTag(tag)
        .semantics { if (!enabled) disabled() }
        .onKeyEvent { e ->
            (e.type == KeyEventType.KeyDown && e.key == Key.ButtonA && e.nativeKeyEvent.repeatCount == 0).also { if (it) activate() }
        }
        .clickable(role = Role.Button, onClick = activate), contentAlignment = Alignment.CenterStart) {
        Text(label, style = gbaText())
    }
}

/** Casilla legal: tocar o A la marca; los enlaces abren la web (también enfocables con la cruceta). */
@Composable
private fun TermsRow(accepted: Boolean, onAccept: (Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    fun open(url: String) = dev.lockemon.ui.ajustes.openLegalUrl(context, url)
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("terms")
        .onKeyEvent { e ->
            (e.type == KeyEventType.KeyDown && e.key == Key.ButtonA && e.nativeKeyEvent.repeatCount == 0).also { if (it) onAccept(!accepted) }
        }
        .toggleable(accepted, role = Role.Checkbox, onValueChange = onAccept),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp).border(2.dp, Ink), contentAlignment = Alignment.Center) {
            if (accepted) Box(Modifier.size(8.dp).background(Ink))
        }
        Spacer(Modifier.width(8.dp))
        Text("Tengo 14 años o más y acepto las condiciones y la privacidad", style = gbaText())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        GbaButton("Leer condiciones", "terms-link") { open(dev.lockemon.data.Legal.TERMS) }
        GbaButton("Leer privacidad", "privacy-link") { open(dev.lockemon.data.Legal.PRIVACY) }
    }
}
