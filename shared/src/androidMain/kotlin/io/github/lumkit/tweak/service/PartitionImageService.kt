package io.github.lumkit.tweak.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import io.github.lumkit.tweak.MainActivity
import io.github.lumkit.tweak.application
import io.github.lumkit.tweak.common.base.BaseService
import io.github.lumkit.tweak.common.feature.PARTITION_FAIL_COPY
import io.github.lumkit.tweak.common.feature.PARTITION_FAIL_IMAGE
import io.github.lumkit.tweak.common.feature.PARTITION_FAIL_MISSING
import io.github.lumkit.tweak.common.feature.PARTITION_FAIL_SPACE
import io.github.lumkit.tweak.common.feature.PARTITION_FAIL_TOO_LARGE
import io.github.lumkit.tweak.common.feature.isPartitionNodeName
import io.github.lumkit.tweak.common.feature.parsePartitionDone
import io.github.lumkit.tweak.common.feature.parsePartitionFailure
import io.github.lumkit.tweak.common.feature.parsePartitionProgress
import io.github.lumkit.tweak.common.feature.partitionBackupScript
import io.github.lumkit.tweak.common.feature.partitionFlashScript
import io.github.lumkit.tweak.common.shell.ReusableShells
import io.github.lumkit.tweak.common.utils.logE
import io.github.lumkit.tweak.common.utils.startSmartService
import io.github.lumkit.tweak.shared.R
import io.github.lumkit.tweak.ui.screen.partition.PartitionImageSession
import io.github.lumkit.tweak.ui.screen.partition.PartitionTaskKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_partition_backup_failed
import tweak_alpha.shared.generated.resources.text_partition_backup_partial
import tweak_alpha.shared.generated.resources.text_partition_backup_running
import tweak_alpha.shared.generated.resources.text_partition_backup_success
import tweak_alpha.shared.generated.resources.text_partition_fail_copy
import tweak_alpha.shared.generated.resources.text_partition_fail_image
import tweak_alpha.shared.generated.resources.text_partition_fail_missing
import tweak_alpha.shared.generated.resources.text_partition_fail_space
import tweak_alpha.shared.generated.resources.text_partition_fail_too_large
import tweak_alpha.shared.generated.resources.text_partition_flash_failed
import tweak_alpha.shared.generated.resources.text_partition_flash_success
import tweak_alpha.shared.generated.resources.text_partition_flashing
import tweak_alpha.shared.generated.resources.text_partition_notification_title

class PartitionImageService : BaseService() {

    companion object {
        private const val TAG = "PartitionImageService"
        private const val CHANNEL_ID = "TweakAlphaPartitionImageService"
        private const val NOTIFICATION_ID = 1400
        private const val RESULT_NOTIFICATION_ID = 1401
        private const val SHELL_KEY = "partition-image"
        private const val LISTENER = "partition-image"

        internal const val ACTION_FLASH = "io.github.lumkit.tweak.service.PartitionImageService.ACTION_FLASH"
        internal const val ACTION_BACKUP = "io.github.lumkit.tweak.service.PartitionImageService.ACTION_BACKUP"
        internal const val EXTRA_IMAGE = "EXTRA_IMAGE"
        internal const val EXTRA_PARTITION = "EXTRA_PARTITION"
        internal const val EXTRA_PARTITIONS = "EXTRA_PARTITIONS"
        internal const val EXTRA_DIR = "EXTRA_DIR"

        fun startFlash(imagePath: String, partition: String) {
            val intent = Intent(application, PartitionImageService::class.java).apply {
                action = ACTION_FLASH
                putExtra(EXTRA_IMAGE, imagePath)
                putExtra(EXTRA_PARTITION, partition)
            }
            application.startSmartService(intent)
        }

        fun startBackup(partitions: List<String>, outputDir: String) {
            val intent = Intent(application, PartitionImageService::class.java).apply {
                action = ACTION_BACKUP
                putStringArrayListExtra(EXTRA_PARTITIONS, ArrayList(partitions))
                putExtra(EXTRA_DIR, outputDir)
            }
            application.startSmartService(intent)
        }
    }

