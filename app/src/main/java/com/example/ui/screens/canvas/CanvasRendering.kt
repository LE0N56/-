package com.example.ui.screens.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.CanvasPoint
import com.example.data.model.CanvasStroke
import com.example.data.model.PaperTemplate
import kotlin.math.hypot

fun DrawScope.drawPaperTemplate(
    template: PaperTemplate,
    lineColor: Color,
    accentColor: Color,
    dotColor: Color
) {
    val w = size.width
    val h = size.height
    val step = (w / 18f).coerceAtLeast(22f)
    val lineStroke = (w * 0.0016f).coerceAtLeast(1f)
    val accentStroke = (w * 0.0024f).coerceAtLeast(1.5f)

    when (template) {
        PaperTemplate.BLANK -> Unit
        PaperTemplate.RULED -> {
            var y = step * 1.8f
            while (y < h - step * 0.6f) {
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = lineStroke
                )
                y += step
            }
        }
        PaperTemplate.GRID -> {
            var x = step
            while (x < w) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = lineStroke)
                x += step
            }
            var y = step
            while (y < h) {
                drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = lineStroke)
                y += step
            }
        }
        PaperTemplate.DOTTED -> {
            val radius = (w * 0.003f).coerceAtLeast(1.6f)
            var y = step
            while (y < h - step * 0.4f) {
                var x = step
                while (x < w - step * 0.4f) {
                    drawCircle(dotColor, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        PaperTemplate.CORNELL -> {
            val headerY = h * 0.10f
            val summaryY = h * 0.82f
            val cueX = w * 0.28f
            var y = headerY + step
            while (y < summaryY) {
                drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = lineStroke)
                y += step
            }
            drawLine(accentColor, Offset(0f, headerY), Offset(w, headerY), strokeWidth = accentStroke)
            drawLine(accentColor, Offset(0f, summaryY), Offset(w, summaryY), strokeWidth = accentStroke)
            drawLine(accentColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = accentStroke)
        }
    }
}

fun DrawScope.drawSmoothStroke(
    stroke: CanvasStroke,
    isSelected: Boolean = false
) {
    val pts = stroke.points
    if (pts.isEmpty()) return
    val w = size.width
    val h = size.height
    val baseColor = Color(stroke.colorArgb)
    val paintColor = if (stroke.isHighlighter) baseColor.copy(alpha = 0.36f) else baseColor
    val widthPx = (stroke.widthRatio * w).coerceAtLeast(2f)

    if (pts.size == 1) {
        val p = pts.first()
        drawCircle(paintColor, radius = widthPx / 2f, center = Offset(p.x * w, p.y * h))
        if (isSelected) {
            drawCircle(
                color = paintColor.copy(alpha = 0.8f),
                radius = widthPx + 6f,
                center = Offset(p.x * w, p.y * h),
                style = Stroke(width = 2f)
            )
        }
        return
    }

    val path = Path().apply {
        val first = pts.first()
        moveTo(first.x * w, first.y * h)
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val curr = pts[i]
            val midX = ((prev.x + curr.x) / 2f) * w
            val midY = ((prev.y + curr.y) / 2f) * h
            quadraticTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = pts.last()
        lineTo(last.x * w, last.y * h)
    }

    if (isSelected) {
        drawPath(
            path = path,
            color = Color(0xFF0F6B6B).copy(alpha = 0.45f),
            style = Stroke(
                width = widthPx + 10f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }

    drawPath(
        path = path,
        color = paintColor,
        style = Stroke(
            width = widthPx,
            cap = if (stroke.isHighlighter) StrokeCap.Square else StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

fun DrawScope.drawLassoPolygon(points: List<CanvasPoint>, color: Color) {
    if (points.size < 2) return
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(points.first().x * w, points.first().y * h)
        for (i in 1 until points.size) {
            lineTo(points[i].x * w, points[i].y * h)
        }
        close()
    }
    drawPath(path, color = color.copy(alpha = 0.12f))
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )
    )
}

/** Ray-casting point-in-polygon check used by Lasso selection. */
fun isPointInPolygon(point: CanvasPoint, polygon: List<CanvasPoint>): Boolean {
    if (polygon.size < 3) return false
    var inside = false
    var j = polygon.lastIndex
    for (i in polygon.indices) {
        val pi = polygon[i]
        val pj = polygon[j]
        val intersects = ((pi.y > point.y) != (pj.y > point.y)) &&
            (point.x < (pj.x - pi.x) * (point.y - pi.y) / ((pj.y - pi.y).takeIf { it != 0f } ?: 1e-6f) + pi.x)
        if (intersects) inside = !inside
        j = i
    }
    return inside
}

fun isStrokeHitByEraser(stroke: CanvasStroke, target: CanvasPoint, threshold: Float = 0.035f): Boolean {
    return stroke.points.any { pt ->
        hypot(pt.x - target.x, pt.y - target.y) <= threshold
    }
}
