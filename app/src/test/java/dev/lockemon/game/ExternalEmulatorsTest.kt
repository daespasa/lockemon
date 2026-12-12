package dev.lockemon.game

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ExternalEmulatorsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val emulators = ExternalEmulators(context)
    private val packageName = "dev.example.emulator"
    private val component = ComponentName(packageName, "$packageName.Player")

    @Test
    fun opensTheSelectedAppWithReadOnlyAccessToTheRom() {
        val probe = Uri.parse("content://${context.packageName}.roms/roms/probe.gba")
        val type = "application/x-gba-rom"
        register(Intent(Intent.ACTION_VIEW).setDataAndType(probe, type).setPackage(packageName))
        val target = assertNotNull(emulators.target(packageName))
        val rom = File(context.filesDir, "roms/room.gba")
        val intent = emulators.intent(target, rom)
        assertTrue(target.opensRom)
        assertEquals(component, intent.component)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("content", intent.data?.scheme)
        assertEquals("room.gba", intent.data?.lastPathSegment)
        assertEquals(intent.data, intent.clipData?.getItemAt(0)?.uri)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertFalse(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
    }

    @Test
    fun launchesAppsWithoutARomHandlerAndIgnoresMissingPackages() {
        register(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName))
        val target = assertNotNull(emulators.target(packageName))
        assertFalse(target.opensRom)
        val intent = emulators.intent(target)
        assertEquals(component, intent.component)
        assertEquals(Intent.ACTION_MAIN, intent.action)
        assertNull(intent.data)
        assertNull(emulators.target("dev.example.removed"))
    }

    @Test fun grantsOnlyTheSelectedDocumentToItsExplicitHandler() {
        val uri = Uri.parse("content://test.documents/42")
        register(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/octet-stream").setPackage(packageName))
        val target = assertNotNull(emulators.target(packageName, uri))
        val intent = emulators.documentIntent(target, uri)
        assertEquals(component, intent.component)
        assertEquals(uri, intent.data)
        assertEquals(1, intent.clipData?.itemCount)
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv())
        val fallback = emulators.documentIntent(ExternalEmulators.Target(component), uri)
        assertNull(fallback.clipData)
        assertNull(fallback.data)
        assertEquals(0, fallback.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun register(intent: Intent) {
        val app = ApplicationInfo().apply { packageName = this@ExternalEmulatorsTest.packageName }
        val activity = ActivityInfo().apply {
            packageName = this@ExternalEmulatorsTest.packageName
            name = component.className
            exported = true
            applicationInfo = app
        }
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, ResolveInfo().apply { activityInfo = activity })
    }
}
