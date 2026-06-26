package com.example.myapplication.core.inference.recognizer

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CtcDecoder @Inject constructor() {

    // Greedy CTC: argmax per timestep, skip blank (index 0), collapse consecutive dups
    fun decode(arr: FloatArray, T: Int, C: Int, chars: List<String>): Pair<String, Float> {
        val sb = StringBuilder()
        var prev = -1
        var sumConf = 0f
        var charCount = 0

        for (t in 0 until T) {
            val offset = t * C
            var maxVal = Float.NEGATIVE_INFINITY
            var maxIdx = 0
            for (c in 0 until C) {
                val v = arr[offset + c]
                if (v > maxVal) {
                    maxVal = v
                    maxIdx = c
                }
            }
            if (maxIdx != 0 && maxIdx != prev) {
                val ch = chars.getOrElse(maxIdx - 1) { "" }
                sb.append(ch)
                sumConf += maxVal
                charCount++
            }
            prev = maxIdx
        }

        val confidence = if (charCount > 0) sumConf / charCount else 0f
        return Pair(sb.toString(), confidence)
    }
}
