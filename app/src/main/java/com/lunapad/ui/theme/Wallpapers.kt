package com.lunapad.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lunapad.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Desktop wallpapers. They're original paintings rendered by `tools/wallpapers/render.py` (no photos),
 * bundled as WebP, decoded off the main thread and cached, and decoded small for thumbnails.
 */
@Composable
fun WallpaperView(wallpaper: Wallpaper, modifier: Modifier = Modifier, alignment: Alignment = Alignment.Center) {
    val pane = Luna.colors.pane
    BoxWithConstraints(modifier.background(Brush.verticalGradient(pane))) {
        val res = wallpaper.drawable ?: return@BoxWithConstraints
        // Thumbnails don't need the full-size image.
        val sample = when {
            maxWidth < 120.dp -> 8
            maxWidth < 260.dp -> 4
            else -> 1
        }
        val ctx = LocalContext.current
        val bitmap by produceState(WallpaperCache.peek(res, sample), res, sample) {
            // produceState keeps its old value when the keys change, so always load the new one.
            value = WallpaperCache.peek(res, sample) ?: WallpaperCache.load(ctx, res, sample)
        }
        bitmap?.let { Image(it, null, Modifier.fillMaxSize(), alignment = alignment, contentScale = ContentScale.Crop) }
    }
}

private val Wallpaper.drawable: Int?
    get() = when (this) {
        Wallpaper.Hill -> R.drawable.wp_hill
        Wallpaper.Autumn -> R.drawable.wp_autumn
        Wallpaper.Azure -> R.drawable.wp_azure
        Wallpaper.Night -> R.drawable.wp_night
        Wallpaper.None -> null
    }

private object WallpaperCache {
    private val cache = HashMap<Pair<Int, Int>, ImageBitmap>()

    fun peek(res: Int, sample: Int): ImageBitmap? = synchronized(cache) { cache[res to sample] }

    suspend fun load(ctx: Context, res: Int, sample: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        peek(res, sample) ?: runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(ctx.resources, res, opts).asImageBitmap()
        }.getOrNull()?.also { bmp ->
            synchronized(cache) {
                // Keep at most one full-size wallpaper in memory; thumbnails are tiny.
                if (sample == 1) cache.keys.removeAll { it.second == 1 }
                cache[res to sample] = bmp
            }
        }
    }
}
