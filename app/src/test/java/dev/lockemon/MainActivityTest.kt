package dev.lockemon

import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MainActivityTest {
    /**
     * Girar el móvil o cambiar a modo oscuro no recrea la actividad: el emulador sigue en marcha.
     * Se lee la declaración del manifiesto sin arrancar la actividad, porque la animación
     * infinita del título no deja que Robolectric termine.
     */
    @Test
    fun rotationAndDarkModeDoNotRecreateTheActivity() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)
        val needed = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_SCREEN_LAYOUT or
            ActivityInfo.CONFIG_UI_MODE or ActivityInfo.CONFIG_DENSITY
        assertEquals(needed, info.configChanges and needed)
    }
}
