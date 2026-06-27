package com.xception.ppocr.domain.repository

import android.graphics.Bitmap
import com.xception.ppocr.domain.model.DownloadState
import com.xception.ppocr.domain.model.ModelVariant
import com.xception.ppocr.domain.model.OcrResult
import kotlinx.coroutines.flow.Flow

interface OcrRepository {
    suspend fun recognizeText(bitmap: Bitmap, model: ModelVariant): List<OcrResult>
    fun getMediumModelDownloadState(): Flow<DownloadState>
    suspend fun downloadMediumModels()
    fun mediumModelsExist(): Boolean
}
