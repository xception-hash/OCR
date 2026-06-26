package com.example.myapplication.presentation.ocr

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.myapplication.domain.model.OcrResult
import androidx.compose.runtime.*

@Composable
fun ImageOverlayCanvas(
    bitmap: Bitmap,
    results: List<OcrResult>,
    selectedIndices: Set<Int>,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(results, canvasSize) {
                detectTapGestures { tap ->
                    if (canvasSize == IntSize.Zero) return@detectTapGestures
                    val (scaleX, scaleY, offsetX, offsetY) =
                        computeScale(bitmap, canvasSize)
                    // Convert tap → image coordinates
                    val imgX = (tap.x - offsetX) / scaleX
                    val imgY = (tap.y - offsetY) / scaleY
                    val hit = results.indexOfFirst { pointInPolygon(imgX, imgY, it.polygon) }
                    if (hit >= 0) onTap(hit)
                }
            }
    ) {
        if (canvasSize == IntSize.Zero) return@Canvas
        val (scaleX, scaleY, offsetX, offsetY) = computeScale(bitmap, canvasSize)

        drawImage(
            image = bitmap.asImageBitmap(),
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(offsetX.toInt(), offsetY.toInt()),
            dstSize = IntSize(
                (bitmap.width * scaleX).toInt(),
                (bitmap.height * scaleY).toInt()
            )
        )

        results.forEachIndexed { idx, result ->
            val selected = idx in selectedIndices
            val color = if (selected) Color(0xFF2196F3) else Color(0xCCFFEB3B)
            val pts = result.polygon

            val path = Path().apply {
                if (pts.isEmpty()) return@apply
                moveTo(pts[0].x * scaleX + offsetX, pts[0].y * scaleY + offsetY)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x * scaleX + offsetX, pts[i].y * scaleY + offsetY)
                }
                close()
            }
            drawPath(path, color.copy(alpha = if (selected) 0.35f else 0.25f))
            drawPath(path, color, style = Stroke(width = if (selected) 3f else 2f))
        }
    }
}

private data class ScaleInfo(val scaleX: Float, val scaleY: Float, val offsetX: Float, val offsetY: Float)

private fun computeScale(bitmap: Bitmap, canvasSize: IntSize): ScaleInfo {
    val scale = minOf(
        canvasSize.width.toFloat() / bitmap.width,
        canvasSize.height.toFloat() / bitmap.height
    )
    val scaledW = bitmap.width * scale
    val scaledH = bitmap.height * scale
    val offsetX = (canvasSize.width - scaledW) / 2f
    val offsetY = (canvasSize.height - scaledH) / 2f
    return ScaleInfo(scale, scale, offsetX, offsetY)
}

private fun pointInPolygon(x: Float, y: Float, polygon: List<PointF>): Boolean {
    if (polygon.size < 3) return false
    var inside = false
    var j = polygon.size - 1
    for (i in polygon.indices) {
        val xi = polygon[i].x; val yi = polygon[i].y
        val xj = polygon[j].x; val yj = polygon[j].y
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
            inside = !inside
        }
        j = i
    }
    return inside
}
