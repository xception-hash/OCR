package com.example.myapplication.presentation.ocr

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(viewModel: OcrViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedVariant by viewModel.currentModel.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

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
                    is OcrUiState.Processing -> s.bitmap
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
                }

                if (uiState is OcrUiState.Processing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            Text(
                                text = "Running OCR…",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else if (uiState is OcrUiState.Idle) {
                    Button(onClick = { imagePicker.launch(arrayOf("image/*")) }) {
                        Text("Select Image")
                    }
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

            val successState = uiState as? OcrUiState.Success
            val showBottomRow = uiState is OcrUiState.Success || uiState is OcrUiState.Processing

            if (showBottomRow) {
                val selectedCount = successState?.selectedIndices?.size ?: 0
                val hasSelection = selectedCount > 0
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Contextual status line: selection count + secondary actions.
                    if (successState != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (hasSelection) "$selectedCount selected"
                                       else "Tap any text to select",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasSelection) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { viewModel.copyAll(clipboard) }) {
                                        Text("Copy all", maxLines = 1)
                                    }
                                    TextButton(onClick = { viewModel.clearSelection() }) {
                                        Text("Deselect", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // Primary action row: equal-width, never overflows.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { imagePicker.launch(arrayOf("image/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("New Image", maxLines = 1)
                        }
                        if (successState != null) {
                            Button(
                                onClick = {
                                    if (hasSelection) viewModel.copySelected(clipboard)
                                    else viewModel.copyAll(clipboard)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (hasSelection) "Copy ($selectedCount)" else "Copy All",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
