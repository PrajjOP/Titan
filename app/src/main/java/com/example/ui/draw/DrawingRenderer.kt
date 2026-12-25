package com.example.ui.draw

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.example.data.PaperStyle
import com.example.ui.theme.CanvasDotGray
import com.example.ui.theme.CanvasGraphMajor
import com.example.ui.theme.CanvasGraphMinor
import com.example.ui.theme.CanvasGridSlate
import com.example.ui.theme.CanvasMarginRed
import com.example.ui.theme.CanvasRuleBlue
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

fun DrawScope.drawPaperBackground(paperStyle: PaperStyle) {
    drawRect(color = Color.White)
    when (paperStyle) {
        PaperStyle.BLANK -> Unit
        PaperStyle.RULED -> {
            val spacing = 36.dp.toPx()
            var y = spacing
            while (y < size.height) {
                drawLine(
                    color = CanvasRuleBlue,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.2f
                )
                y += spacing
            }
            val marginX = 56.dp.toPx()
            drawLine(
                color = CanvasMarginRed,
                start = Offset(marginX, 0f),
                end = Offset(marginX, size.height),
                strokeWidth = 2f
            )
        }
        PaperStyle.GRID -> {
            val spacing = 28.dp.toPx()
            var x = spacing
            while (x < size.width) {
                drawLine(CanvasGridSlate.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, size.height), 1f)
                x += spacing
            }
            var y = spacing
            while (y < size.height) {
                drawLine(CanvasGridSlate.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 1f)
                y += spacing
            }
        }
        PaperStyle.GRAPH -> {
            val minor = 18.dp.toPx()
            val major = minor * 5f
            var x = 0f
            while (x <= size.width) {
                val isMajor = (x % major) < 1f
                drawLine(
                    color = if (isMajor) CanvasGraphMajor else CanvasGraphMinor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                x += minor
            }
            var y = 0f
            while (y <= size.height) {
                val isMajor = (y % major) < 1f
                drawLine(
                    color = if (isMajor) CanvasGraphMajor else CanvasGraphMinor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                y += minor
            }
            // Subtle center coordinate axes
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(Color(0xFF64748B).copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), 2f)
            drawLine(Color(0xFF64748B).copy(alpha = 0.5f), Offset(cx, 0f), Offset(cx, size.height), 2f)
        }
        PaperStyle.DOTTED -> {
            val spacing = 26.dp.toPx()
            var x = spacing
            while (x < size.width) {
                var y = spacing
                while (y < size.height) {
                    drawCircle(color = CanvasDotGray.copy(alpha = 0.55f), radius = 2.2f, center = Offset(x, y))
                    y += spacing
                }
                x += spacing
            }
        }
    }
}

fun DrawScope.drawElementCompose(element: DrawElement) {
    when (element) {
        is DrawElement.FreehandStroke -> {
            if (element.points.isEmpty()) return
            val path = Path().apply {
                val first = element.points.first()
                moveTo(first.x, first.y)
                if (element.points.size == 1) {
                    lineTo(first.x + 0.1f, first.y + 0.1f)
                } else {
                    for (i in 1 until element.points.size) {
                        val prev = element.points[i - 1]
                        val curr = element.points[i]
                        val midX = (prev.x + curr.x) / 2f
                        val midY = (prev.y + curr.y) / 2f
                        quadraticTo(prev.x, prev.y, midX, midY)
                    }
                    val last = element.points.last()
                    lineTo(last.x, last.y)
                }
            }
            drawPath(
                path = path,
                color = element.color.copy(alpha = element.alpha),
                style = Stroke(
                    width = element.strokeWidth,
                    cap = if (element.isHighlighter) StrokeCap.Square else StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        is DrawElement.ShapeElement -> {
            val paintColor = element.color.copy(alpha = element.alpha)
            val stroke = Stroke(width = element.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val left = min(element.start.x, element.end.x)
            val right = max(element.start.x, element.end.x)
            val top = min(element.start.y, element.end.y)
            val bottom = max(element.start.y, element.end.y)
            val w = right - left
            val h = bottom - top

            when (element.type) {
                ShapeType.LINE -> {
                    drawLine(paintColor, element.start, element.end, element.strokeWidth, StrokeCap.Round)
                }
                ShapeType.DASHED_LINE -> {
                    drawLine(
                        color = paintColor,
                        start = element.start,
                        end = element.end,
                        strokeWidth = element.strokeWidth,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                    )
                }
                ShapeType.ARROW -> {
                    drawArrowCompose(element.start, element.end, paintColor, element.strokeWidth)
                }
                ShapeType.RECTANGLE -> {
                    drawRect(paintColor, topLeft = Offset(left, top), size = Size(w, h), style = stroke)
                }
                ShapeType.OVAL -> {
                    drawOval(paintColor, topLeft = Offset(left, top), size = Size(w, h), style = stroke)
                }
                ShapeType.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(left + w / 2f, top)
                        lineTo(right, bottom)
                        lineTo(left, bottom)
                        close()
                    }
                    drawPath(path, paintColor, style = stroke)
                }
                ShapeType.RIGHT_TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(left, top)
                        lineTo(right, bottom)
                        lineTo(left, bottom)
                        close()
                    }
                    drawPath(path, paintColor, style = stroke)
                    // Small right-angle marker square
                    val sq = min(min(w, h) * 0.2f, 22f)
                    if (sq > 4f) {
                        drawLine(paintColor, Offset(left, bottom - sq), Offset(left + sq, bottom - sq), element.strokeWidth * 0.65f)
                        drawLine(paintColor, Offset(left + sq, bottom - sq), Offset(left + sq, bottom), element.strokeWidth * 0.65f)
                    }
                }
                ShapeType.AXES -> {
                    val midY = (top + bottom) / 2f
                    val midX = (left + right) / 2f
                    drawArrowCompose(Offset(left, midY), Offset(right, midY), paintColor, element.strokeWidth)
                    drawArrowCompose(Offset(midX, bottom), Offset(midX, top), paintColor, element.strokeWidth)
                }
                ShapeType.PARABOLA -> {
                    val path = Path().apply {
                        val vertexX = left + w / 2f
                        val vertexY = bottom
                        moveTo(left, top)
                        quadraticTo(vertexX, vertexY + h * 0.9f, right, top)
                    }
                    drawPath(path, paintColor, style = stroke)
                }
            }
        }
    }
}

