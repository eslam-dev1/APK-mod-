package com.example.apkgod.data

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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.apkgod.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Foreground Android Service powered by OkHttp + Kotlin Coroutines that performs large model
 * direct-link downloads (.gguf / .litertlm) reliably in the background with system progress
 * notification updates and live UI state streaming via [LocalLlamaManager.downloadState].
 */
class ModelDownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeDownloadJob: Job? = null
    private var notificationObserverJob: Job? = null
    private val lastNotificationUpdateMs = AtomicLong(0L)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                activeDownloadJob?.cancel()
                activeDownloadJob = null
                notificationObserverJob?.cancel()
                notificationObserverJob = null
                LocalLlamaManager.cancelDownload()
                stopForegroundSafely()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_DOWNLOAD -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty().trim()
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME).orEmpty().trim()
                val modelId = intent.getStringExtra(EXTRA_MODEL_ID)?.takeIf { it.isNotBlank() }
                val minValidBytes = intent.getLongExtra(EXTRA_MIN_VALID_BYTES, DEFAULT_MIN_VALID_BYTES)

                if (url.isBlank() || fileName.isBlank()) {
                    stopForegroundSafely()
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (!startForegroundWithNotification(
                        buildProgressNotification(
                            fileName = fileName,
                            progress = DownloadProgress(
                                isDownloading = true,
                                isBackgroundServiceActive = true,
                                statusLabel = "Connecting...",
                                activeFileName = fileName,
                                activeModelId = modelId,
                                activeUrl = url
                            )
                        )
                    )
                ) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }

                activeDownloadJob?.cancel()
                notificationObserverJob?.cancel()
                lastNotificationUpdateMs.set(0L)

                notificationObserverJob = serviceScope.launch {
                    LocalLlamaManager.downloadState.collectLatest { state ->
                        if (state != null && state.isDownloading) {
                            val now = System.currentTimeMillis()
                            val prev = lastNotificationUpdateMs.get()
                            if (now - prev >= 550L || prev == 0L || state.progressFraction >= 0.99f) {
                                lastNotificationUpdateMs.set(now)
                                val notification = buildProgressNotification(
                                    fileName = state.activeFileName ?: fileName,
                                    progress = state
                                )
                                runCatching {
                                    notificationManager()?.notify(PROGRESS_NOTIFICATION_ID, notification)
                                }
                            }
                        }
                    }
                }

                activeDownloadJob = serviceScope.launch {
                    try {
                        val result = LocalLlamaManager.downloadFromUrl(
                            context = applicationContext,
                            url = url,
                            fileName = fileName,
                            modelId = modelId,
                            minValidBytes = minValidBytes,
                            isBackgroundService = true
                        )
                        notificationObserverJob?.cancel()
                        stopForegroundSafely()
                        if (result.isSuccess) {
                            val savedFile = result.getOrThrow()
                            runCatching {
                                SettingsRepository(applicationContext).saveSelectedLocalModelPath(savedFile.absolutePath)
                            }
                            postOutcomeNotification(
                                title = "Model Ready: ${savedFile.name}",
                                message = "${LocalModelCatalog.formatBytes(savedFile.length())} downloaded in background. Tap to load.",
                                isSuccess = true
                            )
                        } else {
                            val err = result.exceptionOrNull()
                            if (err !is CancellationException) {
                                postOutcomeNotification(
                                    title = "Download Failed: $fileName",
                                    message = err?.localizedMessage ?: "Unable to finish background download.",
                                    isSuccess = false
                                )
                            }
                        }
                    } catch (_: CancellationException) {
                        notificationObserverJob?.cancel()
                        stopForegroundSafely()
                    } catch (e: Exception) {
                        Log.e(TAG, "Background model download error", e)
                        notificationObserverJob?.cancel()
                        stopForegroundSafely()
                        postOutcomeNotification(
                            title = "Download Failed: $fileName",
                            message = e.localizedMessage ?: "Unexpected download error.",
                            isSuccess = false
                        )
                    } finally {
                        stopSelf(startId)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        notificationObserverJob?.cancel()
        activeDownloadJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithNotification(notification: Notification): Boolean {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, fgsType)
            true
        }.getOrElse { err ->
            Log.e(TAG, "Failed to enter foreground state for model download", err)
            false
        }
    }

    private fun stopForegroundSafely() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun notificationManager(): NotificationManager? =
        getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Model Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background progress for local GGUF and LiteRT-LM model downloads"
                setShowBadge(false)
            }
            notificationManager()?.createNotificationChannel(channel)
        }
    }

    private fun buildContentPendingIntent(): PendingIntent {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(this, 1001, launchIntent, flags)
    }

    private fun buildCancelPendingIntent(): PendingIntent {
        val cancelIntent = Intent(this, ModelDownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getService(this, 1002, cancelIntent, flags)
    }

    private fun buildProgressNotification(fileName: String, progress: DownloadProgress): Notification {
        val hasTotal = progress.totalBytes > 0L
        val pct = (progress.progressFraction.coerceIn(0f, 1f) * 100f).roundToInt()
        val sizePart = if (hasTotal) {
            "${LocalModelCatalog.formatBytes(progress.downloadedBytes)} / ${LocalModelCatalog.formatBytes(progress.totalBytes)} ($pct%)"
        } else if (progress.downloadedBytes > 0L) {
            LocalModelCatalog.formatBytes(progress.downloadedBytes)
        } else {
            progress.statusLabel.ifBlank { "Connecting..." }
        }
        val detailLine = buildString {
            append(sizePart)
            if (progress.speedText.isNotBlank() && progress.speedText != "Starting") {
                append(" · ${progress.speedText}")
            }
            if (progress.etaText.isNotBlank()) {
                append(" · ${progress.etaText}")
            }
        }
        val maxProgress = 1000
        val currentProgress = (progress.progressFraction.coerceIn(0f, 1f) * maxProgress).roundToInt()

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading $fileName")
            .setContentText(detailLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailLine))
            .setProgress(maxProgress, currentProgress, !hasTotal)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(buildContentPendingIntent())
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                buildCancelPendingIntent()
            )
            .build()
    }

    private fun postOutcomeNotification(title: String, message: String, isSuccess: Boolean) {
        val icon = if (isSuccess) {
            android.R.drawable.stat_sys_download_done
        } else {
            android.R.drawable.stat_notify_error
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(buildContentPendingIntent())
            .build()
        runCatching {
            notificationManager()?.notify(OUTCOME_NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "ModelDownloadService"
        private const val CHANNEL_ID = "model_downloads"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val OUTCOME_NOTIFICATION_ID = 4102
        private const val DEFAULT_MIN_VALID_BYTES = 1024L * 1024L

        const val ACTION_START_DOWNLOAD = "com.example.apkgod.action.START_MODEL_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.apkgod.action.CANCEL_MODEL_DOWNLOAD"

        const val EXTRA_URL = "extra_model_url"
        const val EXTRA_FILE_NAME = "extra_model_file_name"
        const val EXTRA_MODEL_ID = "extra_model_id"
        const val EXTRA_MIN_VALID_BYTES = "extra_min_valid_bytes"

        fun createStartIntent(
            context: Context,
            url: String,
            fileName: String,
            modelId: String? = null,
            minValidBytes: Long = DEFAULT_MIN_VALID_BYTES
        ): Intent = Intent(context, ModelDownloadForegroundService::class.java).apply {
            action = ACTION_START_DOWNLOAD
            putExtra(EXTRA_URL, url)
            putExtra(EXTRA_FILE_NAME, fileName)
            putExtra(EXTRA_MODEL_ID, modelId.orEmpty())
            putExtra(EXTRA_MIN_VALID_BYTES, minValidBytes)
        }

        fun enqueueDownload(
            context: Context,
            url: String,
            fileName: String,
            modelId: String? = null,
            minValidBytes: Long = DEFAULT_MIN_VALID_BYTES
        ): Boolean = runCatching {
            val intent = createStartIntent(
                context = context,
                url = url,
                fileName = fileName,
                modelId = modelId,
                minValidBytes = minValidBytes
            )
            ContextCompat.startForegroundService(context, intent)
            true
        }.getOrElse { err ->
            Log.w(TAG, "Unable to start foreground download service, using fallback coroutine", err)
            false
        }

        fun cancelDownload(context: Context) {
            LocalLlamaManager.cancelDownload()
            runCatching {
                val intent = Intent(context, ModelDownloadForegroundService::class.java).apply {
                    action = ACTION_CANCEL_DOWNLOAD
                }
                context.startService(intent)
            }
        }
    }
}
