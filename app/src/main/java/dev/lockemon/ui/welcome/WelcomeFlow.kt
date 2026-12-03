package dev.lockemon.ui.welcome

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import dev.lockemon.data.PocketBaseException
import java.io.IOException

enum class Avatar(val id: String) { BOY("boy"), GIRL("girl") }

/** Nombre de entrenador de Gen 3: 7 letras como máximo. */
const val TRAINER_NAME_LENGTH = 12

/**
 * Guion de la bienvenida del profesor como máquina de estados pura. Cada transición devuelve el
 * estado siguiente; la contraseña nunca forma parte del estado (no se guarda al girar el móvil).
 * [error] solo tiene valor en [Step.Error]; [createdFor] recuerda la cuenta ya registrada
 * («servidor|correo») para que un reintento tras fallar el inicio de sesión no la registre otra vez.
 */
data class WelcomeFlow(
    val server: String,
    val step: Step = Step.Intro,
    val registering: Boolean = false,
    val avatar: Avatar? = null,
    val name: String = "",
    val email: String = "",
    val error: String? = null,
    val createdFor: String? = null,
    val accepted: Boolean = false,
) {
    enum class Step { Intro, AskAccount, Gender, Name, Credentials, Submitting, Error, EmailTaken, Done }

    fun greeted() = if (step == Step.Intro) copy(step = Step.AskAccount) else this
    fun hasAccount(has: Boolean) = if (step != Step.AskAccount) this
        else copy(step = if (has) Step.Credentials else Step.Gender, registering = !has)
    fun chose(avatar: Avatar) = if (step == Step.Gender) copy(step = Step.Name, avatar = avatar) else this
    fun typing(name: String) = if (step == Step.Name) copy(name = name.take(TRAINER_NAME_LENGTH)) else this
    fun named() = if (step == Step.Name && name.isNotBlank()) copy(step = Step.Credentials, name = name.trim()) else this
    fun edit(email: String = this.email, server: String = this.server) =
        if (step == Step.Credentials) copy(email = email, server = server) else this
    fun accept(value: Boolean) = copy(accepted = value)
    fun submitted() = if (step == Step.Credentials && (!registering || accepted)) copy(step = Step.Submitting) else this
    /** La cuenta se creó: un reintento con el mismo servidor y correo solo inicia sesión. */
    fun created() = copy(createdFor = accountKey)
    val needsRegister get() = registering && createdFor != accountKey
    fun failed(message: String) = if (step == Step.Submitting) copy(step = Step.Error, error = message) else this
    /** Tras un error se vuelve a las credenciales, sin repetir la introducción. */
    fun retry() = if (step == Step.Error) copy(step = Step.Credentials, error = null) else this
    /** El alta dio 400 (el correo ya existe): el profesor propone iniciar sesión. */
    fun emailTaken() = if (step == Step.Submitting) copy(step = Step.EmailTaken) else this
    /** Sí: credenciales de inicio de sesión con el mismo correo. No: vuelve a las del alta. */
    fun loginInstead(yes: Boolean) = if (step != Step.EmailTaken) this
        else copy(step = Step.Credentials, registering = registering && !yes)
    fun succeeded() = if (step == Step.Submitting) copy(step = Step.Done) else this

    /**
     * Botón B / atrás. null = salir a la pantalla de título (desde el saludo o la primera pregunta);
     * durante el envío y la despedida no hace nada; tras un error vuelve a las credenciales.
     */
    fun back(): WelcomeFlow? = when (step) {
        Step.Intro, Step.AskAccount -> null
        Step.Gender -> copy(step = Step.AskAccount)
        Step.Name -> copy(step = Step.Gender)
        Step.Credentials -> copy(step = if (registering) Step.Name else Step.AskAccount)
        Step.Error -> retry()
        Step.EmailTaken -> loginInstead(false)
        Step.Submitting, Step.Done -> this
    }

    private val accountKey get() = "${server.trim().trimEnd('/')}|${email.trim()}"

    companion object {
        /**
         * Estado guardado al girar el móvil o al morir el proceso. La contraseña no está aquí a propósito
         * (decisión de seguridad: el Bundle puede acabar en disco); tras restaurar hay que escribirla otra vez.
         * Un envío a medias vuelve a las credenciales.
         */
        val Saver: Saver<WelcomeFlow, Any> = listSaver(
            save = { listOf(it.server, it.step.name, it.registering, it.avatar?.name, it.name, it.email, it.error, it.createdFor, it.accepted) },
            restore = {
                val step = Step.valueOf(it[1] as String)
                WelcomeFlow(
                    server = it[0] as String,
                    step = if (step == Step.Submitting) Step.Credentials else step,
                    registering = it[2] as Boolean,
                    avatar = (it[3] as String?)?.let(Avatar::valueOf),
                    name = it[4] as String, email = it[5] as String,
                    error = it[6] as String?, createdFor = it[7] as String?, accepted = it[8] as Boolean,
                )
            },
        )
    }
}

/** Lo que dice el profesor cuando falla el alta o el inicio de sesión. */
fun professorSays(e: Throwable, registering: Boolean): String = when {
    e is PocketBaseException && e.status == 429 && registering && e.serverMessage != null -> e.serverMessage
    e is PocketBaseException && e.status == 429 -> "¡Uf, cuántos intentos! Espera unos segundos y probamos otra vez."
    e is PocketBaseException && e.status == 400 && registering && e.isTermsRefusal() -> e.serverMessage!!
    e is PocketBaseException && e.status == 400 && registering ->
        "Hmm… no puedo registrar ese correo. ¿Seguro que no tienes ya una cuenta?"
    e is PocketBaseException && e.status == 400 -> "Hmm… esa contraseña no parece correcta."
    e is PocketBaseException -> "El servidor no me responde bien (código ${e.status}). ¿Lo intentamos otra vez?"
    e is IOException -> "No consigo contactar con el servidor. ¿Lo intentamos otra vez?"
    else -> "Hmm… algo ha salido mal. ¿Lo intentamos otra vez?"
}

/** Comprueba los datos antes de enviarlos; devuelve la frase del profesor o null si son válidos. */
fun checkCredentials(server: String, email: String, password: String, registering: Boolean): String? {
    return when {
        !validServer(server) -> "Hmm… necesito la dirección del servidor. Revísala en Opciones avanzadas."
        !email.trim().contains('@') -> "Hmm… ese correo no parece correcto."
        registering && password.length < 8 -> "Tu contraseña necesita al menos 8 caracteres."
        password.isEmpty() -> "Hmm… te falta la contraseña."
        else -> null
    }
}

/** Dirección http(s) con servidor y sin usuario, consulta ni fragmento. */
fun validServer(server: String): Boolean {
    val address = runCatching { java.net.URI(server.trim()) }.getOrNull() ?: return false
    return address.scheme in setOf("http", "https") && address.host != null &&
        address.userInfo == null && address.query == null && address.fragment == null
}

/** El servidor rechazó el alta por las condiciones, no por el correo. */
fun PocketBaseException.isTermsRefusal() = serverMessage?.contains("condiciones") == true

/** Lo que dice el profesor al enviar el alta sin marcar la casilla. */
const val ACCEPT_FIRST = "Antes, acepta las condiciones."
