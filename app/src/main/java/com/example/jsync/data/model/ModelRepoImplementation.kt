package com.example.jsync.data.model

import android.content.Context
import com.example.jsync.core.helpers.ModelDownloadService
import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.domain.model.ModelDownloadState
import com.example.jsync.domain.model.ModelRepository
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class ModelRepoImplementation(
    private val context: Context,
    private val modelDownloader: ModelDownloader
) : ModelRepository {

    override val downloadState: StateFlow<ModelDownloadState>
        get() = modelDownloader.downloadState

    override fun isModelDownloaded(): Boolean {
        return modelDownloader.isModelDownloaded()
    }

    override fun getModelFile(): File {
        return modelDownloader.getModelFile()
    }

    override fun refreshDownloadStatus() {
        modelDownloader.refreshStatus()
    }

    override fun startDownload() {
        ModelDownloadService.startDownload(context)
    }

    override fun cancelDownload() {
        ModelDownloadService.cancelDownload(context)
    }

    override suspend fun downloadModel(
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> {
        return modelDownloader.downloadModel(onProgress = onProgress)
    }

    override fun deleteModel(): Boolean {
        return modelDownloader.deleteModel()
    }
}
