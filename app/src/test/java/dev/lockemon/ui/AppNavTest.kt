package dev.lockemon.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import dev.lockemon.data.AuthRepository
import dev.lockemon.data.Legal
import dev.lockemon.data.LocalDb
import dev.lockemon.data.UploadConflict
import dev.lockemon.game.sram
import dev.lockemon.gen3.GameVersion
import dev.lockemon.gen3.SaveReader
import dev.lockemon.gen3.SaveSummary
import dev.lockemon.push.PushDevice
import dev.lockemon.push.PendingPushRoom
import kotlinx.serialization.json.Json
import kotlinx.coroutines.runBlocking
import dev.lockemon.data.PocketBaseClient
import dev.lockemon.game.LocalGameView
import dev.lockemon.game.pendingSaves
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import dev.lockemon.share.PendingInvite
import java.util.UUID

/** La app entera con un servidor falso; sin el núcleo de mGBA el emulador muestra su marco y el menú de pausa. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppNavTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val server = "https://lockemon-${UUID.randomUUID()}.test"
    private val sha1 = "a".repeat(40)
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val realtime = ByteChannel(autoFlush = true)
    private var joinOk = true
    private var userTerms = Legal.TERMS_VERSION
    @Volatile private var acceptedTerms = 0
    private var roomAdmin = "user1"
    private var roomMode = ""
    private var worldOnly = false
    @Volatile private var joinedWorld = false
    @Volatile private var leftRoom = false
    @Volatile private var realtimeSubscribed = false
    private var emitLeaveEvent = false
    private var cloudSave: ByteArray? = null
    private var testPush: PushDevice? = null
    @Volatile private var pushRegistered = false
    @Volatile private var scheduledPushRetries = 0
    private var failPushRegistration = false
    private var reacts = false
    @Volatile private var ownReaction = false
    @Volatile private var peerReaction = false
    private lateinit var context: Context
    private lateinit var sessions: android.content.SharedPreferences

    private fun page(vararg records: String) =
        """{"items":[${records.joinToString()}],"page":1,"perPage":100,"totalPages":1,"totalItems":${records.size}}"""

    private val engine = {
        MockEngine { request ->
            when (request.url.encodedPath) {
                "/api/collections/push_tokens/records" -> when (request.method) {
                    HttpMethod.Post -> if (failPushRegistration) respond("{}", HttpStatusCode.ServiceUnavailable, json)
                    else { pushRegistered = true; respond("{}", headers = json) }
                    else -> respond(if (pushRegistered) page("""{"id":"pushtoken1"}""") else page(), headers = json)
                }
                "/api/collections/push_tokens/records/pushtoken1" -> {
                    pushRegistered = false
                    respond("", HttpStatusCode.NoContent)
                }
                "/api/collections/users/auth-with-password" -> respond(
                    """{"token":"nuevo","record":{"id":"user1","terms_version":"$userTerms"}}""", headers = json)
                "/api/collections/users/auth-refresh" -> respond(
                    """{"token":"nuevo","record":{"id":"user1","terms_version":"$userTerms"}}""", headers = json)
                "/api/lockemon/account/terms" -> {
                    acceptedTerms++
                    respond("""{"terms_version":"${Legal.TERMS_VERSION}"}""", headers = json)
                }
                "/api/collections/rooms/records" -> {
                    val room = """{"id":"room1","name":"Los Cracks","game":"emerald-es","owner":"user1","admins":["$roomAdmin"],"rom_sha1":"$sha1","graveyard_box":14,"invite_code":"ABC123","mode":"$roomMode"}"""
                    respond(if (leftRoom || (worldOnly && !joinedWorld)) page() else page(room), headers = json)
                }
                "/api/lockemon/world" -> respond("""{"rooms":[{"id":"room1","name":"Los Cracks","emblem":"wave"}]}""", headers = json)
                "/api/lockemon/world/room1/join" -> {
                    joinedWorld = true
                    respond("""{"room":"room1","member":"member1"}""", headers = json)
                }
                "/api/collections/members/records" -> respond(page(
                    """{"id":"member1","user":"user1","badges":0,"expand":{"user":{"name":"Rojo","color":"#3E7A34"}}}"""), headers = json)
                "/api/lockemon/rooms/room1/backup" -> cloudSave?.let {
                    respond(it, headers = headersOf("X-Lockemon-Save-Index", "2"))
                } ?: respond("{}", HttpStatusCode.NotFound, json)
                "/api/lockemon/rooms/room1/leave" -> {
                    leftRoom = true
                    if (emitLeaveEvent) realtime.writeStringUtf8(
                        "event: rooms/room1\n" + """data: {"action":"update","record":{"id":"room1"}}""" + "\n\n",
                    )
                    respond("""{"ok":true}""", headers = json)
                }
                "/api/collections/snapshots/records" -> {
                    val summary = cloudSave?.let { checkNotNull(SaveReader.read(it, GameVersion.EMERALD_ES) { dev.lockemon.gen3.GrowthRate.MEDIUM_FAST }) }
                    respond(if (summary == null) page() else
                        page("""{"id":"snap1","member":"member1","summary":${Json.encodeToString(SaveSummary.serializer(), summary)}}"""), headers = json)
                }
                "/api/collections/events/records" -> {
                    val event = """{"id":"badge1","room":"room1","member":"member1","kind":"badge","payload":{"badge":1},"created":"${java.time.Instant.now()}"}"""
                    respond(if (reacts) page(event) else page(), headers = json)
                }
                "/api/collections/event_reactions/records" -> {
                    val reactions = buildList {
                        if (ownReaction) add("""{"event":"badge1","user":"user1","kind":"fire"}""")
                        if (peerReaction) add("""{"event":"badge1","user":"peer1","kind":"fire"}""")
                    }
                    respond(page(*reactions.toTypedArray()), headers = json)
                }
                "/api/lockemon/events/badge1/react" -> {
                    val body = (request.body as io.ktor.http.content.TextContent).text
                    ownReaction = body.contains("true")
                    respond("""{"active":$ownReaction}""", headers = json)
                }
                "/api/collections/pending_edits/records" -> respond(page(), headers = json)
                // Tiempo real: la conexión queda abierta sin eventos.
                "/api/lockemon/join" -> if (joinOk) respond("""{"room":"room1","member":"member1"}""", headers = json)
                    else respond("{}", HttpStatusCode.NotFound, json)
                "/api/realtime" -> if (request.method == HttpMethod.Post) {
                    if (reacts) {
                        val subscriptions = (request.body as io.ktor.http.content.TextContent).text
                        check("event_reactions/*" in subscriptions && "room1" in subscriptions)
                    }
                    realtimeSubscribed = true
                    respond("{}", headers = json)
                } else respond(realtime, headers = headersOf(HttpHeaders.ContentType, "text/event-stream"))
                else -> respond("{}", HttpStatusCode.NotFound, json)
            }
        }
    }

    @Before
    fun setUp() {
        context = compose.activity.applicationContext
        context.getSharedPreferences("connection", 0).edit().putString("server", server).commit()
        sessions = context.getSharedPreferences("sessions-test", 0)
        sessions.edit().putString("$server/token", "guardado").putString("$server/user", "user1").commit()
        File(context.filesDir, "roms").mkdirs()
        File(context.filesDir, "roms/$sha1.gba").writeBytes(ByteArray(16))
    }

    @After
    fun tearDown() {
        realtime.cancel(null)
        PendingPushRoom.room.value = null
        pendingSaves.clear()
        PendingInvite.code.value = null
    }

    @Test
    fun reactsToAnEventAndCanRemoveItsReaction() {
        reacts = true
        openRoom()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("today")
        val fire = compose.onNodeWithTag("reaction-badge1-fire")
        fire.assertWidthIsAtLeast(44.dp).assertHeightIsAtLeast(44.dp)
        runBlocking { realtime.writeStringUtf8("event: PB_CONNECT\n" + """data: {"clientId":"test"}""" + "\n\n") }
        compose.waitUntil(10_000) { realtimeSubscribed }
        peerReaction = true
        runBlocking {
            realtime.writeStringUtf8("event: event_reactions/*\n" +
                """data: {"action":"create","record":{"id":"reaction1"}}""" + "\n\n")
        }
        fun status(value: String) = SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, value,
        )
        waitFor(status("1 · Sin tu reacción"))
        fire.performClick()
        compose.waitUntil(10_000) { ownReaction }
        waitFor(status("2 · Tu reacción"))
        fire.performClick()
        compose.waitUntil(10_000) { !ownReaction }
        waitFor(status("1 · Sin tu reacción"))
    }

    @Test
    fun notificationIntentOpensRoom() {
        PendingPushRoom.accept(Intent().putExtra("room", "room1"))
        compose.setContent(content())
        waitFor(hasTestTag("tag-code"))
        assertNull(PendingPushRoom.room.value)
    }

    private fun enableTestPush() {
        testPush = object : PushDevice {
            override val available = true
            override fun autoInit(enabled: Boolean) = Unit
            override suspend fun token() = "fake-device"
            override suspend fun invalidate() = Unit
            override fun scheduleRefresh() { scheduledPushRetries++ }
        }
    }

    @Test
    fun failedRegistrationSchedulesRetryEvenWithAnExistingToken() {
        enableTestPush()
        failPushRegistration = true
        openRoom()
        compose.waitUntil(10_000) { scheduledPushRetries == 1 }
        assertFalse(pushRegistered)
    }

    @Test
    fun logoutUnregistersToken() {
        enableTestPush()
        openRoom()
        compose.waitUntil(10_000) { pushRegistered }
        compose.onNodeWithTag("menu-options").performClick()
        compose.onNodeWithTag("option-logout").performScrollTo().performClick()
        compose.onNodeWithTag("choice-0").performClick()
        compose.waitUntil(10_000) { !pushRegistered && sessions.getString("$server/token", null) == null }
    }

    @Test
    fun notificationsOffUnregistersAndOnRegistersAgain() {
        enableTestPush()
        openRoom()
        compose.waitUntil(10_000) { pushRegistered }
        compose.onNodeWithTag("menu-options").performClick()
        val notifications = compose.onNodeWithTag("option-notifications")
        notifications.performScrollTo().performClick()
        compose.waitUntil(10_000) { !pushRegistered }
        notifications.performClick()
        compose.waitUntil(10_000) { pushRegistered }
    }

    @Test
    @Config(sdk = [33])
    fun grantingPushInAndroidSettingsUpdatesRegistrationOnResume() {
        enableTestPush()
        openRoom()
        waitFor(hasTestTag("menu-skip-push"))
        compose.onNodeWithTag("menu-skip-push").performClick()
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.STARTED)
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.waitUntil(10_000) { pushRegistered }
    }

    @Test
    @Config(sdk = [33])
    fun enablingNoticesAgainOffersPermissionAfterSkipping() {
        enableTestPush()
        openRoom()
        waitFor(hasTestTag("menu-skip-push"))
        compose.onNodeWithTag("menu-skip-push").performClick()
        compose.onNodeWithTag("menu-options").performClick()
        val notifications = compose.onNodeWithTag("option-notifications")
        notifications.performScrollTo().performClick()
        waitFor(hasTestTag("option-notifications") and SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "NO",
        ))
        notifications.performClick()
        waitFor(hasTestTag("menu-allow-push"))
        compose.onNodeWithTag("menu-push-settings").assertIsDisplayed()
    }

    private fun followOak(path: String) {
        context.getSharedPreferences("connection", 0).edit().putString("last/$server/user1", "room1").commit()
        compose.setContent(content())
        for (tag in listOf("home-trainer", "oak-replay", "oak-$path", "oak-next", "oak-next")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
        }
    }

    @Test fun oakOpensTheSelectedRoomOnTheRequestedTab() {
        compose.setContent(content())
        for (tag in listOf("home-trainer", "oak-talk", "oak-room-TEAM")) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
        }
        waitFor(hasTestTag("room-room1"))
        compose.onNodeWithTag("room-room1").performScrollTo().performClick()
        waitFor(hasTestTag("oak-room-done"))
        compose.onNodeWithTag("tab-PARTIDA").assertIsSelected()
        compose.onNodeWithTag("oak-room-done").performClick()
        compose.onNodeWithTag("oak-room-done").assertDoesNotExist()
    }

    @Test fun oakCreateOverridesPreviousRoom() {
        followOak("CREATE")
        waitFor(hasText("Pon nombre a tu partida"))
        compose.onNodeWithTag("tag-code").assertDoesNotExist()
    }

    @Test fun oakJoinOpensCodeEntry() {
        followOak("JOIN")
        waitFor(hasText("Introduce el código de invitación"))
    }

    @Test
    fun inviteJoinsWhenLoggedIn() {
        PendingInvite.code.value = "XYZ789"
        compose.setContent(content())
        waitFor(hasTestTag("menu-join-invite"))
        compose.onNodeWithTag("menu-join-invite").performClick()
        waitFor(hasTestTag("tag-code"))
        compose.onNodeWithText("ABC123").assertExists()
        assertEquals(null, PendingInvite.code.value)
    }

    @Test
    fun inviteUnknownCode() {
        joinOk = false
        PendingInvite.code.value = "XYZ789"
        compose.setContent(content())
        waitFor(hasTestTag("menu-join-invite"))
        compose.onNodeWithTag("menu-join-invite").performClick()
        waitFor(hasText("La sala o el código no existe."))
    }

    @Test
    fun inviteWaitsForLogin() {
        sessions.edit().clear().commit()
        PendingInvite.code.value = "XYZ789"
        compose.setContent(content())
        compose.waitForIdle()
        assertEquals("XYZ789", PendingInvite.code.value)
        compose.onNodeWithTag("menu-join-invite").assertDoesNotExist()
    }

    @Test
    fun inviteCanBeDeclined() {
        PendingInvite.code.value = "XYZ789"
        compose.setContent(content())
        waitFor(hasTestTag("menu-skip-invite"))
        compose.onNodeWithTag("menu-skip-invite").performClick()
        compose.waitForIdle()
        assertEquals(null, PendingInvite.code.value)
        compose.onNodeWithTag("tag-code").assertDoesNotExist()
    }

    @Test
    fun uploadConflictOffersRestorationInItsRoom() {
        val queue = LocalDb.open(context).pendingSnapshots()
        runBlocking { queue.markConflict(UploadConflict(server, "user1", "member1")) }
        try {
            openRoom()
            waitFor(hasTestTag("menu-restore-save"))
            compose.onNodeWithTag("menu-restore-save").assertWidthIsAtLeast(44.dp).assertHeightIsAtLeast(44.dp).assertHasClickAction()
            compose.onNodeWithTag("menu-cancel-restore").performClick()
            compose.onNodeWithTag("menu-restore-save").assertDoesNotExist()
        } finally {
            runBlocking { queue.clearConflict(server, "user1", "member1") }
        }
    }

    @Test
    fun cancelingManualRestoreDoesNotSuppressLaterUploadConflict() {
        cloudSave = sram(2)
        openRoom()
        compose.onNodeWithTag("tab-PARTIDA").performClick()
        compose.onNodeWithTag("partida-restore").performClick()
        compose.onNodeWithTag("menu-cancel-restore").performClick()

        val queue = LocalDb.open(context).pendingSnapshots()
        runBlocking { queue.markConflict(UploadConflict(server, "user1", "member1")) }
        try {
            waitFor(hasText(dev.lockemon.data.UPLOAD_CONFLICT_MESSAGE))
            compose.onNodeWithTag("menu-restore-save").assertHasClickAction()
        } finally {
            runBlocking { queue.clearConflict(server, "user1", "member1") }
        }
    }

    @Test
    fun missingLocalSaveRestoresCloudSramBeforeOpeningEmulator() {
        val bytes = sram(2)
        cloudSave = bytes
        val serverKey = UUID.nameUUIDFromBytes(server.toByteArray())
        val save = File(context.filesDir, "saves/$serverKey/member1.sav")
        openRoom()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithTag("menu-play").performClick()
        waitFor(hasTestTag("menu-restore-save"))
        assertFalse(save.exists())
        compose.onNodeWithTag("menu-restore-save").performClick()
        waitFor(hasTestTag("dpad"))
        org.junit.Assert.assertArrayEquals(bytes, save.readBytes())
    }

    @Test
    fun regularMemberLeavesFromOptionsWithoutAnErrorWhenRealtimeNotifies() {
        roomAdmin = "another-user"
        emitLeaveEvent = true
        openRoom()
        runBlocking { realtime.writeStringUtf8("event: PB_CONNECT\n" + """data: {"clientId":"test"}""" + "\n\n") }
        compose.waitUntil(10_000) { realtimeSubscribed }
        compose.onNodeWithTag("menu-options").performClick()
        compose.onNodeWithTag("option-leave-room").performScrollTo().performClick()
        assertFalse(leftRoom)
        compose.onNodeWithTag("menu-confirm-leave-room").assertWidthIsAtLeast(44.dp).assertHeightIsAtLeast(44.dp).performClick()
        waitFor(hasText("EXPLORAR EL MUNDO"))
        compose.onNodeWithTag("room-room1").assertDoesNotExist()
        compose.onNodeWithTag("menu-ok-error").assertDoesNotExist()
    }

    @Test
    fun roomTabsExposeRewardsAndAdminActions() {
        openRoom()
        compose.onNodeWithTag("profile-avatar").assertExists()
        compose.onNodeWithTag("tab-PREMIOS").performClick()
        compose.onNodeWithTag("prize-wheel").assertExists()
        compose.onNodeWithTag("tab-ADMIN").performClick()
        compose.onNodeWithTag("admin-rules").assertExists()
        compose.onNodeWithTag("admin-close").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("member1")
        compose.onNodeWithTag("admin-member-member1").performClick()
        compose.onNodeWithTag("menu-admin-gift-member1").assertExists()
        compose.onNodeWithTag("menu-admin-reset").assertExists()
    }

    @Test
    fun memberCanConsultTheRulesFromPartidaWithoutAdminActions() {
        roomAdmin = "someone-else"
        openRoom()
        compose.onNodeWithTag("tab-ADMIN").assertDoesNotExist()
        compose.onNodeWithTag("tab-PARTIDA").performClick()
        compose.onNodeWithTag("partida-rules").performClick()
        waitFor(hasTestTag("reglamento"))
        compose.onNodeWithText("EDITAR REGLAS").assertDoesNotExist()
        compose.onNodeWithText("REGLAMENTO DEL LOCKE").assertExists()
    }

    @Test
    fun jugarOpensTheEmulatorChosenInOptionsWithoutAnImportedRom() {
        val packageName = "dev.example.gba"
        val component = ComponentName(packageName, "$packageName.Player")
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = ApplicationInfo().apply {
            this.packageName = packageName
            nonLocalizedLabel = "Emulador GBA"
        }
        val info = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                this.packageName = packageName
                name = component.className
                applicationInfo = app
                exported = true
            }
        }
        val packages = shadowOf(context.packageManager)
        packages.addResolveInfoForIntent(launcher, info)
        packages.addResolveInfoForIntent(Intent(launcher).setPackage(packageName), info)
        File(context.filesDir, "roms/$sha1.gba").delete()

        openRoom()
        compose.onNodeWithTag("menu-options").performClick()
        compose.onNodeWithTag("option-emulator").performScrollTo().performClick()
        waitFor(hasTestTag("emulator-other"))
        compose.onNodeWithTag("emulator-other").performClick()
        compose.onNodeWithTag("emulator-$packageName").performClick()
        waitFor(hasTestTag("option-back"))
        compose.onNodeWithTag("option-back").performScrollTo().performClick()
        compose.onNodeWithTag("menu-play").performClick()

        val application = shadowOf(compose.activity.application)
        compose.waitUntil(10_000) { application.peekNextStartedActivity()?.component == component }
        val started = application.nextStartedActivity
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertNull(started.data)
        compose.onNodeWithTag("dpad").assertDoesNotExist()
    }

    @Test
    fun publicRoomOpensFromTheWorldAfterJoining() {
        worldOnly = true
        roomMode = "public"
        compose.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasText("EXPLORAR EL MUNDO"))
        compose.onNodeWithText("EXPLORAR EL MUNDO").performScrollTo().performClick()
        waitFor(hasTestTag("world-room-room1"))
        compose.onNodeWithTag("world-room-room1").performClick()
        compose.onNodeWithTag("world-join").performClick()
        waitFor(hasTestTag("menu-play"))
        org.junit.Assert.assertTrue(joinedWorld)
        compose.onNodeWithTag("tag-code").assertDoesNotExist()
    }

    @Test
    fun soloDiaryHasPlayAndNoInvitationAction() {
        roomMode = "solo"
        openRoom(expectedTag = "menu-play")
        compose.onNodeWithText("Locke en solitario", substring = true).assertExists()
        compose.onNodeWithTag("tag-code").assertDoesNotExist()
    }

    @Test
    fun pilotUserWithoutTermsSeesGate() {
        userTerms = ""
        compose.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("terms-accept"))
        compose.onNodeWithTag("room-room1").assertDoesNotExist()
    }

    @Test
    fun acceptingGateCallsServerAndContinues() {
        userTerms = ""
        compose.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("terms-accept"))
        compose.onNodeWithTag("terms-accept").performClick()
        waitFor(hasTestTag("room-room1"))
        assertEquals(1, acceptedTerms)
    }

    private fun openRoom(expectedTag: String = "tag-code") {
        compose.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("room-room1"))
        compose.onNodeWithTag("room-room1").performClick()
        waitFor(hasTestTag(expectedTag))
    }

    private fun content(): @Composable () -> Unit = {
        CompositionLocalProvider(LocalGameView provides { _, _ -> throw UnsatisfiedLinkError("sin núcleo en las pruebas") }) {
            AppNav({ engine() }, { pb: PocketBaseClient, _: Context -> AuthRepository(pb) { sessions } },
                pushDevice = testPush?.let { device -> { _: Context -> device } })
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        try {
            compose.waitUntil(10_000) { compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            val roots = compose.onAllNodes(isRoot())
            val trees = roots.fetchSemanticsNodes().indices.joinToString("\n") { roots[it].printToString() }
            throw AssertionError("Esperando ${matcher.description}\n$trees", e)
        }
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse("atrás no debe cerrar la app", compose.activity.isFinishing)
    }

    private fun openGame() {
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("room-room1"))
        compose.onNodeWithTag("room-room1").performClick()
        waitFor(hasTestTag("tag-code"))
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithTag("menu-play").performClick()
        waitFor(hasTestTag("dpad"))
    }

    @Test
    fun backNavigatesPauseAndOptionsWithoutLeavingTheGame() {
        compose.setContent(content())
        openGame()
        back()
        compose.onNodeWithText("CONTINUAR").assertExists()
        compose.onNodeWithText("OPCIONES").performClick()
        compose.onNodeWithTag("option-speed").assertExists()
        compose.onNodeWithText("CONTINUAR").assertDoesNotExist()
        back()
        compose.onNodeWithTag("option-speed").assertDoesNotExist()
        compose.onNodeWithText("CONTINUAR").performClick()
        compose.onNodeWithText("CONTINUAR").assertDoesNotExist()
        compose.onNodeWithTag("dpad").assertExists()
        // Atrás en partida vuelve a abrir la pausa, nunca sale del juego.
        back()
        compose.onNodeWithText("CONTINUAR").assertExists()
        compose.onNodeWithTag("dpad").assertExists()
    }

    @Test
    fun recreatingKeepsRoomsAndGame() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("room-room1"))
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("title").assertDoesNotExist()
        waitFor(hasTestTag("room-room1"))

        compose.onNodeWithTag("room-room1").performClick()
        waitFor(hasTestTag("tag-code"))
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("menu")
        compose.onNodeWithTag("menu-play").performClick()
        waitFor(hasTestTag("dpad"))
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("title").assertDoesNotExist()
        waitFor(hasTestTag("dpad"))
        compose.onNodeWithTag("menu-play").assertDoesNotExist()
    }

    @Test
    fun logoutInGameSurvivesRecreationWhileSaving() {
        // Una escritura de la SRAM sin terminar, como al girar el móvil mientras pone «Guardando…».
        val serverKey = UUID.nameUUIDFromBytes(server.toByteArray())
        val write = Job()
        pendingSaves[File(context.filesDir, "saves/$serverKey/member1.sav")] = write
        val restoration = StateRestorationTester(compose)
        restoration.setContent(content())
        openGame()
        back()
        compose.onNodeWithText("OPCIONES").performClick()
        compose.onNodeWithTag("option-logout").performScrollTo().performClick()
        compose.onNodeWithTag("choice-0").performClick() // SÍ
        waitFor(hasText("Guardando la partida…"))
        restoration.emulateSavedInstanceStateRestore()
        waitFor(hasText("Guardando la partida…"))
        compose.onNodeWithTag("dpad").assertExists()
        write.complete()
        compose.waitUntil(10_000) { sessions.getString("$server/token", null) == null }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("dpad").fetchSemanticsNodes().isEmpty() }
        assertNull(sessions.getString("$server/user", null))
    }

    @Test
    fun loginWithDifferentServerKeepsNewClientOpenAndLoadsRooms() {
        android.provider.Settings.Global.putFloat(context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        sessions.edit().clear().commit()
        compose.setContent(content())
        compose.onNodeWithTag("home-friends").performClick()
        waitFor(hasTestTag("dialogBox"))
        compose.onNodeWithTag("dialogBox").performClick() // Intro -> AskAccount
        compose.onNodeWithTag("dialogBox").performClick() // AskAccount -> SÍ / NO
        waitFor(hasTestTag("choice-0"))
        compose.onNodeWithTag("choice-0").performClick() // SÍ
        compose.onNodeWithTag("dialogBox").performClick() // página 1
        compose.onNodeWithTag("dialogBox").performClick() // página 2 -> CredentialsWindow
        waitFor(hasTestTag("email"))
        compose.onNodeWithTag("email").performTextInput("dani@test.local")
        compose.onNodeWithTag("password").performTextInput("lockemon1234")
        compose.onNodeWithTag("advanced").performClick()
        waitFor(hasTestTag("server"))
        compose.onNodeWithTag("server").performTextReplacement("https://otro.test")
        compose.onNodeWithTag("accept").performClick()
        waitFor(hasText("¡Tu aventura está a punto de comenzar!", substring = true))
        compose.onNodeWithTag("dialogBox").performClick()
        waitFor(hasTestTag("room-room1"))
    }
}
