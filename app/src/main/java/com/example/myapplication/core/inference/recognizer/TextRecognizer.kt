package com.example.myapplication.core.inference.recognizer

import ai.onnxruntime.OnnxTensor
import android.content.Context
import android.graphics.Bitmap
import com.example.myapplication.core.inference.OnnxSessionManager
import com.example.myapplication.core.inference.preprocessing.ImagePreprocessor
import com.example.myapplication.domain.model.ModelVariant
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TextRecognizer @Inject constructor(
    private val sessionManager: OnnxSessionManager,
    private val preprocessor: ImagePreprocessor,
    private val ctcDecoder: CtcDecoder,
    @ApplicationContext private val context: Context
) {

    // PaddleOCR CTC vocabulary = ["blank"] + dict + [" "] (use_space_char). The dict file
    // holds only the middle part, so we append the trailing space class here. The leading
    // blank is handled by CtcDecoder mapping class index 0 -> skip and index i -> chars[i-1].
    private val tinyChars: List<String> by lazy {
        CharacterDictionary.loadFromYaml(
            context.assets.open("models/tiny_rec_inference.yml").bufferedReader().readText()
        ) + " "
    }

    private val mediumChars: List<String> by lazy {
        CharacterDictionary.loadFromYaml(
            context.assets.open("models/medium_rec_inference.yml").bufferedReader().readText()
        ) + " "
    }

    fun recognize(crop: Bitmap, variant: ModelVariant): Pair<String, Float> {
        val (_, recSession) = sessionManager.getOrLoadSessions(variant)
        val chars = if (variant == ModelVariant.TINY) tinyChars else mediumChars

        val (inputData, inputW) = preprocessor.preprocessForRecognition(crop)

        val inputTensor = OnnxTensor.createTensor(
            sessionManager.env,
            FloatBuffer.wrap(inputData),
            longArrayOf(1, 3, 48, inputW.toLong())
        )

        val result = recSession.run(mapOf("x" to inputTensor))

        result.use { r ->
            val outputOpt = r.get("label_ctc")
            val outputTensor = (if (outputOpt.isPresent) outputOpt.get()
            else r.iterator().next().value) as OnnxTensor
            val shape = outputTensor.info.shape
            val T = shape[1].toInt()
            val C = shape[2].toInt()
            val buf = outputTensor.floatBuffer
            val arr = FloatArray(buf.remaining()).also { buf.get(it) }
            return ctcDecoder.decode(arr, T, C, chars)
        }
    }
}
