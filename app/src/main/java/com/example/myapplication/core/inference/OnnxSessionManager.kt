package com.example.myapplication.core.inference

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import com.example.myapplication.BuildConfig
import com.example.myapplication.domain.model.ModelVariant
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnnxSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) : AutoCloseable {

    val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var currentVariant: ModelVariant? = null

    @Synchronized
    fun getOrLoadSessions(variant: ModelVariant): Pair<OrtSession, OrtSession> {
        if (currentVariant != variant || detSession == null || recSession == null) {
            detSession?.close()
            recSession?.close()
            detSession = loadSession(variant, isDetector = true)
            recSession = loadSession(variant, isDetector = false)
            currentVariant = variant
            logTensorInfo()
        }
        return Pair(detSession!!, recSession!!)
    }

    private fun loadSession(variant: ModelVariant, isDetector: Boolean): OrtSession {
        val bytes = when {
            variant == ModelVariant.TINY && isDetector ->
                context.assets.open("models/tiny_det.onnx").readBytes()
            variant == ModelVariant.TINY && !isDetector ->
                context.assets.open("models/tiny_rec.onnx").readBytes()
            variant == ModelVariant.MEDIUM && isDetector ->
                if (BuildConfig.LOAD_MODELS_FROM_ASSETS)
                    context.assets.open("models/medium_det.onnx").readBytes()
                else
                    File(context.filesDir, "models/medium_det.onnx").readBytes()
            else ->
                if (BuildConfig.LOAD_MODELS_FROM_ASSETS)
                    context.assets.open("models/medium_rec.onnx").readBytes()
                else
                    File(context.filesDir, "models/medium_rec.onnx").readBytes()
        }
        val opts = OrtSession.SessionOptions()
        return env.createSession(bytes, opts)
    }

    private fun logTensorInfo() {
        val det = detSession ?: return
        val rec = recSession ?: return
        Log.i(TAG, "Det inputs : ${det.inputNames}")
        Log.i(TAG, "Det outputs: ${det.outputNames}")
        Log.i(TAG, "Rec inputs : ${rec.inputNames}")
        Log.i(TAG, "Rec outputs: ${rec.outputNames}")
    }

    override fun close() {
        detSession?.close()
        recSession?.close()
        env.close()
    }

    companion object {
        private const val TAG = "OnnxSessionManager"
    }
}
