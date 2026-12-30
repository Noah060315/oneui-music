package com.noah060315.oneuimusic.playground.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun PlaygroundHeartIcon(
    filled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.44f, h * 0.79f, w * 0.14f, h * 0.58f, w * 0.14f, h * 0.35f)
            cubicTo(w * 0.14f, h * 0.21f, w * 0.25f, h * 0.13f, w * 0.36f, h * 0.13f)
            cubicTo(w * 0.43f, h * 0.13f, w * 0.48f, h * 0.18f, w * 0.50f, h * 0.23f)
            cubicTo(w * 0.52f, h * 0.18f, w * 0.57f, h * 0.13f, w * 0.64f, h * 0.13f)
            cubicTo(w * 0.75f, h * 0.13f, w * 0.86f, h * 0.21f, w * 0.86f, h * 0.35f)
            cubicTo(w * 0.86f, h * 0.58f, w * 0.56f, h * 0.79f, w * 0.50f, h * 0.84f)
            close()
        }
        if (filled) {
            drawPath(path = path, color = color)
        } else {
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun PlaygroundAddIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.18f),
            end = Offset(size.width * 0.50f, size.height * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.50f),
            end = Offset(size.width * 0.82f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PlaygroundSkipIcon(
    isNext: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.11f
        val triTop = size.height * 0.22f
        val triBot = size.height * 0.78f
        val triMid = size.height * 0.50f
        if (isNext) {
            val tri = Path().apply {
                moveTo(size.width * 0.22f, triTop)
                lineTo(size.width * 0.68f, triMid)
                lineTo(size.width * 0.22f, triBot)
                close()
            }
            drawPath(path = tri, color = color)
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * 0.70f, triTop),
                size = Size(barWidth, triBot - triTop),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(size.width * 0.19f, triTop),
                size = Size(barWidth, triBot - triTop),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
            val tri = Path().apply {
                moveTo(size.width * 0.78f, triTop)
                lineTo(size.width * 0.32f, triMid)
                lineTo(size.width * 0.78f, triBot)
                close()
            }
            drawPath(path = tri, color = color)
        }
    }
}

@Composable
fun PlaygroundPauseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.20f
        val barHeight = size.height * 0.68f
        val top = (size.height - barHeight) / 2f
        val radius = CornerRadius(barWidth * 0.42f, barWidth * 0.42f)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.22f, top),
            size = Size(barWidth, barHeight),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.58f, top),
            size = Size(barWidth, barHeight),
            cornerRadius = radius,
        )
    }
}

@Composable
fun PlaygroundPlayIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val play = Path().apply {
            moveTo(size.width * 0.26f, size.height * 0.18f)
            lineTo(size.width * 0.84f, size.height * 0.50f)
            lineTo(size.width * 0.26f, size.height * 0.82f)
            close()
        }
        drawPath(
            path = play,
            color = color,
            style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        drawPath(path = play, color = color)
    }
}

@Composable
fun PlaygroundQueueIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.85.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.26f),
            end = Offset(size.width * 0.82f, size.height * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.50f),
            end = Offset(size.width * 0.82f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.74f),
            end = Offset(size.width * 0.54f, size.height * 0.74f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val note = Path().apply {
            moveTo(size.width * 0.70f, size.height * 0.63f)
            lineTo(size.width * 0.88f, size.height * 0.74f)
            lineTo(size.width * 0.70f, size.height * 0.85f)
            close()
        }
        drawPath(path = note, color = color)
    }
}

@Composable
fun PlaygroundLyricsIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.24f),
            end = Offset(size.width * 0.86f, size.height * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.50f),
            end = Offset(size.width * 0.86f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.14f, size.height * 0.76f),
            end = Offset(size.width * 0.56f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = stroke * 0.9f,
            center = Offset(size.width * 0.78f, size.height * 0.76f),
        )
    }
}

@Composable
fun PlaygroundPlaylistAddIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.28f),
            end = Offset(size.width * 0.72f, size.height * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.52f),
            end = Offset(size.width * 0.72f, size.height * 0.52f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.12f, size.height * 0.76f),
            end = Offset(size.width * 0.46f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.74f, size.height * 0.58f),
            end = Offset(size.width * 0.74f, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.59f, size.height * 0.73f),
            end = Offset(size.width * 0.89f, size.height * 0.73f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PlaygroundThumbDownIcon(
    filled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.58f)
            lineTo(w * 0.44f, h * 0.86f)
            lineTo(w * 0.36f, h * 0.80f)
            lineTo(w * 0.42f, h * 0.56f)
            lineTo(w * 0.18f, h * 0.56f)
            lineTo(w * 0.18f, h * 0.42f)
            close()
        }
        val cuff = RectParams(w * 0.74f, h * 0.16f, w * 0.12f, h * 0.38f)
        if (filled) {
            drawPath(body, color)
            drawRoundRect(
                color = color,
                topLeft = Offset(cuff.x, cuff.y),
                size = Size(cuff.w, cuff.h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        } else {
            val stroke = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(body, color, style = stroke)
            drawRoundRect(
                color = color,
                topLeft = Offset(cuff.x, cuff.y),
                size = Size(cuff.w, cuff.h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                style = stroke,
            )
        }
    }
}

private data class RectParams(val x: Float, val y: Float, val w: Float, val h: Float)

@Composable
fun PlaygroundAlbumIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.8.dp.toPx()
        val rOuter = size.minDimension * 0.39f
        val rInner = size.minDimension * 0.13f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color, radius = rOuter, center = center, style = Stroke(width = stroke))
        drawCircle(color = color, radius = rInner, center = center, style = Stroke(width = stroke))
        drawCircle(color = color, radius = size.minDimension * 0.04f, center = center)
    }
}

@Composable
fun PlaygroundEqualizerIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.85.dp.toPx()
        val fractions = floatArrayOf(0.42f, 0.78f, 0.94f, 0.56f, 0.36f)
        val step = size.width * 0.20f
        val startX = size.width * 0.10f
        val cy = size.height / 2f
        fractions.forEachIndexed { idx, frac ->
            val x = startX + idx * step
            val halfH = size.height * frac * 0.42f
            drawLine(
                color = color,
                start = Offset(x, cy - halfH),
                end = Offset(x, cy + halfH),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
