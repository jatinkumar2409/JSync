
package com.example.jsync.core.helpers

import android.content.Context
import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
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

    fun getModelFile() = File(modelDir, MODEL_FILENAME)

    fun isModelDownloaded(): Boolean {
        val file = getModelFile()

        if (file.exists() && file.length() < MIN_MODEL_SIZE) {
            file.delete()
        }

        return file.exists()
    }

    suspend fun downloadModel(
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destination = getModelFile()
            val temp = File(modelDir, "$MODEL_FILENAME.tmp")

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

            destination
        }
    }

    fun deleteModel(): Boolean {
        val tempDeleted = File(modelDir, "$MODEL_FILENAME.tmp").delete()
        val modelDeleted = getModelFile().delete()
        return tempDeleted || modelDeleted
    }

    fun close() {
        client.close()
    }
}
