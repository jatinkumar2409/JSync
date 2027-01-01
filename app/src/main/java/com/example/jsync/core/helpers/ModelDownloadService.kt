package com.example.jsync.core.helpers

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.jsync.MainActivity
import com.example.jsync.R
import com.example.jsync.domain.model.ModelDownloadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.Locale

class ModelDownloadService : Service(), KoinComponent {

    companion object {
        private const val TAG = "ModelDownloadService"

        const val ACTION_START_DOWNLOAD = "com.example.jsync.action.START_MODEL_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.jsync.action.CANCEL_MODEL_DOWNLOAD"

        private const val DOWNLOAD_CHANNEL_ID = "jsync_model_download"
        private const val DOWNLOAD_CHANNEL_NAME = "AI Model Download"
        private const val DOWNLOAD_NOTIFICATION_ID = 4001
        private const val RESULT_NOTIFICATION_ID = 4002

        private const val OPEN_APP_REQUEST_CODE = 4101
        private const val CANCEL_REQUEST_CODE = 4102

        private const val PROGRESS_NOTIFY_INTERVAL_MS = 500L

        fun startDownload(context: Context) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelDownload(context: Context) {
            val intent = Intent(context, ModelDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
            }
            runCatching {
                context.startService(intent)
            }.onFailure { error ->
                Log.w(TAG, "Failed to deliver cancel intent to service: ${error.message}")
            }
        }
    }

    private val modelDownloader: ModelDownloader by inject()
    private val notificationHelper: NotificationHelper by inject()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var isForegroundActive = false
    private var lastNotificationUpdateMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureDownloadNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> handleCancelDownload(startId)
            ACTION_START_DOWNLOAD, null -> handleStartDownload()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service timeout reached for startId=$startId")
        downloadJob?.cancel()
        downloadJob = null
        modelDownloader.deleteTempFile()
        modelDownloader.setDownloadState(
            ModelDownloadState.Error("Download timed out. Please retry.")
        )
        stopForegroundAndSelf(startId)
    }

    override fun onDestroy() {
        downloadJob?.cancel()
        downloadJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStartDownload() {
        // Always promote to foreground immediately when invoked via startForegroundService.
        promoteToForeground(
            buildProgressNotification(
                downloadedBytes = 0L,
                totalBytes = -1L,
                progress = 0f
            )
        )

        if (downloadJob?.isActive == true) {
            Log.d(TAG, "Model download is already in progress")
            return
        }

        if (modelDownloader.isModelDownloaded()) {
            modelDownloader.setDownloadState(ModelDownloadState.AlreadyDownloaded)
            stopForegroundAndSelf(null)
            return
        }

        lastNotificationUpdateMs = 0L
        modelDownloader.setDownloadState(ModelDownloadState.Downloading(0L, -1L, 0f))

        lateinit var currentJob: Job
        currentJob = serviceScope.launch {
            try {
                val result = modelDownloader.downloadModel { downloadedBytes, totalBytes ->
                    val progress = if (totalBytes > 0L) {
                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    modelDownloader.setDownloadState(
                        ModelDownloadState.Downloading(
                            downloadedBytes = downloadedBytes,
                            totalBytes = totalBytes,
                            progress = progress
                        )
                    )
                    maybeUpdateProgressNotification(downloadedBytes, totalBytes, progress)
                }

                if (result.isSuccess) {
                    modelDownloader.setDownloadState(ModelDownloadState.Success)
                    postCompletionNotification(
                        title = "AI Model Downloaded",
                        body = "On-device AI model is ready to use."
                    )
                } else {
                    val errorMsg = result.exceptionOrNull()?.localizedMessage ?: "Download failed"
                    modelDownloader.setDownloadState(ModelDownloadState.Error(errorMsg))
                    postCompletionNotification(
                        title = "AI Model Download Failed",
                        body = errorMsg
                    )
                }
            } catch (cancelled: CancellationException) {
                Log.i(TAG, "Download coroutine cancelled cleanly")
                modelDownloader.deleteTempFile()
                modelDownloader.refreshStatus()
                throw cancelled
            } finally {
                if (downloadJob === currentJob) {
                    downloadJob = null
                    stopForegroundAndSelf(null)
                }
            }
        }
        downloadJob = currentJob
    }

    private fun handleCancelDownload(startId: Int) {
        Log.i(TAG, "Cancel action received for model download")
        downloadJob?.cancel()
        downloadJob = null
        modelDownloader.deleteTempFile()
        modelDownloader.setDownloadState(
            if (modelDownloader.isModelDownloaded()) {
                ModelDownloadState.AlreadyDownloaded
            } else {
                ModelDownloadState.Idle
            }
        )
        stopForegroundAndSelf(startId)
    }

    private fun promoteToForeground(notification: Notification) {
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            DOWNLOAD_NOTIFICATION_ID,
            notification,
            foregroundType
        )
        isForegroundActive = true
    }

    private fun stopForegroundAndSelf(startId: Int?) {
        if (isForegroundActive) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundActive = false
        } else {
            NotificationManagerCompat.from(this).cancel(DOWNLOAD_NOTIFICATION_ID)
        }
        if (startId != null) {
            stopSelfResult(startId)
        } else {
            stopSelf()
        }
    }

    @SuppressLint("MissingPermission")
    private fun maybeUpdateProgressNotification(
        downloadedBytes: Long,
        totalBytes: Long,
        progress: Float
    ) {
        val now = SystemClock.elapsedRealtime()
        val elapsedEnough = now - lastNotificationUpdateMs >= PROGRESS_NOTIFY_INTERVAL_MS

        if (!elapsedEnough && downloadedBytes > 0L) {
            return
        }

        lastNotificationUpdateMs = now

        if (!notificationHelper.isNotificationPermissionGranted()) {
            return
        }

        NotificationManagerCompat.from(this).notify(
            DOWNLOAD_NOTIFICATION_ID,
            buildProgressNotification(downloadedBytes, totalBytes, progress)
        )
    }

    private fun buildProgressNotification(
        downloadedBytes: Long,
        totalBytes: Long,
        progress: Float
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ModelDownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            CANCEL_REQUEST_CODE,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val indeterminate = totalBytes <= 0L
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        val contentText = if (indeterminate) {
            if (downloadedBytes > 0L) {
                "Downloading AI Model (${formatBytes(downloadedBytes)})..."
            } else {
                "Preparing AI Model download..."
            }
        } else {
            "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)} ($percent%)"
        }

        return NotificationCompat.Builder(this, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Downloading AI Model")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent, indeterminate)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                cancelPendingIntent
            )
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun postCompletionNotification(title: String, body: String) {
        if (!notificationHelper.isNotificationPermissionGranted()) return

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .build()

        NotificationManagerCompat.from(this).notify(RESULT_NOTIFICATION_ID, notification)
    }

    private fun ensureDownloadNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    DOWNLOAD_CHANNEL_ID,
                    DOWNLOAD_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows progress for downloading the on-device AI model"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0))
            .toInt()
            .coerceIn(0, units.size - 1)
        val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
        return String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    }
}
