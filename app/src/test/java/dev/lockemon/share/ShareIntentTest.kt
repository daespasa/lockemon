package dev.lockemon.share

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ShareIntentTest {
    /** Se lanza desde el contexto de la aplicación: sin NEW_TASK, Android cierra la app. */
    @Test
    fun chooserStartsInNewTaskWithInviteText() {
        val chooser = shareIntent("PILOTO", "ZX987Q")
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        @Suppress("DEPRECATION")
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(inviteText("PILOTO", "ZX987Q"), inner.getStringExtra(Intent.EXTRA_TEXT))
    }
}
