package dev.lockemon.benchmark

import android.content.Intent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiarioScrollBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test
    fun scrollFeed() = scrollFeed(nds = false)

    @Test
    fun scrollNdsFeed() = scrollFeed(nds = true)

    private fun scrollFeed(nds: Boolean) = benchmark.measureRepeated(
        packageName = "dev.lockemon.perf",
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        compilationMode = CompilationMode.Partial(),
        setupBlock = {
            killProcess()
            startActivityAndWait(Intent().setClassName(packageName, "dev.lockemon.benchmark.BenchmarkDiarioActivity")
                .putExtra("nds", nds))
            val ready = if (nds) By.text("JUGAR") else By.desc("Mapa de Hoenn")
            check(device.wait(Until.hasObject(ready), 10_000))
        },
    ) {
        val x = device.displayWidth / 2
        val top = device.displayHeight / 3
        val bottom = device.displayHeight * 3 / 4
        repeat(3) {
            device.swipe(x, bottom, x, top, 24)
            device.waitForIdle()
        }
    }
}
