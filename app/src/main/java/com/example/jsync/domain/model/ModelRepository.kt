package com.example.jsync.domain.model

import kotlinx.coroutines.flow.StateFlow
import java.io.File

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState
    data class Downloading(
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L,
        val progress: Float = 0f
    ) : ModelDownloadState
    data object AlreadyDownloaded : ModelDownloadState
    data object Success : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}

interface ModelRepository {
    val downloadState: StateFlow<ModelDownloadState>
    fun isModelDownloaded(): Boolean
    fun getModelFile(): File
    fun refreshDownloadStatus()
    fun startDownload()
    fun cancelDownload()
    suspend fun downloadModel(
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File>
    fun deleteModel(): Boolean
}
