package com.example.myapplication.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import com.example.myapplication.BuildConfig
import com.example.myapplication.core.inference.detector.TextDetector
import com.example.myapplication.core.inference.recognizer.TextRecognizer
import com.example.myapplication.data.download.ModelDownloader
import com.example.myapplication.domain.model.DownloadState
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrResult
import com.example.myapplication.domain.repository.OcrRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

class ModelNotReadyException : Exception("Medium models not downloaded")

@Singleton
class OcrRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val textDetector: TextDetector,
    private val textRecognizer: TextRecognizer,
    private val modelDownloader: ModelDownloader
) : OcrRepository {

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    private val ocrMutex = Mutex()

    override suspend fun recognizeText(bitmap: Bitmap, model: ModelVariant): List<OcrResult> =
        ocrMutex.withLock {
        withContext(Dispatchers.Default) {
            if (model == ModelVariant.MEDIUM && !mediumModelsExist()) {
                throw ModelNotReadyException()
            }

            val polygons = textDetector.detect(bitmap, model)
            val results = mutableListOf<OcrResult>()

            for (polygon in polygons) {
                val crop = cropBitmap(bitmap, polygon) ?: continue
                val (text, confidence) = textRecognizer.recognize(crop, model)
                crop.recycle()
                if (text.isNotBlank()) {
                    results.add(OcrResult(text, confidence, polygon))
                }
            }
            results
        }
        }

    override fun getMediumModelDownloadState(): Flow<DownloadState> = _downloadState

    override suspend fun downloadMediumModels() {
        modelDownloader.download(_downloadState)
    }

    override fun mediumModelsExist(): Boolean {
        if (BuildConfig.LOAD_MODELS_FROM_ASSETS) return true
        val dir = File(context.filesDir, "models")
        return File(dir, "medium_det.onnx").exists() && File(dir, "medium_rec.onnx").exists()
    }

    private fun cropBitmap(orig: Bitmap, polygon: List<PointF>): Bitmap? {
        val left   = polygon.minOf { it.x }.toInt().coerceAtLeast(0)
        val top    = polygon.minOf { it.y }.toInt().coerceAtLeast(0)
        val right  = polygon.maxOf { it.x }.toInt().coerceAtMost(orig.width - 1)
        val bottom = polygon.maxOf { it.y }.toInt().coerceAtMost(orig.height - 1)
        val w = right - left
        val h = bottom - top
        if (w <= 0 || h <= 0) return null
        return Bitmap.createBitmap(orig, left, top, w, h)
    }
}
