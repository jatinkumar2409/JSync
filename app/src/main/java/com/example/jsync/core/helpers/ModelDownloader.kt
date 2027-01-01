package com.example.jsync.core.helpers

import android.content.Context
import android.util.Log
import com.example.jsync.domain.model.ModelDownloadState
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Protocol
import java.io.File

class ModelDownloader(context: Context) {

    companion object {
        private const val TAG = "ModelDownloader"

        private const val MODEL_FILENAME =
            "Gemma4-E2B-it-gpu.litertlm"

        private const val MODEL_URL =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"

        private const val MIN_MODEL_SIZE = 10_000_000L
    }

    private val appContext = context.applicationContext

    private val client = HttpClient(OkHttp) {
        engine {
            config {
                protocols(listOf(Protocol.HTTP_1_1))
            }
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 60_000
            requestTimeoutMillis = 600_000
            socketTimeoutMillis = 600_000
        }
    }

    private val modelDir
        get() = File(appContext.filesDir, "models").apply { mkdirs() }

    private val _downloadState = MutableStateFlow<ModelDownloadState>(
        if (isModelDownloaded()) ModelDownloadState.AlreadyDownloaded else ModelDownloadState.Idle
    )
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    fun getModelFile() = File(modelDir, MODEL_FILENAME)

    private fun getTempFile() = File(modelDir, "$MODEL_FILENAME.tmp")

    fun isModelDownloaded(): Boolean {
        val file = getModelFile()

        if (file.exists() && file.length() < MIN_MODEL_SIZE) {
            file.delete()
        }

        return file.exists()
    }

    fun refreshStatus() {
        val current = _downloadState.value
        if (current is ModelDownloadState.Downloading) return
        _downloadState.value = if (isModelDownloaded()) {
            if (current is ModelDownloadState.Success) {
                ModelDownloadState.Success
            } else {
                ModelDownloadState.AlreadyDownloaded
            }
        } else {
            ModelDownloadState.Idle
        }
    }

    fun setDownloadState(state: ModelDownloadState) {
        _downloadState.value = state
    }

    fun deleteTempFile() {
        getTempFile().delete()
    }

    suspend fun downloadModel(
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val destination = getModelFile()
        val temp = getTempFile()
        try {
            temp.delete()

            client.prepareGet(MODEL_URL).execute { response ->
                check(response.status.isSuccess()) {
                    "Download failed: HTTP ${response.status.value}"
                }

                val total = response.headers[HttpHeaders.ContentLength]
                    ?.toLongOrNull() ?: -1L

                var downloaded = 0L
                val buffer = ByteArray(32 * 1024)

                response.bodyAsChannel().let { channel ->
                    temp.outputStream().buffered().use { output ->
                        onProgress(0L, total)

                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = channel.readAvailable(buffer)

                            if (count == -1) break
                            if (count == 0) continue

                            output.write(buffer, 0, count)
                            downloaded += count

                            onProgress(downloaded, total)
                        }
                    }
                }

                check(downloaded >= MIN_MODEL_SIZE) {
                    "Invalid model file: $downloaded bytes"
                }

                check(total == -1L || downloaded == total) {
                    "Incomplete download: $downloaded / $total bytes"
                }
            }

            if (destination.exists()) {
                destination.delete()
            }

            check(temp.renameTo(destination)) {
                "Failed to save model file"
            }

            Log.i(TAG, "Model downloaded: ${destination.absolutePath}")
            Result.success(destination)
        } catch (e: CancellationException) {
            temp.delete()
            Log.i(TAG, "Model download cancelled")
            throw e
        } catch (e: Throwable) {
            temp.delete()
            Log.e(TAG, "Model download failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun deleteModel(): Boolean {
        val tempDeleted = getTempFile().delete()
        val modelDeleted = getModelFile().delete()
        refreshStatus()
        return tempDeleted || modelDeleted
    }

    fun close() {
        client.close()
    }
}
