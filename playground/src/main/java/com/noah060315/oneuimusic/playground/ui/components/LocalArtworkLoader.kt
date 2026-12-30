package com.noah060315.oneuimusic.playground.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.noah060315.oneuimusic.playground.MockCatalog
import com.noah060315.oneuimusic.playground.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads and caches offline local cover artwork bitmaps so the playground runs with zero
 * network/Coil dependencies while feeding real pixels into CoverColorExtractor and RenderEffect blur.
 */
object LocalArtworkLoader {
    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val imageBitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun getCachedImageBitmap(key: String?): ImageBitmap? {
        if (key.isNullOrBlank()) return null
        return imageBitmapCache[key]
    }

    fun loadBitmap(context: Context, key: String?): Bitmap? {
        if (key.isNullOrBlank()) return null
        bitmapCache[key]?.let { return it }

        val loaded = when (key) {
            MockCatalog.COVER_THE_DOOR -> decodeCoverDrawable(context, R.drawable.cover_the_door)
            MockCatalog.COVER_LOSE_CONTROL -> renderAtmosphericCover(
                bgTop = 0xFF3A0F24.toInt(),
                bgBottom = 0xFF140812.toInt(),
                orb1 = 0xFFD93B58.toInt(),
                orb2 = 0xFFF2B66D.toInt(),
                orb3 = 0xFF91365F.toInt(),
            )
            MockCatalog.COVER_BAD_DREAMS -> renderAtmosphericCover(
                bgTop = 0xFF0E2544.toInt(),
                bgBottom = 0xFF090B1C.toInt(),
                orb1 = 0xFF28B5C9.toInt(),
                orb2 = 0xFF6B4CF6.toInt(),
                orb3 = 0xFF24438F.toInt(),
            )
            else -> null
        }

        if (loaded != null) {
            bitmapCache[key] = loaded
            imageBitmapCache.putIfAbsent(key, loaded.asImageBitmap())
        }
        return loaded
    }

    private fun decodeCoverDrawable(context: Context, resId: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeResource(context.resources, resId, opts) }.getOrNull()
    }

    private fun renderAtmosphericCover(
        bgTop: Int,
        bgBottom: Int,
        orb1: Int,
        orb2: Int,
        orb3: Int,
    ): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.shader = LinearGradient(
            0f,
            0f,
            size.toFloat(),
            size.toFloat(),
            bgTop,
            bgBottom,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

        paint.shader = RadialGradient(
            size * 0.30f,
            size * 0.36f,
            size * 0.62f,
            intArrayOf(orb1, orb1 and 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(size * 0.30f, size * 0.36f, size * 0.62f, paint)

        paint.shader = RadialGradient(
            size * 0.74f,
            size * 0.68f,
            size * 0.56f,
            intArrayOf(orb2, orb2 and 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(size * 0.74f, size * 0.68f, size * 0.56f, paint)

        paint.shader = RadialGradient(
            size * 0.66f,
            size * 0.24f,
            size * 0.44f,
            intArrayOf(orb3, orb3 and 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(size * 0.66f, size * 0.24f, size * 0.44f, paint)

        // Subtle atmospheric concentric ring for visual depth
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = 0x26FFFFFF
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.31f, paint)
        paint.strokeWidth = 1.5f
        paint.color = 0x18FFFFFF
        canvas.drawCircle(size * 0.5f, size * 0.5f, size * 0.40f, paint)

        return bmp
    }
}

@Composable
fun rememberLocalImageBitmap(imageUrl: String?): ImageBitmap? {
    val context = LocalContext.current
    var bitmap by remember(imageUrl) {
        mutableStateOf(LocalArtworkLoader.getCachedImageBitmap(imageUrl))
    }

    LaunchedEffect(imageUrl) {
        if (imageUrl.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        LocalArtworkLoader.getCachedImageBitmap(imageUrl)?.let { cached ->
            bitmap = cached
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            LocalArtworkLoader.loadBitmap(context.applicationContext, imageUrl)?.let {
                LocalArtworkLoader.getCachedImageBitmap(imageUrl) ?: it.asImageBitmap()
            }
        }
        bitmap = loaded
    }

    return bitmap
}
