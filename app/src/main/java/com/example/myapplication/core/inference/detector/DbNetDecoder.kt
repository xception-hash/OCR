package com.example.myapplication.core.inference.detector

import android.graphics.PointF
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

@Singleton
class DbNetDecoder @Inject constructor() {

    fun decode(
        probMap: FloatArray,
        mapH: Int, mapW: Int,
        origW: Int, origH: Int,
        scaledW: Int, scaledH: Int,
        thresh: Float = 0.2f,
        boxThresh: Float = 0.4f,
        unclipRatio: Float = 1.4f
    ): List<List<PointF>> {
        val binary = BooleanArray(mapH * mapW) { probMap[it] >= thresh }

        val labels = IntArray(mapH * mapW) { -1 }
        var labelCount = 0
        val queue = ArrayDeque<Int>()

        for (startY in 0 until mapH) {
            for (startX in 0 until mapW) {
                val startIdx = startY * mapW + startX
                if (!binary[startIdx] || labels[startIdx] != -1) continue

                labels[startIdx] = labelCount
                queue.addLast(startIdx)

                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val cy = cur / mapW
                    val cx = cur % mapW
                    val neighbors = intArrayOf(
                        (cy - 1) * mapW + cx,
                        (cy + 1) * mapW + cx,
                        cy * mapW + (cx - 1),
                        cy * mapW + (cx + 1)
                    )
                    val valid = booleanArrayOf(cy > 0, cy < mapH - 1, cx > 0, cx < mapW - 1)
                    for (i in 0..3) {
                        if (!valid[i]) continue
                        val nidx = neighbors[i]
                        if (binary[nidx] && labels[nidx] == -1) {
                            labels[nidx] = labelCount
                            queue.addLast(nidx)
                        }
                    }
                }
                labelCount++
            }
        }

        val results = mutableListOf<List<PointF>>()

        for (label in 0 until labelCount) {
            var minX = mapW; var maxX = 0
            var minY = mapH; var maxY = 0
            var count = 0

            for (y in 0 until mapH) {
                for (x in 0 until mapW) {
                    if (labels[y * mapW + x] != label) continue
                    if (x < minX) minX = x; if (x > maxX) maxX = x
                    if (y < minY) minY = y; if (y > maxY) maxY = y
                    count++
                }
            }

            if (count < 3) continue

            // box_score_fast: mean probability over the full bounding-rect region
            // (including sub-threshold pixels), not just the binarized blob.
            var rectSum = 0f; var rectCount = 0
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    rectSum += probMap[y * mapW + x]
                    rectCount++
                }
            }
            if (rectCount == 0 || rectSum / rectCount < boxThresh) continue

            val w = (maxX - minX + 1).toFloat()
            val h = (maxY - minY + 1).toFloat()
            val distance = (w * h * unclipRatio) / (2f * (w + h))

            val ux1 = (minX - distance).coerceAtLeast(0f)
            val uy1 = (minY - distance).coerceAtLeast(0f)
            val ux2 = (maxX + distance).coerceAtMost(mapW - 1f)
            val uy2 = (maxY + distance).coerceAtMost(mapH - 1f)

            // Scale map coordinates to original image coordinates
            val sx = origW.toFloat() / scaledW
            val sy = origH.toFloat() / scaledH
            val mapSx = scaledW.toFloat() / mapW
            val mapSy = scaledH.toFloat() / mapH

            val ox1 = (ux1 * mapSx * sx).coerceIn(0f, origW - 1f)
            val oy1 = (uy1 * mapSy * sy).coerceIn(0f, origH - 1f)
            val ox2 = (ux2 * mapSx * sx).coerceIn(0f, origW - 1f)
            val oy2 = (uy2 * mapSy * sy).coerceIn(0f, origH - 1f)

            if (ox2 <= ox1 || oy2 <= oy1) continue

            results.add(listOf(
                PointF(ox1, oy1), PointF(ox2, oy1),
                PointF(ox2, oy2), PointF(ox1, oy2)
            ))
        }

        return results
    }
}
