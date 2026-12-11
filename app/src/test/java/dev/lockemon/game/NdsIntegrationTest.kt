package dev.lockemon.game

import android.util.AtomicFile
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import dev.lockemon.data.CloudSave
import dev.lockemon.data.PendingEdit
import dev.lockemon.gen3.EditResult
import dev.lockemon.gen3.GameData
import dev.lockemon.gen3.ItemInfo
import dev.lockemon.gen3.MoveInfo
import dev.lockemon.gen3.SaveEdit
import dev.lockemon.gen3.SpeciesInfo
import dev.lockemon.nds.Gen4Edition
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class NdsIntegrationTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun screensFitAndControlsKeep44DpOutsideTouchScreen() {
        for ((w, h) in listOf(360f to 640f, 640f to 360f, 360f to 360f)) {
            val (screen, controls) = ndsLayout(w, h)
            assertEquals(1.5f, screen.height / screen.width, .01f)
            assertEquals(14, controls.size)
            for (key in controls.values) {
                assertTrue(key.width >= 44 && key.height >= 44)
                assertFalse(key.overlaps(screen))
                assertTrue(key.left >= 0 && key.right <= w && key.top >= 0 && key.bottom <= h)
                assertFalse(controls.values.any { it != key && it.overlaps(key) })
            }
        }
        assertNull(ndsPointer(10f, 20f, 256f, 384f))
        assertEquals(Offset(.5f, .75f), ndsPointer(128f, 288f, 256f, 384f))
        assertNull(ndsPointer(256f, 250f, 256f, 384f))
    }

    @Test fun compactWindowsKeepScreenAndControlsInsideTheirBounds() {
        for ((width, height) in listOf(240f to 540f, 480f to 150f)) {
            val (screen, controls) = ndsLayout(width, height)
            assertTrue(screen.width > 0 && screen.height > 0)
            for (key in controls.values) {
                assertTrue(key.left >= 0 && key.right <= width && key.top >= 0 && key.bottom <= height)
                assertFalse(key.overlaps(screen))
                assertFalse(controls.values.any { it != key && it.overlaps(key) })
            }
        }
    }

    @Test fun draggingAcrossDpadResolvesEightDirectionsWithoutInterceptingScreen() {
        val up = KeyEvent.KEYCODE_DPAD_UP
        val down = KeyEvent.KEYCODE_DPAD_DOWN
        val left = KeyEvent.KEYCODE_DPAD_LEFT
        val right = KeyEvent.KEYCODE_DPAD_RIGHT
        val drag = listOf(
            Offset(-20f, 0f) to setOf(left),
            Offset(-20f, -20f) to setOf(left, up),
            Offset(0f, -20f) to setOf(up),
            Offset(20f, -20f) to setOf(up, right),
            Offset(20f, 0f) to setOf(right),
            Offset(20f, 20f) to setOf(right, down),
            Offset(0f, 20f) to setOf(down),
            Offset(-20f, 20f) to setOf(down, left),
        )
        for ((width, height) in listOf(360f to 640f, 640f to 360f)) {
            val layout = ndsLayout(width, height)
            val centers = layout.controls.entries.associate { it.key.key to it.value.center }
            val center = Offset(centers.getValue(up).x, centers.getValue(left).y)
            assertEquals(emptySet<Int>(), ndsKeysAt(layout, center))
            for ((delta, expected) in drag) assertEquals(expected, ndsKeysAt(layout, center + delta))
            val lowerScreen = Offset(layout.screen.center.x, layout.screen.top + layout.screen.height * .75f)
            assertEquals(emptySet<Int>(), ndsKeysAt(layout, lowerScreen))
        }
    }

    @Test fun physicalXAndYReachRetroPad() {
        assertEquals(KeyEvent.KEYCODE_BUTTON_Y, gamepadKey(KeyEvent.KEYCODE_BUTTON_X, InputDevice.SOURCE_GAMEPAD))
        assertEquals(KeyEvent.KEYCODE_BUTTON_X, gamepadKey(KeyEvent.KEYCODE_BUTTON_Y, InputDevice.SOURCE_GAMEPAD))
    }

    @Test fun nativeNeedsThreeValidPrivateFiles() {
        val system = NdsSystem(folder.newFolder())
        assertFalse(system.ready())
        val bios7 = NdsSystemFile.ARM7
        val invalid = assertThrows(IllegalArgumentException::class.java) {
            system.install(bios7, ByteArray(16385).inputStream())
        }
        assertTrue(invalid.message.orEmpty().contains("16 KiB"))
        assertEquals(emptySet<NdsSystemFile>(), system.installed())
        system.install(bios7, ByteArray(bios7.sizes.min()).inputStream())
        assertEquals(setOf(bios7), system.installed())
        assertFalse(system.ready())
        for (file in NdsSystemFile.entries - bios7) system.install(file, ByteArray(file.sizes.min()).inputStream())
        assertEquals(NdsSystemFile.entries.toSet(), system.installed())
        assertTrue(system.ready())
        assertThrows(IllegalArgumentException::class.java) { system.install(bios7, ByteArray(2).inputStream()) }
        assertTrue(system.ready())
        system.clear()
        assertEquals(emptySet<NdsSystemFile>(), system.installed())
        assertFalse(system.ready())
    }

    @Test fun restoreAndEdit512KiB() = runBlocking {
        val edition = Gen4Edition.PLATINUM
        val sram = platinumSram()
        val file = AtomicFile(folder.newFile())
        restoreCloudSave(file, CloudSave(7, sram), edition)
        assertArrayEquals(sram, file.readFully())
        val noGbaData = object : GameData {
            override fun item(gen3Id: Int): ItemInfo? = null
            override fun move(id: Int): MoveInfo? = null
            override fun ability(id: Int): dev.lockemon.gen3.AbilityInfo? = null
            override fun locationName(mapGroup: Int, mapNum: Int): String? = null
            override fun species(internalId: Int): SpeciesInfo? = null
        }
        val results = applyPending(file, listOf(PendingEdit("gift", SaveEdit.GiveItem(17, 1))), noGbaData,
            edition = edition) { writeSave(file, it, edition = edition) }
        assertEquals(listOf("gift" to EditResult.Applied), results)
        val edited = file.readFully()
        assertEquals(0x80000, edited.size)
        assertEquals(8L, saveIndex(edited, edition))
        assertNull(saveIndex(edited, null))
        assertArrayEquals(sram.copyOfRange(0x40000, 0x80000), edited.copyOfRange(0x40000, 0x80000))
    }

}

internal fun platinumSram(): ByteArray {
    val bytes = ByteArray(0x80000)
    val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val general = 0xcf2c
    for ((id, block) in listOf((0x40000 to general), (0x40000 + general to 0x121e4)).withIndex()) {
        val (start, size) = block
        val footer = start + size - 20
        buffer.putInt(footer, 1).putInt(footer + 4, 7).putInt(footer + 8, size).putInt(footer + 12, 0x20060623)
        buffer.putShort(footer + 16, id.toShort())
        var crc = 65535
        for (i in start until footer) {
            val x = ((crc ushr 8) xor (bytes[i].toInt() and 255)).let { it xor (it ushr 4) }
            crc = ((crc shl 8) xor (x shl 12) xor (x shl 5) xor x) and 65535
        }
        buffer.putShort(footer + 18, crc.toShort())
    }
    return bytes
}
