package com.example.myapplication.core.inference.preprocessing

import android.graphics.Bitmap
import kotlin.math.min
import kotlin.math.roundToInt
import javax.inject.Inject
import javax.inject.Singleton

data class DetPreprocessResult(
    val inputData: FloatArray,
    val scaledW: Int,
    val scaledH: Int
)

@Singleton
class ImagePreprocessor @Inject constructor() {

    /**
     * Mirrors PaddleOCR's DetResizeForTest (limit_type="max"):
     * keep aspect ratio, scale so the longer side <= limitSideLen, then round each
     * side to a multiple of 32. The det ONNX graph is fully dynamic ([N,3,H,W]) so we
     * feed the native-aspect image at full resolution instead of a black-padded square.
     */
    fun preprocessForDetection(bitmap: Bitmap, limitSideLen: Int = 960): DetPreprocessResult {
        val longest = maxOf(bitmap.width, bitmap.height)
        val ratio = if (longest > limitSideLen) limitSideLen.toFloat() / longest else 1f

        fun toMultipleOf32(v: Int): Int =
            ((v * ratio).roundToInt() / 32 * 32).coerceAtLeast(32)

        val scaledW = toMultipleOf32(bitmap.width)
        val scaledH = toMultipleOf32(bitmap.height)

        val scaled = Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
        val pixels = IntArray(scaledW * scaledH)
        scaled.getPixels(pixels, 0, scaledW, 0, 0, scaledW, scaledH)
        // createScaledBitmap returns the source itself when no rescale is needed;
        // never recycle the caller's bitmap.
        if (scaled !== bitmap) scaled.recycle()

        // BGR CHW layout — model was trained with OpenCV BGR images
        val data = FloatArray(3 * scaledH * scaledW)
        val plane = scaledH * scaledW
        for (h in 0 until scaledH) {
            for (w in 0 until scaledW) {
                val pixel = pixels[h * scaledW + w]
                val r = ((pixel shr 16) and 0xFF).toFloat() / 255f
                val g = ((pixel shr 8) and 0xFF).toFloat() / 255f
                val b = (pixel and 0xFF).toFloat() / 255f
                val idx = h * scaledW + w
                data[idx]          = (b - 0.485f) / 0.229f  // channel 0 = B
                data[plane + idx]  = (g - 0.456f) / 0.224f  // channel 1 = G
                data[2*plane + idx]= (r - 0.406f) / 0.225f  // channel 2 = R
            }
        }

        return DetPreprocessResult(data, scaledW, scaledH)
    }

    fun preprocessForRecognition(crop: Bitmap): Pair<FloatArray, Int> {
        val targetH = 48
        // Keep aspect ratio. The rec ONNX graph is dynamic-width ([N,3,48,W]) so we feed
        // the natural width instead of squashing every line into 320px (which distorted
        // long lines). Cap only to bound memory on pathologically wide crops.
        val targetW = ((targetH.toFloat() / crop.height) * crop.width).roundToInt()
            .coerceIn(1, 2000)

        val scaled = Bitmap.createScaledBitmap(crop, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        // createScaledBitmap returns the source itself when no rescale is needed;
        // the crop is recycled by the caller, so don't double-recycle here.
        if (scaled !== crop) scaled.recycle()

        val data = FloatArray(3 * targetH * targetW)
        val plane = targetH * targetW
        for (h in 0 until targetH) {
            for (w in 0 until targetW) {
                val pixel = pixels[h * targetW + w]
                val r = ((pixel shr 16) and 0xFF).toFloat() / 127.5f - 1f
                val g = ((pixel shr 8) and 0xFF).toFloat() / 127.5f - 1f
                val b = (pixel and 0xFF).toFloat() / 127.5f - 1f
                val idx = h * targetW + w
                data[idx]           = b  // channel 0 = B
                data[plane + idx]   = g  // channel 1 = G
                data[2*plane + idx] = r  // channel 2 = R
            }
        }

        return Pair(data, targetW)
    }
}
