package com.example.myapplication.presentation.ocr

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.domain.model.ModelVariant

@Composable
fun ModelSelectionBar(
    selectedVariant: ModelVariant,
    isDownloading: Boolean,
    downloadProgress: Float,
    onSelect: (ModelVariant) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedVariant == ModelVariant.TINY,
            onClick = { onSelect(ModelVariant.TINY) },
            label = { Text("Tiny") }
        )
        Spacer(Modifier.width(12.dp))
        Box(contentAlignment = Alignment.Center) {
            FilterChip(
                selected = selectedVariant == ModelVariant.MEDIUM,
                onClick = { onSelect(ModelVariant.MEDIUM) },
                label = {
                    Text(if (isDownloading) "Medium ${(downloadProgress * 100).toInt()}%" else "Medium")
                }
            )
            if (isDownloading) {
                CircularProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            }
        }
    }
}
