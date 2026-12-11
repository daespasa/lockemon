package dev.lockemon.baselineprofile

import android.content.Intent
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val profile = BaselineProfileRule()

    @Test
    fun startup() = profile.collect(packageName = "dev.lockemon.profile", includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun diario() = profile.collect(packageName = "dev.lockemon.profile") {
        startActivityAndWait(Intent().setClassName(packageName, "dev.lockemon.benchmark.BenchmarkDiarioActivity"))
        check(device.wait(Until.hasObject(By.desc("Mapa de Hoenn")), 10_000))
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 3, 24)
        device.waitForIdle()
        val partida = device.wait(Until.findObject(By.text("PARTIDA")), 10_000)
        checkNotNull(partida).click()
        device.waitForIdle()
    }
}
