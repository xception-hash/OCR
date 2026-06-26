package com.example.myapplication.domain.repository

import android.graphics.Bitmap
import com.example.myapplication.domain.model.DownloadState
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrResult
import kotlinx.coroutines.flow.Flow

interface OcrRepository {
    suspend fun recognizeText(bitmap: Bitmap, model: ModelVariant): List<OcrResult>
    fun getMediumModelDownloadState(): Flow<DownloadState>
    suspend fun downloadMediumModels()
    fun mediumModelsExist(): Boolean
}
