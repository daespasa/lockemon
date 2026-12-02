package dev.lockemon.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lockemon.ui.gba.*
import dev.lockemon.ui.theme.Lexend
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
 * reintenta desde las credenciales. [onDone] llega tras la despedida y el fundido.
 */
@Composable
fun WelcomeScreen(
    server: String,
    register: suspend (server: String, email: String, password: String, name: String, avatar: Avatar) -> Unit,
    login: suspend (server: String, email: String, password: String) -> Unit,
    onDone: () -> Unit,
) {
    var flow by rememberSaveable(stateSaver = WelcomeFlow.Saver) { mutableStateOf(WelcomeFlow(server)) }
    // El diálogo ya terminó y está activa la respuesta (menú, teclado o ventana de credenciales).
    var answering by rememberSaveable { mutableStateOf(false) }
    // La contraseña no va al estado guardado: tras girar el móvil se vuelve a escribir.
    var password by remember { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val speed = LocalTextSpeed.current

    fun go(next: WelcomeFlow, answer: Boolean = false) {
        if (next.step != flow.step) answering = answer
        flow = next
    }
    fun submit() {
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
                go(flow.failed(professorSays(e, registering)))
            }
        }
    }

    // Atrás (o B): el paso anterior, ya con su respuesta a la vista.
    fun back() { flow.back()?.let { go(it, answer = true) } }
    BackHandler(enabled = flow.back() != null && !leaving, onBack = ::back)

    val shrink = remember { Animatable(1f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        if (!reduced) {
            shrink.animateTo(0f, tween(600, easing = LinearEasing))
            fade.animateTo(1f, tween(400, easing = LinearEasing))
        }
        onDone()
    }

    val sprite = when {
        flow.step == Step.Name || flow.step == Step.Done && flow.registering -> flow.avatar?.id ?: PROFESSOR
        else -> PROFESSOR
    }
    val pages: List<String> = when (flow.step) {
        Step.Intro -> listOf("¡Hola! ¡Bienvenido al mundo de los lockes!")
        Step.AskAccount -> listOf("¿Ya tienes una cuenta de entrenador?")
        Step.Gender -> listOf("¿Eres chico o chica?")
        Step.Name -> listOf("¿Cómo te llamas?")
        Step.Credentials -> listOf(if (flow.registering) "¡${flow.name}! Apunta tu correo y una contraseña para tu ficha de entrenador."
            else "¡Me alegro de verte! Dime tu correo y tu contraseña.")
        Step.Submitting -> listOf("Un momento…")
        Step.Error -> listOf(flow.error.orEmpty())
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
                        ::submit, ::back)
                    else -> Spotlight(sprite, Modifier.graphicsLayer {
                        // Encoge a saltos de un octavo, como los sprites de la GBA.
                        val s = ceil(shrink.value * 8) / 8
                        scaleX = s; scaleY = s
                    })
                }
                if (answering && flow.step == Step.AskAccount) Box(Modifier.align(Alignment.BottomEnd)) {
                    ChoiceMenu(listOf("SÍ", "NO"), { go(flow.hasAccount(it == 0)) })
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
        if (fade.value > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black))
    }
}

/** Foco circular del laboratorio con el sprite centrado, a escala entera. */
@Composable
private fun Spotlight(sprite: String, modifier: Modifier) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scale = (with(density) { minOf(maxWidth, maxHeight).toPx() } * 0.7f / 80).toInt().coerceAtLeast(1)
        val sizeDp = with(density) { ceil((80 * scale).toDp().value).toInt() }
        Box(Modifier.size(sizeDp.dp).drawBehind {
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
    onEdit: (email: String, server: String) -> Unit, onSubmit: () -> Unit, onBack: () -> Unit,
) {
    var advanced by rememberSaveable { mutableStateOf(flow.server.isBlank()) }
    GbaWindow(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("CORREO", style = gbaText())
            Field(flow.email, { onEdit(it, flow.server) }, "email", KeyboardType.Email, ImeAction.Next,
                autofill = AutofillType.EmailAddress)
            Text("CONTRASEÑA", style = gbaText())
            Field(password, onPassword, "password", KeyboardType.Password, ImeAction.Done,
                autofill = if (flow.registering) AutofillType.NewPassword else AutofillType.Password,
                hidden = true, onDone = onSubmit)
            GbaButton((if (advanced) "▼ " else "▶ ") + "Opciones avanzadas", "advanced") { advanced = !advanced }
            if (advanced) {
                Text("SERVIDOR", style = gbaText())
                Field(flow.server, { onEdit(flow.email, it) }, "server", KeyboardType.Uri, ImeAction.Done, onDone = onSubmit)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GbaButton("ACEPTAR", "accept", onSubmit)
                GbaButton("VOLVER", "back", onBack)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, tag: String, type: KeyboardType, ime: ImeAction,
    autofill: AutofillType? = null, hidden: Boolean = false, onDone: () -> Unit = {},
) {
    val autofillHandle = LocalAutofill.current
    val node = remember(autofill) { autofill?.let { AutofillNode(listOf(it), onFill = onChange) } }
    val tree = LocalAutofillTree.current
    if (node != null) DisposableEffect(node) { tree += node; onDispose { tree.children.remove(node.id) } }
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(fontFamily = Lexend, fontSize = 18.sp, color = Ink),
        cursorBrush = SolidColor(Ink),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag(tag)
            .onGloballyPositioned { node?.boundingBox = it.boundsInWindow() }
            .onFocusChanged {
                if (node == null || autofillHandle == null) return@onFocusChanged
                if (it.isFocused) autofillHandle.requestAutofillForNode(node) else autofillHandle.cancelAutofillForNode(node)
            }
            .drawBehind { drawRect(Ink, Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx())) }
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

/** Opción de la ventana: se toca, o se enfoca con la cruceta y se pulsa A. */
@Composable
private fun GbaButton(label: String, tag: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).testTag(tag)
        .onKeyEvent { e ->
            (e.type == KeyEventType.KeyDown && e.key == Key.ButtonA && e.nativeKeyEvent.repeatCount == 0).also { if (it) onClick() }
        }
        .clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(label, style = gbaText())
    }
}
