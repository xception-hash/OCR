package com.xception.ppocr.domain.usecase

import android.graphics.Bitmap
import com.xception.ppocr.domain.model.ModelVariant
import com.xception.ppocr.domain.model.OcrResult
import com.xception.ppocr.domain.repository.OcrRepository
import javax.inject.Inject

class RecognizeTextUseCase @Inject constructor(
    private val repository: OcrRepository
) {
    suspend operator fun invoke(bitmap: Bitmap, model: ModelVariant): List<OcrResult> =
        repository.recognizeText(bitmap, model)
}
