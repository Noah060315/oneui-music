package com.noah060315.oneuimusic.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.roundToInt

/**
 * Pure JVM-testable 3-pass separable box blur approximating a Gaussian blur on ARGB pixels.
 * Clamps edge coordinates cleanly and preserves alpha and uniform solid colors identically.
 */
fun boxBlurArgbPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
): IntArray {
    if (width <= 0 || height <= 0 || radius <= 0 || pixels.size < width * height) {
        return pixels.copyOf()
    }
    val total = width * height
    var src = pixels.copyOf(total)
    var dst = IntArray(total)
    val kernelSize = radius * 2 + 1

    repeat(3) {
        // Horizontal pass
        for (y in 0 until height) {
            val rowOff = y * width
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -radius..radius) {
                val px = src[rowOff + k.coerceIn(0, width - 1)]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until width) {
                dst[rowOff + x] = ((aSum / kernelSize) shl 24) or
                    ((rSum / kernelSize) shl 16) or
                    ((gSum / kernelSize) shl 8) or
                    (bSum / kernelSize)

                val outX = (x - radius).coerceIn(0, width - 1)
                val inX = (x + radius + 1).coerceIn(0, width - 1)
                val outPx = src[rowOff + outX]
                val inPx = src[rowOff + inX]

                aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }

        // Swap for vertical pass
        val tmp = src
        src = dst
        dst = tmp

        // Vertical pass
        for (x in 0 until width) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -radius..radius) {
                val px = src[k.coerceIn(0, height - 1) * width + x]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] = ((aSum / kernelSize) shl 24) or
                    ((rSum / kernelSize) shl 16) or
                    ((gSum / kernelSize) shl 8) or
                    (bSum / kernelSize)

                val outY = (y - radius).coerceIn(0, height - 1)
                val inY = (y + radius + 1).coerceIn(0, height - 1)
                val outPx = src[outY * width + x]
                val inPx = src[inY * width + x]

                aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                bSum += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }

        val tmp2 = src
        src = dst
        dst = tmp2
    }

    return src
}

object WidgetBlurredArtRenderer {

    @Volatile
    private var cachedFrostShader: BitmapShader? = null

    private fun getFrostGrainShader(): BitmapShader {
        cachedFrostShader?.let { return it }
        val size = 128
        val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x51F2A7C3
        for (i in pixels.indices) {
            // Fast deterministic LCG noise for organic satin-etched frosted texture
            seed = seed * 1664525 + 1013904223
            val r1 = (seed ushr 24) and 0xFF
            seed = seed * 1664525 + 1013904223
            val r2 = (seed ushr 24) and 0xFF
            val lum = (r1 + r2) / 2
            val alpha = if (lum > 128) ((lum - 128) * 18 / 127) else 0
            val rgb = if (lum > 128) 0x00FFFFFF else 0x00000000
            val finalAlpha = if (lum > 128) alpha else ((128 - lum) * 12 / 128)
            pixels[i] = (finalAlpha shl 24) or rgb
        }
        tile.setPixels(pixels, 0, size, 0, 0, size, size)
        val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        cachedFrostShader = shader
        return shader
    }