private fun DrawScope.drawArrowCompose(start: Offset, end: Offset, color: Color, strokeWidth: Float) {
    drawLine(color, start, end, strokeWidth, StrokeCap.Round)
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val arrowLen = max(18f, strokeWidth * 3.8f)
    val a1 = angle - Math.PI / 6.0
    val a2 = angle + Math.PI / 6.0
    drawLine(
        color = color,
        start = end,
        end = Offset(end.x - (arrowLen * cos(a1)).toFloat(), end.y - (arrowLen * sin(a1)).toFloat()),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = end,
        end = Offset(end.x - (arrowLen * cos(a2)).toFloat(), end.y - (arrowLen * sin(a2)).toFloat()),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

/**
 * Simple hit-test for the stroke eraser tool.
 */
fun DrawElement.isHitBy(point: Offset, threshold: Float = 28f): Boolean {
    return when (this) {
        is DrawElement.FreehandStroke -> points.any { hypot(it.x - point.x, it.y - point.y) <= threshold + strokeWidth }
        is DrawElement.ShapeElement -> {
            val left = min(start.x, end.x) - threshold
            val right = max(start.x, end.x) + threshold
            val top = min(start.y, end.y) - threshold
            val bottom = max(start.y, end.y) + threshold
            point.x in left..right && point.y in top..bottom
        }
    }
}

/**
 * Exports the full annotated canvas (paper template + optional photo/PDF background + all strokes/shapes)
 * into a crisp ARGB_8888 Bitmap for local persistence and Notebook/Question attachment.
 */
fun renderCanvasToBitmap(
    width: Int,
    height: Int,
    paperStyle: PaperStyle,
    backgroundBitmap: Bitmap?,
    elements: List<DrawElement>,
    density: Float
): Bitmap {
    val safeW = width.coerceIn(320, 1800)
    val safeH = height.coerceIn(320, 2400)
    val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(android.graphics.Color.WHITE)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (paperStyle) {
        PaperStyle.BLANK -> Unit
        PaperStyle.RULED -> {
            bgPaint.color = CanvasRuleBlue.toArgb()
            bgPaint.strokeWidth = 1.5f
            val spacing = 36f * density
            var y = spacing
            while (y < safeH) {
                canvas.drawLine(0f, y, safeW.toFloat(), y, bgPaint)
                y += spacing
            }
            bgPaint.color = CanvasMarginRed.toArgb()
            bgPaint.strokeWidth = 2f
            canvas.drawLine(56f * density, 0f, 56f * density, safeH.toFloat(), bgPaint)
        }
        PaperStyle.GRID -> {
            bgPaint.color = CanvasGridSlate.copy(alpha = 0.55f).toArgb()
            bgPaint.strokeWidth = 1f
            val spacing = 28f * density
            var x = spacing
            while (x < safeW) {
                canvas.drawLine(x, 0f, x, safeH.toFloat(), bgPaint)
                x += spacing
            }
            var y = spacing
            while (y < safeH) {
                canvas.drawLine(0f, y, safeW.toFloat(), y, bgPaint)
                y += spacing
            }
        }
        PaperStyle.GRAPH -> {
            val minor = 18f * density
            val major = minor * 5f
            var x = 0f
            while (x <= safeW) {
                val isMajor = (x % major) < 1f
                bgPaint.color = (if (isMajor) CanvasGraphMajor else CanvasGraphMinor).toArgb()
                bgPaint.strokeWidth = if (isMajor) 2f else 1f
                canvas.drawLine(x, 0f, x, safeH.toFloat(), bgPaint)
                x += minor
            }
            var y = 0f
            while (y <= safeH) {
                val isMajor = (y % major) < 1f
                bgPaint.color = (if (isMajor) CanvasGraphMajor else CanvasGraphMinor).toArgb()
                bgPaint.strokeWidth = if (isMajor) 2f else 1f
                canvas.drawLine(0f, y, safeW.toFloat(), y, bgPaint)
                y += minor
            }
        }
        PaperStyle.DOTTED -> {
            bgPaint.color = CanvasDotGray.copy(alpha = 0.55f).toArgb()
            val spacing = 26f * density
            var x = spacing
            while (x < safeW) {
                var y = spacing
                while (y < safeH) {
                    canvas.drawCircle(x, y, 2.2f, bgPaint)
                    y += spacing
                }
                x += spacing
            }
        }
    }

    if (backgroundBitmap != null) {
        val srcRect = Rect(0, 0, backgroundBitmap.width, backgroundBitmap.height)
        val scale = min(safeW.toFloat() / backgroundBitmap.width, safeH.toFloat() / backgroundBitmap.height)
        val dstW = (backgroundBitmap.width * scale).toInt()
        val dstH = (backgroundBitmap.height * scale).toInt()
        val dx = (safeW - dstW) / 2
        val dy = (safeH - dstH) / 2
        val dstRect = Rect(dx, dy, dx + dstW, dy + dstH)
        canvas.drawBitmap(backgroundBitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    elements.forEach { el ->
        paint.color = el.color.copy(alpha = el.alpha).toArgb()
        paint.strokeWidth = el.strokeWidth
        paint.pathEffect = null
        when (el) {
            is DrawElement.FreehandStroke -> {
                if (el.points.isEmpty()) return@forEach
                paint.strokeCap = if (el.isHighlighter) Paint.Cap.SQUARE else Paint.Cap.ROUND
                val p = AndroidPath().apply {
                    val f = el.points.first()
                    moveTo(f.x, f.y)
                    for (i in 1 until el.points.size) {
                        val prev = el.points[i - 1]
                        val curr = el.points[i]
                        quadTo(prev.x, prev.y, (prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                    }
                    val last = el.points.last()
                    lineTo(last.x, last.y)
                }
                canvas.drawPath(p, paint)
            }
            is DrawElement.ShapeElement -> {
                paint.strokeCap = Paint.Cap.ROUND
                val left = min(el.start.x, el.end.x)
                val right = max(el.start.x, el.end.x)
                val top = min(el.start.y, el.end.y)
                val bottom = max(el.start.y, el.end.y)
                val w = right - left
                val h = bottom - top
                when (el.type) {
                    ShapeType.LINE -> canvas.drawLine(el.start.x, el.start.y, el.end.x, el.end.y, paint)
                    ShapeType.DASHED_LINE -> {
                        paint.pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
                        canvas.drawLine(el.start.x, el.start.y, el.end.x, el.end.y, paint)
                    }
                    ShapeType.ARROW -> drawAndroidArrow(canvas, el.start, el.end, paint)
                    ShapeType.RECTANGLE -> canvas.drawRect(left, top, right, bottom, paint)
                    ShapeType.OVAL -> canvas.drawOval(RectF(left, top, right, bottom), paint)
                    ShapeType.TRIANGLE -> {
                        val p = AndroidPath().apply {
                            moveTo(left + w / 2f, top); lineTo(right, bottom); lineTo(left, bottom); close()
                        }
                        canvas.drawPath(p, paint)
                    }
                    ShapeType.RIGHT_TRIANGLE -> {
                        val p = AndroidPath().apply {
                            moveTo(left, top); lineTo(right, bottom); lineTo(left, bottom); close()
                        }
                        canvas.drawPath(p, paint)
                    }
                    ShapeType.AXES -> {
                        val midY = (top + bottom) / 2f
                        val midX = (left + right) / 2f
                        drawAndroidArrow(canvas, Offset(left, midY), Offset(right, midY), paint)
                        drawAndroidArrow(canvas, Offset(midX, bottom), Offset(midX, top), paint)
                    }
                    ShapeType.PARABOLA -> {
                        val p = AndroidPath().apply {
                            moveTo(left, top)
                            quadTo(left + w / 2f, bottom + h * 0.9f, right, top)
                        }
                        canvas.drawPath(p, paint)
                    }
                }
            }
        }
    }

    return out
}

private fun drawAndroidArrow(canvas: AndroidCanvas, start: Offset, end: Offset, paint: Paint) {
    canvas.drawLine(start.x, start.y, end.x, end.y, paint)
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val len = max(18f, paint.strokeWidth * 3.8f)
    val a1 = angle - Math.PI / 6.0
    val a2 = angle + Math.PI / 6.0
    canvas.drawLine(end.x, end.y, end.x - (len * cos(a1)).toFloat(), end.y - (len * sin(a1)).toFloat(), paint)
    canvas.drawLine(end.x, end.y, end.x - (len * cos(a2)).toFloat(), end.y - (len * sin(a2)).toFloat(), paint)
}
