package dev.lockemon.ui.welcome

import android.provider.Settings
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.lockemon.data.PocketBaseException
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WelcomeScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()
    private var pendingReset: CompletableDeferred<Unit>? = null
    private var loginFailures = 0
    private var registerFailure: Exception? = null
    private var done = 0
    private var exits = 0

    @Before
    fun instantText() {
        // «Quitar animaciones»: texto completo al instante y sin animación de salida.
        Settings.Global.putFloat(ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    private val screen = @androidx.compose.runtime.Composable {
        WelcomeScreen(
            server = "http://127.0.0.1:8090",
            register = { server, email, password, name, avatar ->
                calls += "register $server $email $password $name ${avatar.id}"
                registerFailure?.let { throw it }
            },
            login = { server, email, password ->
                calls += "login $server $email $password"
                if (loginFailures-- > 0) throw PocketBaseException(400)
            },
            resetPassword = { server, email ->
                calls += "reset $server $email"
                pendingReset?.await()
            },
            onDone = { done++ },
            onExit = { exits++ },
        )
    }

    private fun tapDialog() = compose.onNodeWithTag("dialogBox").performClick()
    private fun say(text: String) = compose.onNodeWithText(text).assertExists()
    private fun pressBack() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun toLoginCredentials() {
        tapDialog()
        tapDialog()
        compose.onNodeWithText("SÍ").performClick()
        tapDialog(); tapDialog()
    }

    private fun toName() {
        say("¡Hola! ¡Bienvenido al mundo de los lockes!")
        tapDialog()
        say("¿Ya tienes una cuenta de entrenador?")
        tapDialog()
        compose.onNodeWithText("NO").performClick()
        say("¿Eres chico o chica?")
        tapDialog()
        compose.onNodeWithText("CHICA").performClick()
        say("¿Cómo te llamas?")
        tapDialog()
        for (c in "MAY") compose.onNodeWithTag("key-$c").performClick()
    }

    private fun credentials(email: String, password: String) {
        compose.onNodeWithTag("email").performTextReplacement(email)
        compose.onNodeWithTag("password").performTextReplacement(password)
        compose.onNodeWithTag("accept").performClick()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun passwordResetStaysVisibleAndDisabledWhileRequestIsPending() {
        val response = CompletableDeferred<Unit>()
        pendingReset = response
        compose.setContent(screen)
        toLoginCredentials()
        compose.onNodeWithTag("email").performTextReplacement("may@example.org")
        val reset = compose.onNodeWithTag("password-reset")
        reset.performSemanticsAction(SemanticsActions.RequestFocus)
        reset.performKeyInput { pressKey(Key.ButtonA) }
        reset.assertIsDisplayed().assertIsNotEnabled().assertIsFocused()
        reset.performKeyInput { pressKey(Key.ButtonA) }
        response.complete(Unit)
        reset.assertIsEnabled().assertIsFocused()
        assertEquals(1, calls.size)
    }

    @Test
    fun passwordResetIsAvailableWithoutEnteringPassword() {
        compose.setContent(screen)
        toLoginCredentials()
        compose.onNodeWithTag("email").performTextReplacement("may@example.org")
        compose.onNodeWithTag("password-reset").performClick()
        say("Si existe una cuenta con ese correo, recibirás un enlace para cambiar la contraseña.")
        assertEquals(listOf("reset http://127.0.0.1:8090 may@example.org"), calls)
    }

    @Test
    fun welcomeRegistersWithNameFromKeyboard() {
        compose.setContent(screen)
        toName()
        compose.onNodeWithTag("cmd-2").performClick() // FIN
        say("¡MAY! Apunta tu correo")
        tapDialog(); tapDialog()
        compose.onNodeWithTag("terms").performClick()
        credentials("may@test.local", "secreto123")
        say("¡Muy bien, MAY!")
        assertEquals(listOf(
            "register http://127.0.0.1:8090 may@test.local secreto123 MAY girl",
            "login http://127.0.0.1:8090 may@test.local secreto123",
        ), calls)
        tapDialog()
        say("¡Tu aventura está a punto de comenzar!")
        assertEquals(0, done)
        tapDialog()
        compose.waitForIdle()
        assertEquals(1, done)
    }

    @Test
    fun wrongPasswordShowsProfessorErrorAndRetriesFromCredentials() {
        loginFailures = 1
        compose.setContent(screen)
        toLoginCredentials()
        compose.onNodeWithContentDescription("Correo").assertExists()
        compose.onNodeWithContentDescription("Contraseña").assertExists()
        credentials("ash@test.local", "mala")
        say("Hmm… esa contraseña no parece correcta.")
        tapDialog()
        // De vuelta en las credenciales, sin introducción y con el correo escrito.
        compose.onNodeWithText("¡Hola! ¡Bienvenido al mundo de los lockes!").assertDoesNotExist()
        compose.onNodeWithTag("email").assertTextEquals("ash@test.local")
        credentials("ash@test.local", "buena123")
        say("¡Tu aventura está a punto de comenzar!")
        assertEquals(listOf("login http://127.0.0.1:8090 ash@test.local mala",
            "login http://127.0.0.1:8090 ash@test.local buena123"), calls)
    }

    @Test
    fun rotationKeepsTypedName() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(screen)
        toName()
        compose.onNodeWithTag("keyboardValue").assertTextEquals("M A Y _ _ _ _ _ _ _ _ _")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("keyboardValue").assertTextEquals("M A Y _ _ _ _ _ _ _ _ _")
        compose.onNodeWithTag("cmd-2").performClick()
        say("¡MAY! Apunta tu correo")
    }

    @Test
    fun interruptedSubmitIsRestoredAsCredentialsAndRegistersOnlyOnce() {
        val saver = WelcomeFlow.Saver
        val sending = WelcomeFlow("http://s", WelcomeFlow.Step.Submitting, registering = true, email = "a@b")
        val restored = saver.restore(with(saver) { androidx.compose.runtime.saveable.SaverScope { true }.save(sending) }!!)!!
        assertEquals(WelcomeFlow.Step.Credentials, restored.step)
        val created = restored.submitted().created().failed("x").retry()
        assertEquals(false, created.needsRegister)
        assertEquals(true, created.edit(email = "otro@b").needsRegister)
    }

    @Test
    fun backInErrorRetriesAndBackAtStartReturnsToTitle() {
        loginFailures = 1
        compose.setContent(screen)
        pressBack()
        assertEquals(1, exits)
        toLoginCredentials()
        credentials("ash@test.local", "mala")
        say("Hmm… esa contraseña no parece correcta.")
        pressBack()
        compose.onNodeWithTag("email").assertTextEquals("ash@test.local")
        assertEquals(1, exits)
    }

    @Test
    fun badServerReopensAdvancedOptions() {
        compose.setContent(screen)
        toLoginCredentials()
        compose.onNodeWithTag("server").assertDoesNotExist()
        compose.onNodeWithTag("advanced").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cerradas"))
            .performClick()
        compose.onNodeWithTag("server").performTextReplacement("nada")
        credentials("ash@test.local", "buena123")
        say("Hmm… necesito la dirección del servidor.")
        tapDialog(); tapDialog()
        compose.onNodeWithTag("server").assertTextEquals("nada")
        compose.onNodeWithTag("advanced").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Abiertas"))
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun takenEmailOffersLoginKeepingEmail() {
        registerFailure = PocketBaseException(400)
        compose.setContent(screen)
        toName()
        compose.onNodeWithTag("cmd-2").performClick()
        tapDialog(); tapDialog()
        compose.onNodeWithTag("terms").performClick()
        credentials("may@test.local", "secreto123")
        say("Parece que ya tienes una cuenta.")
        tapDialog(); tapDialog()
        compose.onNodeWithText("SÍ").performClick()
        compose.onNodeWithTag("email").assertTextEquals("may@test.local")
        calls.clear()
        credentials("may@test.local", "secreto123")
        say("¡Tu aventura está a punto de comenzar!")
        assertEquals(listOf("login http://127.0.0.1:8090 may@test.local secreto123"), calls)
    }

    @Test
    fun professorExplainsServerErrors() {
        assertEquals("¡Uf, cuántos intentos! Espera unos segundos y probamos otra vez.", professorSays(PocketBaseException(429), false))
        assertEquals("No consigo contactar con el servidor. ¿Lo intentamos otra vez?", professorSays(IOException(), true))
        assertEquals("Hmm… no puedo registrar ese correo. ¿Seguro que no tienes ya una cuenta?", professorSays(PocketBaseException(400), true))
        assertEquals("Hmm… esa contraseña no parece correcta.", professorSays(PocketBaseException(400), false))
    }

    @Test
    fun termsCheckboxShownOnlyWhenRegistering() {
        compose.setContent(screen)
        toLoginCredentials()
        compose.onNodeWithTag("terms").assertDoesNotExist()
    }

    @Test
    fun registeringShowsCheckboxAndBlocksUntilAccepted() {
        compose.setContent(screen)
        toName()
        compose.onNodeWithTag("cmd-2").performClick()
        tapDialog(); tapDialog()
        compose.onNodeWithTag("terms").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Checkbox))
        credentials("may@test.local", "secreto123")
        say("Antes, acepta las condiciones.")
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun cannotSubmitRegistrationWithoutAccepting() {
        val flow = WelcomeFlow("s", step = WelcomeFlow.Step.Credentials, registering = true)
        assertEquals(WelcomeFlow.Step.Credentials, flow.submitted().step)
        assertEquals(WelcomeFlow.Step.Submitting, flow.accept(true).submitted().step)
    }

    @Test
    fun loginDoesNotNeedAccepting() {
        assertEquals(WelcomeFlow.Step.Submitting, WelcomeFlow("s", step = WelcomeFlow.Step.Credentials).submitted().step)
    }

    @Test
    fun registrationLimitShowsServerMessage() {
        val msg = "Demasiadas cuentas nuevas desde esta conexión. Prueba mañana."
        assertEquals(msg, professorSays(PocketBaseException(429, msg), true))
        assertEquals("Acepta las condiciones para crear la cuenta",
            professorSays(PocketBaseException(400, "Acepta las condiciones para crear la cuenta"), true))
    }

    @Test
    fun trainerNameTwelve() {
        val f = WelcomeFlow("http://s", WelcomeFlow.Step.Name)
        assertEquals("ABCDEFGHIJKL", f.typing("ABCDEFGHIJKLMN").name)
    }

    @Test
    fun spotlightCentered() {
        compose.setContent(screen)
        val spot = compose.onNodeWithTag("spotlight").fetchSemanticsNode().boundsInRoot
        val dialog = compose.onNodeWithTag("dialogBox").fetchSemanticsNode().boundsInRoot
        val gapCenter = dialog.top / 2
        val dp = compose.density.density
        assert(kotlin.math.abs(spot.center.y - gapCenter) < 40 * dp) { "foco en ${spot.center.y}, hueco centrado en $gapCenter" }
    }
}
