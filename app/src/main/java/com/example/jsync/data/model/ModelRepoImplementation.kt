package com.example.jsync.data.model

import com.example.jsync.core.helpers.ModelDownloader
import com.example.jsync.domain.model.ModelRepository
import java.io.File

class ModelRepoImplementation(
    private val modelDownloader: ModelDownloader
) : ModelRepository {

    override fun isModelDownloaded(): Boolean {
        return modelDownloader.isModelDownloaded()
    }

    override fun getModelFile(): File {
        return modelDownloader.getModelFile()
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
