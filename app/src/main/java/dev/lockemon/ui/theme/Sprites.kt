package dev.lockemon.ui.theme

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.FileNotFoundException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val spriteCache = object : LruCache<String, ImageBitmap>(4 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}


@Composable
fun PokemonSprite(nationalId: Int, shiny: Boolean = false, sizeDp: Int, silhouette: Color? = null) {
    val directory = if (shiny) "pokemon-shiny" else "pokemon"
    Sprite("$directory/$nationalId.webp", sizeDp, silhouette?.let { ColorFilter.tint(it) })
}

@Composable
fun ItemSprite(sprite: String, sizeDp: Int) {
    Sprite("items/$sprite.webp", sizeDp)
}

/** Sprite de entrenador de Gen 3 (80×80 px): "oak", "birch", "boy" o "girl". */
@Composable
fun TrainerSprite(name: String, sizeDp: Int) {
    Sprite("trainers/$name.webp", sizeDp)
}

@Composable
private fun Sprite(path: String, sizeDp: Int, filter: ColorFilter? = null) {
    val assets = LocalContext.current.assets
    val bitmap by produceState(spriteCache.get(path), path, assets) {
        value = spriteCache.get(path) ?: withContext(Dispatchers.IO) {
            try {
                assets.open("gamedata/sprites/$path").use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()?.also { spriteCache.put(path, it) }
                }
            } catch (_: FileNotFoundException) {
                null
            }
        }
    }
    Canvas(Modifier.size(sizeDp.dp)) {
        bitmap?.let { drawSprite(it, filter) }
    }
}

internal fun DrawScope.drawSprite(image: ImageBitmap, filter: ColorFilter? = null) {
    val scale = minOf(size.width / image.width, size.height / image.height)
    val factor = if (scale >= 1f) scale.toInt().toFloat() else scale
    val target = IntSize((image.width * factor).toInt(), (image.height * factor).toInt())
    drawImage(image, dstSize = target, filterQuality = FilterQuality.None, colorFilter = filter, dstOffset = IntOffset(
        (size.width.toInt() - target.width) / 2, (size.height.toInt() - target.height) / 2,
    ))
}