    fun renderWidgetBackground(
        coverBitmap: Bitmap?,
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        isDark: Boolean,
        alphaPercent: Int,
        blurBackground: Boolean,
        wallpaperBitmap: Bitmap? = null,
        primaryDeepArgb: Int? = null,
        secondaryDeepArgb: Int? = null,
    ): Bitmap {
        val w = widthPx.coerceAtLeast(64)
        val h = heightPx.coerceAtLeast(32)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val bounds = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val content = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val contentCanvas = Canvas(content)
        val hasCover = coverBitmap != null && !coverBitmap.isRecycled && blurBackground
        val hasWallpaper = wallpaperBitmap != null && !wallpaperBitmap.isRecycled
        val hasAdaptive = primaryDeepArgb != null && secondaryDeepArgb != null
        val hasBlurredSource = hasCover || hasWallpaper

        if (hasAdaptive && !hasWallpaper) {
            val alpha = ((alphaPercent.coerceIn(0, 100) / 100f) * 235f + 20f).roundToInt().coerceIn(0, 255)
            val c1 = (alpha shl 24) or (primaryDeepArgb!! and 0x00FFFFFF)
            val c2 = (alpha shl 24) or (secondaryDeepArgb!! and 0x00FFFFFF)
            val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    w.toFloat(),
                    h.toFloat(),
                    intArrayOf(c1, c2),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            contentCanvas.drawRect(bounds, gradPaint)
            if (hasCover) {
                val safePair = toSoftwareBitmapOrNull(coverBitmap)
                if (safePair != null) {
                    val (safeCover, shouldRecycleCover) = safePair
                    val smallW = 64
                    val smallH = ((h.toFloat() / w.toFloat()) * smallW).roundToInt().coerceIn(18, 64)
                    val scaled = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
                    try {
                        val scaleCanvas = Canvas(scaled)
                        val coverCrop = centerCropRect(safeCover.width, safeCover.height, smallW.toFloat() / smallH.toFloat())
                        scaleCanvas.drawBitmap(safeCover, coverCrop, Rect(0, 0, smallW, smallH), Paint(Paint.FILTER_BITMAP_FLAG))
                        val rawPixels = IntArray(smallW * smallH)
                        scaled.getPixels(rawPixels, 0, smallW, 0, 0, smallW, smallH)
                        scaled.setPixels(boxBlurArgbPixels(rawPixels, smallW, smallH, radius = 5), 0, smallW, 0, 0, smallW, smallH)
                        val overlayPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                            this.alpha = 56
                        }
                        contentCanvas.drawBitmap(scaled, null, RectF(-6f, -6f, w + 6f, h + 6f), overlayPaint)
                    } finally {
                        scaled.recycle()
                        if (shouldRecycleCover) safeCover.recycle()
                    }
                }
            }
            val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getFrostGrainShader()
                this.alpha = if (isDark) 130 else 100
            }
            contentCanvas.drawRect(bounds, frostPaint)
        } else if (hasBlurredSource) {
            val smallW = 64
            val smallH = ((h.toFloat() / w.toFloat()) * smallW).roundToInt().coerceIn(18, 64)
            val scaled = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
            val scaleCanvas = Canvas(scaled)
            val filterPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

            if (hasWallpaper) {
                val wpPair = toSoftwareBitmapOrNull(wallpaperBitmap)
                if (wpPair != null) {
                    val (safeWp, shouldRecycleWp) = wpPair
                    try {
                        val wpCrop = centerCropRect(safeWp.width, safeWp.height, smallW.toFloat() / smallH.toFloat())
                        scaleCanvas.drawBitmap(safeWp, wpCrop, Rect(0, 0, smallW, smallH), filterPaint)
                    } finally {
                        if (shouldRecycleWp) safeWp.recycle()
                    }
                }
            }

            if (hasCover) {
                val coverPair = toSoftwareBitmapOrNull(coverBitmap)
                if (coverPair != null) {
                    val (safeCover, shouldRecycleCover) = coverPair
                    try {
                        val coverCrop = centerCropRect(safeCover.width, safeCover.height, smallW.toFloat() / smallH.toFloat())
                        val coverPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                            alpha = if (hasWallpaper) 128 else 255
                        }
                        scaleCanvas.drawBitmap(safeCover, coverCrop, Rect(0, 0, smallW, smallH), coverPaint)
                    } finally {
                        if (shouldRecycleCover) safeCover.recycle()
                    }
                }
            }

            val rawPixels = IntArray(smallW * smallH)
            scaled.getPixels(rawPixels, 0, smallW, 0, 0, smallW, smallH)
            val blurredPixels = boxBlurArgbPixels(rawPixels, smallW, smallH, radius = 5)
            scaled.setPixels(blurredPixels, 0, smallW, 0, 0, smallW, smallH)

            // Draw slightly oversized to eliminate darkened corner bleed
            val bleed = 6f
            contentCanvas.drawBitmap(
                scaled,
                null,
                RectF(-bleed, -bleed, w + bleed, h + bleed),
                filterPaint,
            )
            scaled.recycle()

            if (hasAdaptive) {
                val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        w.toFloat(),
                        h.toFloat(),
                        intArrayOf(
                            (0x99 shl 24) or (primaryDeepArgb!! and 0x00FFFFFF),
                            (0x99 shl 24) or (secondaryDeepArgb!! and 0x00FFFFFF),
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                contentCanvas.drawRect(bounds, tintPaint)
            } else {
                // Frosted tint overlay governed by alphaPercent
                val scrimArgb = resolveWidgetScrimArgb(
                    isDark = isDark,
                    alphaPercent = alphaPercent,
                    hasBlurredCover = true,
                )
                contentCanvas.drawColor(scrimArgb)
            }

            // Organic frosted grain overlay matching app's frosted glass material
            val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getFrostGrainShader()
                alpha = if (isDark) 170 else 135
            }
            contentCanvas.drawRect(bounds, frostPaint)

            // Subtle frosted top specular sheen matching mini player glass
            val sheenAlpha = if (isDark) 0x16 else 0x36
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    h.toFloat(),
                    intArrayOf((sheenAlpha shl 24) or 0x00FFFFFF, 0x00FFFFFF, 0x0C000000),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            contentCanvas.drawRect(bounds, sheenPaint)
        } else {
            // Clean dark #141414 surface when playback is cleared or artwork is absent
            val baseColor = if (isDark) 0x141414 else 0xF3F3F5
            val alpha = ((alphaPercent.coerceIn(0, 100) / 100f) * 242f + 13f).roundToInt().coerceIn(0, 255)
            contentCanvas.drawColor((alpha shl 24) or baseColor)
        }

        // Clip smoothly to rounded card corners using BitmapShader
        maskPaint.shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(bounds, cornerRadiusPx, cornerRadiusPx, maskPaint)
        content.recycle()
        return out
    }

    fun renderRoundedArtwork(
        source: Bitmap,
        sizePx: Int,
        cornerRadiusPx: Float,
    ): Bitmap {
        val sz = sizePx.coerceAtLeast(32)
        val out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val safePair = toSoftwareBitmapOrNull(source) ?: return out
        val (safeSrc, shouldRecycleSrc) = safePair
        val cropped = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        try {
            val cropCanvas = Canvas(cropped)
            val srcRect = centerCropRect(safeSrc.width, safeSrc.height, 1f)
            cropCanvas.drawBitmap(
                safeSrc,
                srcRect,
                Rect(0, 0, sz, sz),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
            )

            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            val bounds = RectF(0f, 0f, sz.toFloat(), sz.toFloat())
            canvas.drawRoundRect(bounds, cornerRadiusPx, cornerRadiusPx, paint)
        } finally {
            cropped.recycle()
            if (shouldRecycleSrc) safeSrc.recycle()
        }
        return out
    }

    private fun toSoftwareBitmapOrNull(bitmap: Bitmap?): Pair<Bitmap, Boolean>? {
        if (bitmap == null || bitmap.isRecycled) return null
        return if (bitmap.config == Bitmap.Config.HARDWARE) {
            val copy = runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return null
            copy to true
        } else {
            bitmap to false
        }
    }

    private fun centerCropRect(srcW: Int, srcH: Int, targetAspect: Float): Rect {
        if (srcW <= 0 || srcH <= 0) return Rect(0, 0, 1, 1)
        val srcAspect = srcW.toFloat() / srcH.toFloat()
        return if (srcAspect > targetAspect) {
            val cropW = (srcH * targetAspect).roundToInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / targetAspect).roundToInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }
}
