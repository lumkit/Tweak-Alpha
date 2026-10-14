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
import io.github.lumkit.tweak.common.feature.Dex2oatMode
import io.github.lumkit.tweak.common.feature.dex2oatCommandScript
import io.github.lumkit.tweak.common.feature.dex2oatMode
import io.github.lumkit.tweak.common.feature.parseDex2oatExit
import io.github.lumkit.tweak.common.shell.ReusableShells
import io.github.lumkit.tweak.common.utils.logE
import io.github.lumkit.tweak.common.utils.startSmartService
import io.github.lumkit.tweak.shared.R
import io.github.lumkit.tweak.ui.screen.advance.Dex2oatSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import tweak_alpha.shared.generated.resources.Res
import tweak_alpha.shared.generated.resources.text_dex2oat_compiling
import tweak_alpha.shared.generated.resources.text_dex2oat_failed
import tweak_alpha.shared.generated.resources.text_dex2oat_notification_title
import tweak_alpha.shared.generated.resources.text_dex2oat_success

class Dex2oatService : BaseService() {

    companion object {
        private const val TAG = "Dex2oatService"
        private const val CHANNEL_ID = "TweakAlphaDex2oatService"
        private const val NOTIFICATION_ID = 1300
        private const val RESULT_NOTIFICATION_ID = 1301
        private const val SHELL_KEY = "dex2oat"
        private const val LISTENER = "dex2oat"

        internal const val ACTION_START = "io.github.lumkit.tweak.service.Dex2oatService.ACTION_START"
        internal const val EXTRA_MODE = "EXTRA_MODE"

        fun start(mode: Dex2oatMode) {
            val intent = Intent(application, Dex2oatService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode.name)
            }
            application.startSmartService(intent)
        }
    }

    private val serviceExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logE(throwable.stackTraceToString(), throwable, TAG)
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + serviceExceptionHandler)
    private var compileJob: Job? = null
    private val notificationManager by lazy {
        getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mode = intent?.takeIf { it.action == ACTION_START }
            ?.getStringExtra(EXTRA_MODE)
            ?.let(::dex2oatMode)
        if (mode == null) {
            if (compileJob?.isActive != true) {
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (compileJob?.isActive == true) {
            return START_NOT_STICKY
        }
        tryStartForeground()
        startCompile(mode)
        return START_NOT_STICKY
    }

    private fun startCompile(mode: Dex2oatMode) {
        compileJob = serviceScope.launch {
            val modeTitle = getString(mode.title)
            val notificationTitle = getString(Res.string.text_dex2oat_notification_title)
            val runningText = getString(Res.string.text_dex2oat_compiling, modeTitle)
            Dex2oatSession.begin(mode.name)
            notifyProgress(notificationTitle, runningText)
            val shell = ReusableShells.getInstance(SHELL_KEY, redirectErrorStream = true)
            shell.addOnReadLineListener(LISTENER) { line ->
                Dex2oatSession.onOutput(line)
                val processed = Dex2oatSession.state.value.processed
                if (processed > 0 && processed % 5 == 0) {
                    notifyProgress(notificationTitle, "$runningText · $processed")
                }
            }
            try {
                val output = shell.commitCmdSync(dex2oatCommandScript(mode))
                val exit = parseDex2oatExit(output)
                val detail = Dex2oatSession.state.value.detail
                val message = if (exit == 0) {
                    getString(Res.string.text_dex2oat_success, modeTitle)
                } else {
                    getString(
                        Res.string.text_dex2oat_failed,
                        modeTitle,
                        detail.ifBlank { "exit ${exit ?: -1}" },
                    )
                }
                notifyResult(notificationTitle, message)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logE(throwable.stackTraceToString(), throwable, TAG)
                notifyResult(
                    notificationTitle,
                    getString(
                        Res.string.text_dex2oat_failed,
                        modeTitle,
                        throwable.message ?: "exit -1",
                    ),
                )
            } finally {
                shell.removeOnReadLineListener(LISTENER)
                Dex2oatSession.finish()
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_dex2oat),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_dex2oat_description)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun tryStartForeground() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.channel_dex2oat))
            .setContentText(getString(R.string.channel_dex2oat_description))
            .setSmallIcon(R.mipmap.ic_logo_round)
            .setContentIntent(mainPendingIntent())
            .setOngoing(true)
            .setProgress(0, 0, true)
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

    private fun notifyProgress(title: String, text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_logo_round)
            .setContentIntent(mainPendingIntent())
            .setOngoing(true)
            .setProgress(0, 0, true)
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
        compileJob?.cancel()
        Dex2oatSession.finish()
        runCatching { stopForegroundCompat() }
    }

    override fun onDestroy() {
        compileJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
