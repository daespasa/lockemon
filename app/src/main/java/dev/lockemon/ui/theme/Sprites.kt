package dev.lockemon.ui.theme

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.translate
import dev.lockemon.ui.motion.rememberReducedMotion
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.io.FileNotFoundException
import dev.lockemon.ui.gba.GbaInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HOP_FRAME_MS = 70L

private val spriteCache = object : LruCache<String, ImageBitmap>(4 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}


@Composable
fun PokemonSprite(nationalId: Int, shiny: Boolean = false, sizeDp: Int, silhouette: Color? = null, hop: Boolean = false) {
    val directory = if (shiny) "pokemon-shiny" else "pokemon"
    Sprite("$directory/$nationalId.webp", sizeDp, silhouette?.let { ColorFilter.tint(it) }, hop)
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
private fun spriteBitmap(path: String): State<ImageBitmap?> {
    val assets = LocalContext.current.assets
    val image = remember(path, assets) { mutableStateOf(spriteCache.get(path)) }
    LaunchedEffect(path, assets) {
        image.value = spriteCache.get(path) ?: withContext(Dispatchers.IO) {
            try {
                assets.open("gamedata/sprites/$path").use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()?.also { spriteCache.put(path, it) }
                }
            } catch (_: FileNotFoundException) {
                null
            }
        }
    }
    return image
}

@Composable
private fun Sprite(path: String, sizeDp: Int, filter: ColorFilter? = null, hop: Boolean = false) {
    val bitmap by spriteBitmap(path)
    // Salto de dos fotogramas al tocarlo: sube y baja 3 dp; sin animaciones, se queda quieto.
    val reduced = rememberReducedMotion()
    var taps by remember { mutableIntStateOf(0) }
    var up by remember { mutableStateOf(false) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        up = true; delay(HOP_FRAME_MS); up = false
    }
    val tap = if (hop && !reduced) Modifier.pointerInput(Unit) { detectTapGestures { taps++ } } else Modifier
    Canvas(Modifier.size(sizeDp.dp).then(tap)) {
        bitmap?.let { if (up) translate(top = -3.dp.roundToPx().toFloat()) { drawSprite(it, filter) } else drawSprite(it, filter) }
    }
}

/** Foto de perfil: encuadre del rostro sobre el sprite, con muestreo de vecino más cercano. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun ProfileShortcut(avatar: String, onClick: () -> Unit, active: Boolean = false) {
    val name = avatar.takeIf { it.matches(Regex("[a-z0-9-]+")) } ?: "boy"
    val bitmap by spriteBitmap("trainers/$name.webp")
    val fallback by spriteBitmap("trainers/boy.webp")
    val image = bitmap ?: fallback
    val bounds = remember(image) { image?.let(::portraitSource) }
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) bring.bringIntoView() }
    Box(Modifier.size(44.dp).bringIntoViewRequester(bring).clip(CircleShape).background(Color(0xFFE5D9A6))
        .border(if (active) 3.dp else 2.dp, if (active) Color(0xFF176B57) else GbaInk, CircleShape)
        .testTag("profile-avatar").semantics { contentDescription = "Mi ficha de entrenador" }
        .clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(40.dp)) {
            if (image != null && bounds != null) {
                drawImage(image, srcOffset = bounds.first, srcSize = bounds.second,
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None)
            }
        }
    }
}

private fun portraitSource(image: ImageBitmap): Pair<IntOffset, IntSize> {
    val bitmap = image.asAndroidBitmap()
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val first = pixels.indexOfFirst { it ushr 24 != 0 }
    if (first < 0) return IntOffset.Zero to IntSize(w, h)
    val top = first / w
    val bottom = pixels.indexOfLast { it ushr 24 != 0 } / w
    val side = ((bottom - top + 1) * 0.48f).toInt().coerceIn(1, minOf(w, h))
    val y = (top - side / 12).coerceIn(0, h - side)
    var center = 0
    var count = 0
    for (row in top until (top + side / 2 + 1).coerceAtMost(h)) {
        for (x in 0 until w) {
            if (pixels[row * w + x] ushr 24 != 0) { center += x; count++ }
        }
    }
    val x = ((if (count > 0) center / count else w / 2) - side / 2).coerceIn(0, w - side)
    return IntOffset(x, y) to IntSize(side, side)
}

internal fun DrawScope.drawSprite(image: ImageBitmap, filter: ColorFilter? = null) {
    val scale = minOf(size.width / image.width, size.height / image.height)
    val factor = if (scale >= 1f) scale.toInt().toFloat() else scale
    val target = IntSize((image.width * factor).toInt(), (image.height * factor).toInt())
    drawImage(image, dstSize = target, filterQuality = FilterQuality.None, colorFilter = filter, dstOffset = IntOffset(
        (size.width.toInt() - target.width) / 2, (size.height.toInt() - target.height) / 2,
    ))
}
