package com.example.jsync.domain.model

import java.io.File

interface ModelRepository {
    fun isModelDownloaded(): Boolean
    fun getModelFile(): File
    suspend fun downloadModel(
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File>
    fun deleteModel(): Boolean
}
