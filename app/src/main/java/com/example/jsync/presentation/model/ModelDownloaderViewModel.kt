package com.example.jsync.presentation.model

import androidx.lifecycle.ViewModel
import com.example.jsync.domain.model.ModelDownloadState
import com.example.jsync.domain.model.ModelRepository
import kotlinx.coroutines.flow.StateFlow

class ModelDownloaderViewModel(
    private val modelRepository: ModelRepository
) : ViewModel() {

    val uiState: StateFlow<ModelDownloadState> = modelRepository.downloadState

    init {
        checkModelStatus()
    }

    fun checkModelStatus() {
        modelRepository.refreshDownloadStatus()
    }

    fun startDownload() {
        modelRepository.startDownload()
    }

    fun cancelDownload() {
        modelRepository.cancelDownload()
    }

    fun retryDownload() {
        modelRepository.startDownload()
    }
}
