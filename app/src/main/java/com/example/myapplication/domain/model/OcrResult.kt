package com.example.myapplication.domain.model

import android.graphics.PointF

data class OcrResult(
    val text: String,
    val confidence: Float,
    val polygon: List<PointF>
)
