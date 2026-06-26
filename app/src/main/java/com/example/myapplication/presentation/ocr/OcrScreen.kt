package com.example.myapplication.presentation.ocr

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OcrScreen(viewModel: OcrViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedVariant by viewModel.currentModel.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bmp = BitmapFactory.decodeStream(stream)
            if (bmp != null) viewModel.onImagePicked(bmp)
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is OcrUiState.Error) {
            snackbar.showSnackbar((uiState as OcrUiState.Error).message)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("PP-OCRv6") }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Model toggle
            val isDownloading = uiState is OcrUiState.Downloading
            val downloadProgress = (uiState as? OcrUiState.Downloading)?.progress ?: 0f

            ModelSelectionBar(
                selectedVariant = selectedVariant,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                onSelect = { viewModel.switchModel(it) }
            )

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
            }

            // Image + overlays
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = when (val s = uiState) {
                    is OcrUiState.ImageLoaded -> s.bitmap
                    is OcrUiState.Success -> s.bitmap
                    else -> null
                }

                if (bitmap != null && uiState is OcrUiState.Success) {
                    val state = uiState as OcrUiState.Success
                    ImageOverlayCanvas(
                        bitmap = state.bitmap,
                        results = state.results,
                        selectedIndices = state.selectedIndices,
                        onTap = { viewModel.toggleSelection(it) },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (bitmap != null) {
                    ImageOverlayCanvas(
                        bitmap = bitmap,
                        results = emptyList(),
                        selectedIndices = emptySet(),
                        onTap = {},
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (uiState is OcrUiState.Processing) {
                    CircularProgressIndicator()
                } else if (uiState is OcrUiState.Idle) {
                    Text("Pick an image to start OCR", style = MaterialTheme.typography.bodyLarge)
                }
            }

            // NeedsDownload prompt
            if (uiState is OcrUiState.NeedsDownload) {
                Button(
                    onClick = { viewModel.downloadMediumModels() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text("Download Medium Model (~138 MB)")
                }
            }

            // Detected text chips
            val successState = uiState as? OcrUiState.Success
            if (successState != null && successState.results.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                ) {
                    itemsIndexed(successState.results) { idx, result ->
                        FilterChip(
                            selected = idx in successState.selectedIndices,
                            onClick = { viewModel.toggleSelection(idx) },
                            label = { Text(result.text, maxLines = 1) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            // Action buttons — FlowRow wraps to a second line instead of squishing the
            // last button into a sliver (which would wrap its text and inflate row height).
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                    Text("Pick Image", maxLines = 1)
                }
                if (uiState is OcrUiState.ImageLoaded || uiState is OcrUiState.Success) {
                    Button(onClick = { viewModel.runOcr() }) { Text("Run OCR", maxLines = 1) }
                }
                if (successState != null) {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    if (successState.selectedIndices.isNotEmpty()) {
                        OutlinedButton(onClick = { viewModel.copySelected(clipboard) }) {
                            Text("Copy Selected", maxLines = 1)
                        }
                    }
                    OutlinedButton(onClick = { viewModel.copyAll(clipboard) }) {
                        Text("Copy All", maxLines = 1)
                    }
                }
            }
        }
    }
}