    private val serviceExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logE(throwable.stackTraceToString(), throwable, TAG)
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + serviceExceptionHandler)
    private var taskJob: Job? = null
    private val notificationManager by lazy {
        getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (taskJob?.isActive == true) {
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_FLASH -> {
                val image = intent.getStringExtra(EXTRA_IMAGE).orEmpty()
                val partition = intent.getStringExtra(EXTRA_PARTITION).orEmpty()
                if (image.isBlank() || !isPartitionNodeName(partition)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                tryStartForeground()
                startFlash(image, partition)
            }
            ACTION_BACKUP -> {
                val partitions = intent.getStringArrayListExtra(EXTRA_PARTITIONS).orEmpty()
                    .filter(::isPartitionNodeName)
                val dir = intent.getStringExtra(EXTRA_DIR).orEmpty()
                if (partitions.isEmpty() || dir.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                tryStartForeground()
                startBackup(partitions, dir)
            }
            else -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startFlash(imagePath: String, partition: String) {
        taskJob = serviceScope.launch {
            val title = getString(Res.string.text_partition_notification_title)
            val running = getString(Res.string.text_partition_flashing, partition)
            PartitionImageSession.begin(
                kind = PartitionTaskKind.Flash,
                label = partition,
                totalCount = 1,
                message = running,
            )
            notifyProgress(title, running, 0)
            val shell = ReusableShells.getInstance(SHELL_KEY, redirectErrorStream = true)
            shell.addOnReadLineListener(LISTENER) { line ->
                val progress = parsePartitionProgress(line) ?: return@addOnReadLineListener
                PartitionImageSession.onProgress(progress.first, progress.second)
                val percent = PartitionImageSession.state.value.progress
                if (percent % 5 == 0) {
                    notifyProgress(title, "$running · $percent%", percent)
                }
            }
            val message = try {
                val output = shell.commitCmdSync(partitionFlashScript(imagePath, partition))
                val exit = parsePartitionDone(output)
                if (exit == 0) {
                    getString(Res.string.text_partition_flash_success, partition)
                } else {
                    getString(
                        Res.string.text_partition_flash_failed,
                        partition,
                        failureText(parsePartitionFailure(output)),
                    )
                }
            } catch (cancellation: CancellationException) {
                PartitionImageSession.finish(
                    getString(
                        Res.string.text_partition_flash_failed,
                        partition,
                        failureText(PARTITION_FAIL_COPY),
                    ),
                )
                throw cancellation
            } catch (throwable: Throwable) {
                logE(throwable.stackTraceToString(), throwable, TAG)
                getString(
                    Res.string.text_partition_flash_failed,
                    partition,
                    throwable.message ?: failureText(PARTITION_FAIL_COPY),
                )
            } finally {
                shell.removeOnReadLineListener(LISTENER)
            }
            PartitionImageSession.finish(message)
            notifyResult(title, message)
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun startBackup(partitions: List<String>, outputDir: String) {
        taskJob = serviceScope.launch {
            val title = getString(Res.string.text_partition_notification_title)
            val running = getString(Res.string.text_partition_backup_running)
            PartitionImageSession.begin(
                kind = PartitionTaskKind.Backup,
                label = partitions.first(),
                totalCount = partitions.size,
                message = running,
            )
            notifyProgress(title, running, 0)
            val shell = ReusableShells.getInstance(SHELL_KEY, redirectErrorStream = true)
            var successCount = 0
            var failureCount = 0
            shell.addOnReadLineListener(LISTENER) { line ->
                val progress = parsePartitionProgress(line) ?: return@addOnReadLineListener
                PartitionImageSession.onProgress(progress.first, progress.second)
                val state = PartitionImageSession.state.value
                if (state.progress % 5 == 0) {
                    notifyProgress(
                        title,
                        "$running · ${state.label} ${state.currentIndex + 1}/${state.totalCount} · ${state.progress}%",
                        overallPercent(state.currentIndex, state.progress, state.totalCount),
                    )
                }
            }
            try {
                for ((index, partition) in partitions.withIndex()) {
                    PartitionImageSession.startItem(index, partition)
                    val output = shell.commitCmdSync(partitionBackupScript(partition, outputDir))
                    if (parsePartitionDone(output) == 0) {
                        successCount += 1
                    } else {
                        failureCount += 1
                    }
                }
            } catch (cancellation: CancellationException) {
                PartitionImageSession.finish(getString(Res.string.text_partition_backup_failed))
                throw cancellation
            } catch (throwable: Throwable) {
                logE(throwable.stackTraceToString(), throwable, TAG)
                failureCount += 1
            } finally {
                shell.removeOnReadLineListener(LISTENER)
            }
            val message = when {
                failureCount == 0 && successCount > 0 -> {
                    getString(Res.string.text_partition_backup_success, successCount, outputDir)
                }
                successCount == 0 -> getString(Res.string.text_partition_backup_failed)
                else -> getString(
                    Res.string.text_partition_backup_partial,
                    successCount,
                    failureCount,
                    outputDir,
                )
            }
            PartitionImageSession.finish(message)
            notifyResult(title, message)
            stopForegroundCompat()
            stopSelf()
        }
    }

    private suspend fun failureText(code: String?): String {
        val resource: StringResource = when (code) {
            PARTITION_FAIL_MISSING -> Res.string.text_partition_fail_missing
            PARTITION_FAIL_IMAGE -> Res.string.text_partition_fail_image
            PARTITION_FAIL_TOO_LARGE -> Res.string.text_partition_fail_too_large
            PARTITION_FAIL_SPACE -> Res.string.text_partition_fail_space
            else -> Res.string.text_partition_fail_copy
        }
        return getString(resource)
    }

    private fun overallPercent(index: Int, itemPercent: Int, total: Int): Int {
        if (total <= 0) return 0
        return (((index + itemPercent.coerceIn(0, 100) / 100.0) / total) * 100.0).toInt().coerceIn(0, 100)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_partition_image),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_partition_image_description)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun tryStartForeground() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.channel_partition_image))
            .setContentText(getString(R.string.channel_partition_image_description))
            .setSmallIcon(R.mipmap.ic_logo_round)
            .setContentIntent(mainPendingIntent())
            .setOngoing(true)
            .setProgress(100, 0, true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyProgress(title: String, text: String, progress: Int) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_logo_round)
            .setContentIntent(mainPendingIntent())
            .setOngoing(true)
            .setProgress(100, progress.coerceIn(0, 100), progress <= 0)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun notifyResult(title: String, text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.mipmap.ic_logo_round)
            .setContentIntent(mainPendingIntent())
            .setAutoCancel(true)
            .build()
        notificationManager.notify(RESULT_NOTIFICATION_ID, notification)
    }

    private fun mainPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            RESULT_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onForegroundTimeoutCleanup() {
        taskJob?.cancel()
        runCatching { stopForegroundCompat() }
    }

    override fun onDestroy() {
        taskJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
