package dev.lockemon.game

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.*
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.Variable
import dev.lockemon.ui.theme.LockemonTheme
import dev.lockemon.data.LocalGameOptions
import dev.lockemon.data.GameOptions
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal fun Context.canRunCitra() = supportsCitra(
    Build.SUPPORTED_ABIS.firstOrNull(),
    getSystemService(ActivityManager::class.java)?.deviceConfigurationInfo?.reqGlEsVersion ?: 0,
)

private class NoImageSpace(val requiredMiB: Long) : IOException()
private const val MIB = 1024L * 1024
// LibretroDroid owns one global native core. Hold the lease through teardown, including cancellation.
private val citraSession = Mutex()

internal suspend fun withCitraSession(close: () -> Unit, run: suspend () -> Unit) {
    citraSession.withLock {
        try {
            run()
        } finally {
            close()
        }
    }
}

/** Keep libretro's process-global state separate from mGBA and melonDS. */
class ThreeDsActivity : ComponentActivity() {
    private val session = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }
    private val options by lazy {
        GameOptions(sound = intent.getBooleanExtra("sound", true), vibration = intent.getBooleanExtra("vibration", true))
    }
    private var core by mutableStateOf<GLRetroView?>(null)
    private var paused by mutableStateOf(false)
    private var message by mutableStateOf("Comprobando la imagen…")
    private var failed by mutableStateOf(false)
    private val storage by lazy { File(noBackupFilesDir, "3ds") }
    private val image by lazy { citraImage(cacheDir) }
    private val directions = mutableSetOf<Int>()
    private var circle by mutableStateOf(true)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Android returns RESULT_CANCELED to the library if the native process dies.
        setResult(RESULT_OK)
        setContent { LockemonTheme { CompositionLocalProvider(LocalGameOptions provides options) { Player() } } }
        if (!canRunCitra()) return fail("Este móvil necesita ARM64 y OpenGL ES 3.2.")
        lifecycleScope.launch {
            try {
                withCitraSession(::closeSession) {
                    withContext(Dispatchers.IO) { prepare() }
                    startCore()
                    awaitCancellation()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoImageSpace) {
                fail("Necesitas ${e.requiredMiB} MiB libres para preparar este juego.")
            } catch (_: IOException) {
                fail("No se pudo leer la imagen. Comprueba el espacio y el acceso al archivo.")
            } catch (_: DamagedCia) {
                fail("El contenido del CIA no coincide con su huella. Revisa la copia original.")
            } catch (_: IllegalArgumentException) {
                fail("Se necesita un juego base completo y sin cifrar. Puedes usar un emulador externo.")
            } catch (_: SecurityException) {
                fail("Vuelve a vincular el juego para recuperar el acceso.")
            } catch (_: RuntimeException) {
                fail("No se pudo iniciar 3DS en este dispositivo.")
            } catch (_: LinkageError) {
                fail("No se pudo cargar el núcleo de 3DS.")
            }
        }
    }

    // Only count currently free bytes. Evicting other cache files risks deleting active game data.
    @android.annotation.SuppressLint("UsableSpace")
    private suspend fun prepare() {
        val uri = requireNotNull(intent.data)
        require(uri.scheme == "content" && uri.authority != "$packageName.roms")
        val ext = requireNotNull(intent.getStringExtra("extension"))
        val job = currentCoroutineContext()
        val dir = requireNotNull(image.parentFile)
        if (!dir.mkdirs() && !dir.isDirectory) throw IOException("Directorio de juego")
        removeImage()
        val descriptor = contentResolver.openAssetFileDescriptor(uri, "r") ?: throw IOException("Sin acceso")
        descriptor.use {
            it.createInputStream().use { source ->
                val game = ThreeDsImage.read(source, ext, descriptor.length.takeIf { n -> n >= 0 })
                val required = game.length + 256 * MIB
                if (dir.usableSpace < required) throw NoImageSpace(required / MIB + 1)
                var last = -1
                image.outputStream().use { output ->
                    game.copyTo(output) { bytes ->
                        job.ensureActive()
                        val percent = (100 * bytes / game.length).toInt()
                        if (last != percent) {
                            last = percent
                            message = "Preparando 3DS · $percent %"
                        }
                    }
                }
                if (!prepareCitraShaderCache(storage, game.titleId)) {
                    Log.w("ThreeDs", "No se pudo preparar la caché gráfica local")
                }
            }
        }
    }

    private fun startCore() {
        if (!storage.mkdirs() && !storage.isDirectory) throw IOException("No se pudo preparar la partida")
        val view = GLRetroView(this, GLRetroViewData(this).apply {
            coreFilePath = "libcitra_libretro_android.so"
            gameFilePath = image.absolutePath
            systemDirectory = storage.absolutePath
            savesDirectory = storage.absolutePath
            preferLowLatencyAudio = false
            variables = arrayOf(
                Variable("citra_language", "Spanish"),
                // a0483e9 invalidates both caches after an append-only VFS read. Keep hardware rendering.
                Variable("citra_use_hw_shader_cache", "disabled"),
                Variable("citra_layout_option", "Default Top-Bottom Screen"),
                Variable("citra_mouse_touchscreen", "disabled"),
                Variable("citra_touch_touchscreen", "enabled"),
                Variable("citra_use_libretro_save_path", "LibRetro Default"),
            )
        })
        lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
            view.getGLRetroErrors().first()
            fail("Citra no pudo abrir el juego o iniciar los gráficos. Prueba con otra app.")
        }
        view.installNdsTouch(inset = .1f) // 320px touch panel centered below the 400px upper screen.
        session.lifecycle.addObserver(view)
        session.lifecycle.currentState = Lifecycle.State.CREATED
        view.audioEnabled = options.sound
        core = view
        updatePlayback()
    }

    private fun fail(reason: String) {
        failed = true
        message = reason
        updatePlayback()
    }

    private fun updatePlayback() {
        val view = core ?: return
        val playing = !paused && !failed && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && hasResumed
        GamepadInput.target = if (playing) view else null
        if (!playing) resetDirections()
        session.lifecycle.currentState = if (playing) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
    }

    private var hasResumed = false
    override fun onPostResume() {
        super.onPostResume()
        hasResumed = true
        updatePlayback()
    }

    override fun onPause() {
        hasResumed = false
        updatePlayback()
        super.onPause()
    }

    private fun closeSession() {
        try {
            if (core != null) session.lifecycle.currentState = Lifecycle.State.DESTROYED
        } finally {
            GamepadInput.target = null
            core = null
            removeImage()
        }
    }

    private fun removeImage() {
        if (!clearCitraImage(cacheDir)) Log.w("ThreeDs", "No se pudo limpiar la imagen temporal")
    }

    // As in MainActivity, pass unhandled keys back to AndroidX for normal back and volume handling.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent) = GamepadInput.onKey(event) || super.dispatchKeyEvent(event)
    override fun dispatchGenericMotionEvent(event: MotionEvent) = GamepadInput.onMotion(event) || super.dispatchGenericMotionEvent(event)

    private fun resetDirections() {
        directions.forEach { core?.sendKeyEvent(KeyEvent.ACTION_UP, it) }
        directions.clear()
        core?.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, 0f, 0f)
    }

    private fun button(key: Int, down: Boolean) {
        if (key in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (down) directions.add(key) else directions.remove(key)
            if (circle) {
                fun held(code: Int) = if (code in directions) 1f else 0f
                core?.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT,
                    held(KeyEvent.KEYCODE_DPAD_RIGHT) - held(KeyEvent.KEYCODE_DPAD_LEFT),
                    held(KeyEvent.KEYCODE_DPAD_DOWN) - held(KeyEvent.KEYCODE_DPAD_UP))
                return
            }
        }
        core?.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, key)
    }

    @Composable
    private fun Player() {
        val view = core
        if (view == null || failed) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Nintendo 3DS · Citra")
                    Text(message, Modifier.padding(vertical = 16.dp))
                    Button(onClick = { finish() }) { Text(if (failed) "Volver" else "Cancelar") }
                }
            }
            return
        }
        fun pause(value: Boolean) {
            paused = value
            updatePlayback()
        }
        BackHandler { pause(!paused) }
        NdsConsoleShell(::button, { pause(true) }, { resetDirections(); circle = !circle }, circle) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        }
        if (paused) AlertDialog(
            onDismissRequest = { pause(false) },
            title = { Text("3DS en pausa") },
            text = { Text("Guarda dentro del juego antes de salir. Toca ◎ o + para cambiar entre Circle Pad y cruceta.") },
            confirmButton = { TextButton(onClick = { pause(false) }) { Text("Continuar") } },
            dismissButton = { TextButton(onClick = { finish() }) { Text("Salir del juego") } },
        )
    }
}
