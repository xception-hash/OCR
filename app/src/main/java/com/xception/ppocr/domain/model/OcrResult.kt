package com.xception.ppocr.domain.model

import android.graphics.PointF

data class OcrResult(
    val text: String,
    val confidence: Float,
    val polygon: List<PointF>
)
