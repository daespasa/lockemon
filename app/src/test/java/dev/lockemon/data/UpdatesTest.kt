package dev.lockemon.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class UpdatesTest {
    private var status = HttpStatusCode.OK
    private var requests = 0
    private val pb = PocketBaseClient("https://lockemon.test", MockEngine {
        requests++
        respond("""{"versionCode":3,"versionName":"0.2.0","sha256":"ab","size":10,"notes":""}""", status,
            headersOf("Content-Type", "application/json"))
    })
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("updates-test", 0)
    private var now = 100L * 3_600_000

    private fun release(code: Int) = Release(code, "0.2.$code", "", 0, "")

    @Test
    fun newerOnlyWhenCodeGreater() {
        assertTrue(release(3).isNewerThan(2))
        assertFalse(release(3).isNewerThan(3))
        assertFalse(release(2).isNewerThan(3))
    }

    @Test
    fun checkSkipsWithin12h() = runBlocking {
        val checker = UpdateChecker(pb, prefs, { now }, installedCode = 2)
        assertEquals(3, checker.check(force = false)?.versionCode)
        now += 11 * 3_600_000
        assertNull(checker.check(force = false))
        assertEquals(1, requests)
        now += 2 * 3_600_000
        assertNotNull(checker.check(force = false))
        assertEquals(2, requests)
    }

    @Test
    fun forceChecksAnyway() = runBlocking {
        val checker = UpdateChecker(pb, prefs, { now }, installedCode = 2)
        checker.check(force = false)
        assertNotNull(checker.check(force = true))
        assertEquals(2, requests)
        assertEquals(now, checker.lastCheck)
    }

    @Test
    fun changingServerChecksEvenAfterRecentCheck() = runBlocking {
        UpdateChecker(pb, prefs, { now }, installedCode = 2).check(force = false)
        PocketBaseClient("https://other.lockemon.test", MockEngine {
            respond("{}", HttpStatusCode.NotFound)
        }).use { other ->
            val checker = UpdateChecker(other, prefs, { now }, installedCode = 2)
            assertEquals(0L, checker.lastCheck)
            checker.check(force = false)
            assertEquals(now, checker.lastCheck)
        }
    }

    @Test
    fun sameCodeIsNotOffered() = runBlocking {
        assertNull(UpdateChecker(pb, prefs, { now }, installedCode = 3).check(force = true))
    }

    @Test
    fun latest404IsNull() = runBlocking {
        status = HttpStatusCode.NotFound
        assertNull(pb.latestRelease())
    }

    private fun apk(): Pair<File, String> {
        val file = File.createTempFile("lockemon", ".apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val hex = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        return file to hex
    }

    @Test
    fun wrongHashDeletesFile() {
        val (file, _) = apk()
        assertFalse(verifiedApk(file, "00".repeat(32)))
        assertFalse(file.exists())
    }

    @Test
    fun missingApkThrowsWithoutLeakingSession() {
        val app = RuntimeEnvironment.getApplication()
        org.robolectric.Shadows.shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
        val missing = File(app.cacheDir, "updates/lockemon-9.apk")
        assertThrows(java.io.IOException::class.java) { installApk(app, missing) }
        assertTrue(app.packageManager.packageInstaller.allSessions.isEmpty())
    }

    @Test
    fun rightHashKeepsFile() {
        val (file, hex) = apk()
        assertTrue(verifiedApk(file, hex.uppercase()))
        assertTrue(file.exists())
        file.delete()
    }
}
