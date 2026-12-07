package com.example.jsync.presentation.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jsync.domain.model.ModelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ModelDownloadUiState {
    data object Idle : ModelDownloadUiState
    data class Downloading(
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L,
        val progress: Float = 0f
    ) : ModelDownloadUiState
    data object AlreadyDownloaded : ModelDownloadUiState
    data object Success : ModelDownloadUiState
    data class Error(val message: String) : ModelDownloadUiState
}

class ModelDownloaderViewModel(
    private val modelRepository: ModelRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ModelDownloadUiState>(ModelDownloadUiState.Idle)
    val uiState: StateFlow<ModelDownloadUiState> = _uiState.asStateFlow()

    init {
        checkModelStatus()
    }

    fun checkModelStatus() {
        if (modelRepository.isModelDownloaded()) {
            _uiState.value = ModelDownloadUiState.AlreadyDownloaded
        } else {
            _uiState.value = ModelDownloadUiState.Idle
        }
    }

    fun startDownload() {
        viewModelScope.launch {
            _uiState.value = ModelDownloadUiState.Downloading(0L, -1L, 0f)
            val result = modelRepository.downloadModel { downloadedBytes, totalBytes ->
                val progress = if (totalBytes > 0) {
                    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                _uiState.value = ModelDownloadUiState.Downloading(
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                    progress = progress
                )
            }
            if (result.isSuccess) {
                _uiState.value = ModelDownloadUiState.Success
            } else {
                _uiState.value = ModelDownloadUiState.Error(
                    result.exceptionOrNull()?.localizedMessage ?: "Download failed"
                )
            }
        }
    }

    fun retryDownload() {
        startDownload()
    }
}
