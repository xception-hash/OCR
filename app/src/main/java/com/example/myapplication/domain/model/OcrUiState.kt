package com.example.myapplication.domain.model

import android.graphics.Bitmap

sealed class OcrUiState {
    object Idle : OcrUiState()
    data class ImageLoaded(val bitmap: Bitmap) : OcrUiState()
    data class Processing(val bitmap: Bitmap?) : OcrUiState()
    data class Downloading(val progress: Float) : OcrUiState()
    data class NeedsDownload(val variant: ModelVariant) : OcrUiState()
    data class Success(
        val bitmap: Bitmap,
        val results: List<OcrResult>,
        val selectedIndices: Set<Int>
    ) : OcrUiState()
    data class Error(val message: String) : OcrUiState()
}
