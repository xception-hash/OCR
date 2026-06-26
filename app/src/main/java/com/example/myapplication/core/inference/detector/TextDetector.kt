package com.example.myapplication.core.inference.detector

import ai.onnxruntime.OnnxTensor
import android.graphics.Bitmap
import android.graphics.PointF
import com.example.myapplication.core.inference.OnnxSessionManager
import com.example.myapplication.core.inference.preprocessing.ImagePreprocessor
import com.example.myapplication.domain.model.ModelVariant
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TextDetector @Inject constructor(
    private val sessionManager: OnnxSessionManager,
    private val preprocessor: ImagePreprocessor,
    private val decoder: DbNetDecoder
) {

    fun detect(bitmap: Bitmap, variant: ModelVariant): List<List<PointF>> {
        val (detSession, _) = sessionManager.getOrLoadSessions(variant)
        val prep = preprocessor.preprocessForDetection(bitmap)

        val inputTensor = OnnxTensor.createTensor(
            sessionManager.env,
            FloatBuffer.wrap(prep.inputData),
            longArrayOf(1, 3, prep.scaledH.toLong(), prep.scaledW.toLong())
        )

        val outputName = detSession.outputNames.first()
        val result = detSession.run(mapOf("x" to inputTensor))

        result.use { r ->
            val outputTensor = r.get(outputName).get() as OnnxTensor
            val shape = outputTensor.info.shape
            val mapH = shape[2].toInt()
            val mapW = shape[3].toInt()
            val buf = outputTensor.floatBuffer
            val probMap = FloatArray(buf.remaining()).also { buf.get(it) }

            // PaddleOCR DBPostProcess defaults: thresh=0.3, box_thresh=0.6, unclip_ratio=1.5
            val boxThresh = if (variant == ModelVariant.TINY) 0.5f else 0.6f
            return decoder.decode(
                probMap, mapH, mapW,
                origW = bitmap.width, origH = bitmap.height,
                scaledW = prep.scaledW, scaledH = prep.scaledH,
                thresh = 0.3f, boxThresh = boxThresh, unclipRatio = 1.5f
            )
        }
    }
}
