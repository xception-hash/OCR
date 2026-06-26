package com.example.myapplication.domain.usecase

import android.graphics.Bitmap
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrResult
import com.example.myapplication.domain.repository.OcrRepository
import javax.inject.Inject

class RecognizeTextUseCase @Inject constructor(
    private val repository: OcrRepository
) {
    suspend operator fun invoke(bitmap: Bitmap, model: ModelVariant): List<OcrResult> =
        repository.recognizeText(bitmap, model)
}
