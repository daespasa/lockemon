package dev.lockemon

import android.content.Intent
import android.os.Bundle
import dev.lockemon.share.PendingInvite
import dev.lockemon.share.codeFromLink
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.lockemon.game.GamepadInput
import dev.lockemon.ui.AppNav
import dev.lockemon.ui.theme.LockemonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) takeInvite(intent)
        setContent { LockemonTheme { Surface { AppNav() } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeInvite(intent)
    }

    private fun takeInvite(intent: Intent?) {
        codeFromLink(intent?.dataString)?.let { PendingInvite.code.value = it }
    }

    override fun dispatchKeyEvent(event: KeyEvent) = GamepadInput.onKey(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent) =
        GamepadInput.onMotion(event) || super.dispatchGenericMotionEvent(event)
}
