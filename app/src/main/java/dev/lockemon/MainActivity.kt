package dev.lockemon

import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import dev.lockemon.ui.gba.LocalMenuAudio
import dev.lockemon.ui.gba.MenuAudio
import android.os.Bundle
import dev.lockemon.share.PendingInvite
import dev.lockemon.share.codeFromLink
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import dev.lockemon.game.cleanOldMods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.Surface
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.lockemon.game.GamepadInput
import dev.lockemon.push.PendingPushRoom
import dev.lockemon.push.createPushChannel
import dev.lockemon.ui.AppNav
import dev.lockemon.ui.theme.LockemonTheme

class MainActivity : ComponentActivity() {
    private val audio by lazy { MenuAudio(applicationContext) }

    override fun onResume() {
        super.onResume()
        audio.foreground(true)
    }

    override fun onPause() {
        audio.foreground(false)
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        createPushChannel(this)
        if (savedInstanceState == null) takeEntryIntent(intent)
        setContent {
            LaunchedEffect(Unit) { withContext(Dispatchers.IO) { cleanOldMods(cacheDir) } }
            CompositionLocalProvider(LocalMenuAudio provides audio) {
                LockemonTheme { Surface { AppNav() } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeEntryIntent(intent)
    }

    private fun takeEntryIntent(intent: Intent?) {
        PendingPushRoom.accept(intent)
        codeFromLink(intent?.dataString)?.let { PendingInvite.code.value = it }
    }

    // AndroidX restricts its override, but unhandled keys must follow Activity's normal dispatch.
    @android.annotation.SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent) = GamepadInput.onKey(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent) =
        GamepadInput.onMotion(event) || super.dispatchGenericMotionEvent(event)
}
