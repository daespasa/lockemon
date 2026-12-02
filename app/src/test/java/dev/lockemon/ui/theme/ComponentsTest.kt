package dev.lockemon.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.LayoutDirection
import org.robolectric.RuntimeEnvironment
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ComponentsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun inkButtonHas44dpMinimumTouchTarget() {
        compose.setContent { LockemonTheme { InkButton("Ir", {}) } }
        compose.onNodeWithText("Ir").assertWidthIsAtLeast(44.dp).assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun bookmarksMarkSelected() {
        compose.setContent {
            var selected by remember { mutableIntStateOf(0) }
            LockemonTheme {
                Bookmarks(
                    listOf(Bookmark("Diario", Color.Green), Bookmark("Partida", Color.Blue)),
                    selected, onSelect = { selected = it },
                )
            }
        }
        compose.onNodeWithText("Diario").assertIsSelected()
        compose.onNodeWithText("Partida").assertIsNotSelected().performClick()
        compose.onNodeWithText("Partida").assertIsSelected()
        compose.onNodeWithText("Diario").assertIsNotSelected()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun pokemonSpriteUsesNearestNeighbour() {
        val source = RuntimeEnvironment.getApplication().assets.open("gamedata/sprites/pokemon/1.webp").use {
            BitmapFactory.decodeStream(it).asImageBitmap()
        }
        val scaled = ImageBitmap(source.width * 2, source.height * 2)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(scaled),
            Size(scaled.width.toFloat(), scaled.height.toFloat())) { drawSprite(source) }
        val original = source.toPixelMap()
        val actual = scaled.toPixelMap()
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                assertEquals("Píxel ($x, $y)", original[x / 2, y / 2], actual[x, y])
            }
        }
    }

    @Test
    fun typographyUsesGameFont() {
        val t = LockemonTypography
        listOf(t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineMedium, t.headlineSmall,
            t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall,
        ).forEach { assertEquals(dev.lockemon.ui.gba.EmeraldFont, it.fontFamily) }
    }
}
