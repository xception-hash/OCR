package com.example.myapplication.data.download

import android.content.Context
import com.example.myapplication.domain.model.DownloadState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ModelDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient
) {
    companion object {
        private const val DET_URL =
            "https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/resolve/main/inference.onnx"
        private const val REC_URL =
            "https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx/resolve/main/inference.onnx"
    }

    suspend fun download(stateFlow: MutableStateFlow<DownloadState>) {
        withContext(Dispatchers.IO) {
            val modelsDir = File(context.filesDir, "models").also { it.mkdirs() }
            try {
                stateFlow.value = DownloadState.Downloading(0f)
                downloadFile(DET_URL, File(modelsDir, "medium_det.onnx")) { p ->
                    stateFlow.value = DownloadState.Downloading(p * 0.5f)
                }
                downloadFile(REC_URL, File(modelsDir, "medium_rec.onnx")) { p ->
                    stateFlow.value = DownloadState.Downloading(0.5f + p * 0.5f)
                }
                stateFlow.value = DownloadState.Complete
            } catch (e: Exception) {
                stateFlow.value = DownloadState.Error(e.message ?: "Download failed")
            }
        }
    }

    private fun downloadFile(url: String, dest: File, onProgress: (Float) -> Unit) {
        val request = Request.Builder().url(url).build()
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")

        val body = response.body ?: throw IOException("Empty response body")
        val contentLength = body.contentLength()
        val temp = File(dest.parent, "${dest.name}.tmp")
        var downloaded = 0L

        body.byteStream().use { input ->
            FileOutputStream(temp).use { output ->
                val buf = ByteArray(8192)
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    output.write(buf, 0, n)
                    downloaded += n
                    if (contentLength > 0) onProgress(downloaded.toFloat() / contentLength)
                }
            }
        }

        if (!temp.renameTo(dest)) throw IOException("Failed to rename ${temp.name}")
    }
}
