package dev.lockemon.game

import android.net.Uri
import android.util.AtomicFile
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.lockemon.data.ButtonSize
import dev.lockemon.data.Part
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlin.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LocalPlayTest {
    @get:Rule val folder = TemporaryFolder()
    @get:Rule val compose = createComposeRule()

    @Test fun durationAccumulatesAcrossSessions() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("clock", 0)
        val active = androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { if (active.value) SessionDuration(prefs, "game") }
        repeat(2) {
            compose.runOnIdle {
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(60))
                active.value = false
            }
            compose.waitForIdle()
            compose.runOnIdle { active.value = true }
        }
        compose.waitForIdle()
        assertTrue(prefs.getLong("duration:game", 0L) >= 120000L)
    }

    @Test fun lockeTrackingSurvivesRelabelingAndIsScopedToTheGame() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("locke_history", 0)
        val roms = folder.newFolder("roms")
        val games = listOf("c", "d").map {
            val file = File(roms, it.repeat(40) + ".gb").apply { createNewFile() }
            RecentGame(LocalGame(file, "gb"), "Original", nuzlocke = it == "c")
        }
        val first = rememberGame(prefs, emptyList(), games.first())
        rememberGame(prefs, first, games.last())
        assertEquals(games.reversed(), recentGames(folder.root, prefs))
    }

    @Test fun recentGamesMigrateAndKeepTheLastTwelveDistinctFiles() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("history", 0)
        val roms = folder.newFolder("roms")
        val games = (1..13).map {
            val name = it.toString().padStart(40, '0') + ".gb"
            RecentGame(LocalGame(File(roms, name).apply { createNewFile() }, "gb"), "Caos $it")
        }
        prefs.edit().putString("last", games.first().game.record).apply()
        assertEquals(games.first().game, recentGames(folder.root, prefs).single().game)
        prefs.edit().putInt("losses:${games.first().game.record}", 3).apply()
        var recent = emptyList<RecentGame>()
        for (game in games + games.last()) recent = rememberGame(prefs, recent, game)
        assertEquals(games.reversed().take(12), recentGames(folder.root, prefs))
        assertTrue(games.first().game.file.isFile)
        assertFalse(prefs.contains("variant:${games.first().game.record}"))
        assertFalse(prefs.contains("losses:${games.first().game.record}"))
        games.last().game.file.delete()
        assertEquals(games[11], recentGames(folder.root, prefs).first())
    }

    @Test fun favoritesSurviveRotationWithoutChangingContinueOrDeletingSaves() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("pinned", 0)
        val roms = folder.newFolder("roms")
        val games = (1..13).map {
            val file = File(roms, it.toString().padStart(40, '0') + ".gb").apply { createNewFile() }
            RecentGame(LocalGame(file, "gb"), "Caos $it")
        }
        var entries = rememberGame(prefs, emptyList(), games.first())
        val pinned = games.first().game.record
        toggleFavorite(prefs, entries, pinned)
        for (game in games.drop(1)) entries = rememberGame(prefs, entries, game)
        assertEquals(games.reversed(), recentGames(folder.root, prefs))
        val save = games.first().game.save(folder.root)
        save.parentFile!!.mkdirs()
        save.writeText("guardado")
        toggleFavorite(prefs, entries, pinned)
        assertEquals(games.first(), recentGames(folder.root, prefs).last())
        assertFalse(pinned in favorites(prefs))
        assertEquals("guardado", save.readText())
        toggleFavorite(prefs, entries, pinned)
        games.first().game.file.delete()
        val restored = recentGames(folder.root, prefs)
        rememberGame(prefs, restored, games.last())
        assertFalse(pinned in favorites(prefs))
        assertEquals(games.reversed().take(12), recentGames(folder.root, prefs))
        assertEquals(games.last().game.record, prefs.getString("last", null))
        assertEquals("guardado", save.readText())
    }

    @Test fun selectingARecentGameChangesContinueAndLoadsTheRequestedFile() {
        val app = RuntimeEnvironment.getApplication()
        val dir = File(app.filesDir, "roms").apply { mkdirs() }
        val prefs = app.getSharedPreferences("local_play", 0)
        val games = listOf("a", "b").map {
            val file = File(dir, it.repeat(40) + ".gb").apply { createNewFile() }
            RecentGame(LocalGame(file, "gb"), "Original")
        }
        val firstEntry = rememberGame(prefs, emptyList(), games.last())
        rememberGame(prefs, firstEntry, games.first())
        var opened: String? = null
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalGameView provides { _, config ->
                opened = config.gameFilePath
                throw UnsatisfiedLinkError("Sin núcleo en pruebas")
            }) {
                LocalPlay({}, {})
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("style-CLASSIC").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("menu-recent").performScrollTo().performClick()
        compose.onNodeWithTag("favorite-${games.last().game.record}").performScrollTo().performClick()
        compose.onNodeWithText("GB · FAVORITA").assertExists()
        compose.onNodeWithText("VOLVER").performScrollTo().performClick()
        assertEquals(games.first().game.record, prefs.getString("last", null))
        compose.onNodeWithTag("menu-recent").performScrollTo().performClick()
        compose.onNodeWithText(games.last().label).performScrollTo().performClick()
        compose.waitUntil(5000) { opened != null }
        assertEquals(games.last().game.file.absolutePath, opened)
        assertEquals(games.last(), recentGames(app.filesDir, prefs).first())
    }

    @Test fun classicProfilesAreDistinctAfterSerialization() {
        val settings = localPresets.map { ZxSettings.decode(classicSettings(it).toString()) }
        assertEquals(listOf("UNCHANGED", "RANDOM", "RANDOM"), settings.map { it.trainersMod.name })
        assertEquals("RANDOM_FOLLOW_EVOLUTIONS", settings.last().typesMod.name)
        assertEquals("NONE", settings.last().wildPokemonRestrictionMod.name)
    }

    @Test fun classicGamesCannotResolveAnExternalPathOrShareSaves() {
        val root = folder.root
        val roms = folder.newFolder("roms")
        val first = LocalGame(File(roms, "a".repeat(40) + ".gb").apply { createNewFile() }, "gb")
        val second = LocalGame(File(roms, "b".repeat(40) + ".gb").apply { createNewFile() }, "gb")
        assertNotEquals(first.save(root), second.save(root))
        assertEquals(first, LocalGame.restore(root, first.record))
        assertNull(LocalGame.restore(root, "../" + first.record))
        assertNull(LocalGame.restore(root, first.file.name + ":gbc"))
        assertNull(LocalGame.restore(root, "b".repeat(40) + ".nds:ZZZZ"))
    }

    @Test fun classicBackupSurvivesEmptyAndRepeatedReads() {
        val save = AtomicFile(File(folder.root, "classic.sav"))
        val old = ByteArray(32768).apply { this[0x2F2D] = -1 }
        val fresh = old.copyOf(32768 + 48).apply { this[0x2598] = 1; this[0x3523] = -1 }
        writeClassicSave(save, old)
        assertTrue(writeClassicSave(save, fresh))
        assertFalse(writeClassicSave(save, fresh))
        assertFalse(writeClassicSave(save, fresh.copyOf().apply { this[lastIndex] = 1 }))
        for (i in 1..2) assertFalse(writeClassicSave(save, fresh.copyOf().apply { this[0x2600] = i.toByte() }))
        writeClassicSave(save, ByteArray(32768))
        writeClassicSave(save, ByteArray(32768) { -1 })
        writeClassicSave(save, ByteArray(4) { 123 })
        assertContentEquals(fresh, save.readFully())
        assertContentEquals(fresh, readClassicSave(save))
        assertTrue(save.baseFile.delete())
        assertContentEquals(old, readClassicSave(save))
        assertContentEquals(old, File(folder.root, "classic.sav.prev").readBytes())
    }

    @Test fun waitsForStableMainDataEvenIfBothChecksumsPassAndTheClockTicks() = runBlocking {
        val save = AtomicFile(File(folder.root, "red.gb.sav"))
        fun snapshot(n: Int) = ByteArray(32768 + 48).apply {
            this[0x2F2D] = -1
            this[0x2598] = n.toByte()
            this[0x3523] = (-n).toByte()
        }
        val initial = snapshot(1)
        assertTrue(writeClassicSave(save, initial))
        var current = snapshot(2)
        val watcher = SaveWatcher({ current }, seed = initial, classic = true)
        assertNull(watcher.sample())
        current = snapshot(3)
        assertNull(watcher.sample())
        current[current.lastIndex] = 4
        assertTrue(writeClassicSave(save, assertNotNull(watcher.sample())))
        assertContentEquals(current, save.readFully())
        assertContentEquals(initial, File(save.baseFile.path + ".prev").readBytes())
        current[current.lastIndex] = 5
        assertNull(watcher.sample())
    }

    @Test fun validatesRegionalChecksumsAndRecoversFromCorruption() {
        val jp = ByteArray(32768).apply { this[0x2ED6] = -1 }
        assertTrue(jp.validClassicSave(false))
        assertFalse(jp.validClassicSave(true))
        for ((team, sum) in listOf(0x288A to 0x2D69, 0x2865 to 0x2D0D, 0x283E to 0x2D0D, 0x281A to 0x2D0D)) {
            val file = AtomicFile(File(folder.root, "$team.gbc.sav"))
            val bytes = ByteArray(32768).apply {
                this[team] = 1
                this[team + 1] = 25
                this[team + 2] = -1
                this[sum] = 25
                this[sum + 1] = 1
            }
            assertTrue(writeClassicSave(file, bytes))
            val broken = bytes.copyOf().apply { this[0x2009] = 1 }
            assertFalse(writeClassicSave(file, broken))
            file.baseFile.writeBytes(broken)
            assertFailsWith<IOException> { readClassicSave(file) }
            File(file.baseFile.path + ".prev").writeBytes(bytes)
            assertContentEquals(bytes, readClassicSave(file))
            assertContentEquals(broken, file.readFully())
        }
    }

    @Test fun classicGeometryKeepsTenByNineAndDropsShoulderButtons() {
        for (size in listOf(Size(360f, 640f), Size(640f, 360f))) {
            val rects = classicParts(false, size.width, size.height, 1f, ButtonSize.M, gb = true)
            val screen = rects.getValue(Part.SCREEN)
            assertEquals(10f / 9, screen.width / screen.height, .001f)
            assertFalse(Part.L in rects || Part.R in rects)
        }
    }

    @Test fun leftHandedLayoutKeepsVideoAndSwitchesHitTargets() {
        for (ds in listOf(false, true)) {
            val base = classicParts(ds, 390f, 840f, 1f, ButtonSize.M)
            val left = base.leftHanded(390f)
            for (fixed in listOf(Part.SCREEN, Part.L, Part.R, Part.SELECT, Part.START, Part.PAUSE, Part.SPEED)) {
                assertEquals(base.getValue(fixed), left.getValue(fixed))
            }
            assertTrue(left.getValue(Part.A).center.x > left.getValue(Part.B).center.x)
            if (ds) assertTrue(left.getValue(Part.A).center.x > left.getValue(Part.Y).center.x)
            assertTrue(left.getValue(Part.PAD).center.x > left.getValue(Part.A).center.x)
            assertEquals(Part.A, left.hit(left.getValue(Part.A).center, dev.lockemon.data.ConsoleDesign(), false))
        }
    }

    @Test fun classicImporterRejectsUnlistedInputs() = runBlocking {
        val file = folder.newFile("example.gb")
        file.writeBytes(ByteArray(1048576))
        val importer = RomImporter(RuntimeEnvironment.getApplication())
        assertFalse(importer.import(Uri.fromFile(file), null, local = true) is ImportResult.Ok)
        assertFailsWith<IllegalArgumentException> { importer.randomizeClassic(file, 12, "") }
        Unit
    }

    @Test fun localModeOpensBothEditorsAndReturnsWithoutLogin() {
        var exited = false
        compose.setContent { LocalPlay({}, { exited = true }) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("style-CLASSIC").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("style-CLASSIC").assertIsFocused()
        compose.onNodeWithTag("menu-gb").assertDoesNotExist()
        compose.onNodeWithTag("style-NUZLOCKE").performScrollTo().performClick()
        compose.onNodeWithText("Reglas manuales", substring = true).assertExists()
        compose.onNodeWithTag("style-RANDOM").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Semilla").assertDoesNotExist()
        compose.onNodeWithTag("advanced-local").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Semilla").assertExists()
        compose.onNodeWithTag("style-CLASSIC").performScrollTo().performClick()
        compose.onNodeWithTag("menu-gb").assertExists()
        compose.onNodeWithTag("style-RANDOM").performScrollTo().performClick()
        compose.onNodeWithTag("menu-preset").performScrollTo().performClick()
        compose.onNodeWithText("PERFIL · COMPLETO").assertExists()
        for (id in listOf("gb", "nds")) {
            compose.onNodeWithTag("menu-$id").performScrollTo().performClick()
            compose.onNodeWithText("Guardar").assertExists()
            compose.onNodeWithText("Cancelar").performClick()
        }
        compose.onNodeWithTag("menu-back").performScrollTo().performClick()
        assertTrue(exited)
    }
}
