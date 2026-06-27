package com.example.myapplication.presentation.ocr

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.data.repository.ModelNotReadyException
import com.example.myapplication.domain.model.DownloadState
import com.example.myapplication.domain.model.ModelVariant
import com.example.myapplication.domain.model.OcrUiState
import com.example.myapplication.domain.repository.OcrRepository
import com.example.myapplication.domain.usecase.RecognizeTextUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OcrViewModel @Inject constructor(
    private val recognizeTextUseCase: RecognizeTextUseCase,
    private val repository: OcrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<OcrUiState>(OcrUiState.Idle)
    val uiState: StateFlow<OcrUiState> = _uiState.asStateFlow()

    private var currentBitmap: Bitmap? = null
    private var ocrJob: Job? = null

    private val _currentModel = MutableStateFlow(ModelVariant.TINY)
    val currentModel: StateFlow<ModelVariant> = _currentModel.asStateFlow()

    fun onImagePicked(bitmap: Bitmap) {
        currentBitmap = bitmap
        runOcr()
    }

    fun runOcr() {
        val bitmap = currentBitmap ?: return
        ocrJob?.cancel()
        ocrJob = viewModelScope.launch {
            _uiState.value = OcrUiState.Processing(bitmap)
            try {
                val results = recognizeTextUseCase(bitmap, _currentModel.value)
                _uiState.value = OcrUiState.Success(bitmap, results, emptySet())
            } catch (e: ModelNotReadyException) {
                _uiState.value = OcrUiState.NeedsDownload(ModelVariant.MEDIUM)
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = OcrUiState.Error(e.message ?: "OCR failed")
            }
        }
    }

    fun switchModel(variant: ModelVariant) {
        if (_currentModel.value == variant) return
        _currentModel.value = variant
        if (currentBitmap != null) runOcr()
    }

    fun downloadMediumModels() {
        viewModelScope.launch {
            repository.getMediumModelDownloadState().collect { state ->
                when (state) {
                    is DownloadState.Downloading -> _uiState.value =
                        OcrUiState.Downloading(state.progress)
                    is DownloadState.Complete -> { runOcr(); return@collect }
                    is DownloadState.Error -> _uiState.value = OcrUiState.Error(state.message)
                    else -> {}
                }
            }
        }
        viewModelScope.launch { repository.downloadMediumModels() }
    }

    fun toggleSelection(index: Int) {
        val state = _uiState.value as? OcrUiState.Success ?: return
        val selected = state.selectedIndices.toMutableSet().also {
            if (index in it) it.remove(index) else it.add(index)
        }
        _uiState.value = state.copy(selectedIndices = selected)
    }

    fun clearSelection() {
        val state = _uiState.value as? OcrUiState.Success ?: return
        _uiState.value = state.copy(selectedIndices = emptySet())
    }

    fun copySelected(clipboardManager: ClipboardManager) {
        val state = _uiState.value as? OcrUiState.Success ?: return
        val text = state.selectedIndices.sorted()
            .mapNotNull { state.results.getOrNull(it)?.text }
            .joinToString("\n")
        clipboardManager.setPrimaryClip(ClipData.newPlainText("OCR", text))
    }

    fun copyAll(clipboardManager: ClipboardManager) {
        val state = _uiState.value as? OcrUiState.Success ?: return
        val text = state.results.joinToString("\n") { it.text }
        clipboardManager.setPrimaryClip(ClipData.newPlainText("OCR", text))
    }

}
