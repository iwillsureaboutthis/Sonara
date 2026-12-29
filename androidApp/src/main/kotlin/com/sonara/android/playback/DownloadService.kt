package com.sonara.android.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sonara.android.App
import com.sonara.android.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import timber.log.Timber

class DownloadService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manager: SongDownloadManager by lazy { GlobalContext.get().get() }
    private val drainLock = Any()
    private var drainJob: Job? = null
    private var drainRequested = false
    private var latestStartId = 0
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        // Never stopSelf() here: a startForegroundService() start must reach
        // startForeground() first or Android kills the process with
        // ForegroundServiceDidNotStartInTimeException. onStartCommand owns that.
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // Every startForegroundService() call needs its own startForeground(), even while
        // already in the foreground, and before any early return below.
        val foreground = enterForeground()
        if (!(application as App).infrastructureReady) {
            // Entered the foreground only to satisfy the contract above; nothing can run
            // until infrastructure is ready, and App starts this service again then. The
            // persisted queue stays untouched. A drain already running means a previous
            // start found infrastructure ready, so leave that drain alone.
            val draining = synchronized(drainLock) { drainJob?.isActive == true }
            if (!draining) {
                if (foreground) leaveForeground()
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        if (foreground) drainQueue(startId)
        return START_NOT_STICKY
    }

    private fun enterForeground(): Boolean {
        ensureNotificationChannel()
        val notification =
            try {
                manager.aggregateNotification()
            } catch (e: RuntimeException) {
                // Koin/the manager may not exist yet on a cold start. The foreground
                // contract still has to be met, with a plain notification.
                Timber.tag(TAG).w(e, "download manager unavailable for foreground notification")
                fallbackNotification()
            }
        try {
            ServiceCompat.startForeground(
                this,
                SongDownloadManager.NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
            foregroundStarted = true
        } catch (e: RuntimeException) {
            // Includes ForegroundServiceStartNotAllowedException when the dataSync quota
            // or background-start rules refuse the start. Already being in the foreground
            // from an earlier start keeps the running drain legal; otherwise pause the
            // queue and stop promptly instead of lingering without foreground status.
            Timber.tag(TAG).w(e, "foreground download quota is unavailable")
            if (!foregroundStarted) {
                try {
                    manager.onServiceUnavailable()
                } catch (unavailable: RuntimeException) {
                    Timber.tag(TAG).w(unavailable, "download manager unavailable to pause queue")
                }
                stopSelf()
            }
        }
        return foregroundStarted
    }

    private fun leaveForeground() {
        foregroundStarted = false
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (e: RuntimeException) {
            Timber.tag(TAG).w(e, "failed to leave download foreground state")
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            // App creates this channel in finishInfrastructure(), which may not have run
            // yet; a foreground notification on a missing channel is dropped. Creating an
            // existing channel is a no-op and keeps its current settings.
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(
                    SongDownloadManager.CHANNEL_ID,
                    getString(R.string.downloads),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        } catch (e: RuntimeException) {
            Timber.tag(TAG).w(e, "failed to ensure download notification channel")
        }
    }

    private fun fallbackNotification(): Notification =
        NotificationCompat
            .Builder(this, SongDownloadManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.download_notification_title))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTimeout(
        startId: Int,
        fgsType: Int,
    ) {
        // The dataSync foreground budget is exhausted: pause the queue and stop within
        // the grace period, even if pausing itself fails.
        try {
            manager.onServiceUnavailable()
        } catch (e: RuntimeException) {
            Timber.tag(TAG).w(e, "download manager unavailable on foreground timeout")
        } finally {
            leaveForeground()
            serviceScope.cancel()
            stopSelf()
        }
    }

    override fun onDestroy() {
        leaveForeground()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun drainQueue(startId: Int) {
        synchronized(drainLock) {
            latestStartId = startId
            if (drainJob?.isActive == true) {
                drainRequested = true
                return
            }
            drainRequested = false
            drainJob = serviceScope.launch { drain() }
        }
    }

    private suspend fun drain() {
        val self = currentCoroutineContext()[Job]
        var completedStartId = 0
        try {
            (application as App).startup.await()
            while (true) {
                try {
                    manager.resetInterruptedDownloads()
                    while (currentCoroutineContext().isActive && manager.processNext()) {
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (!currentCoroutineContext().isActive) throw CancellationException("Download service destroyed")
                    // Without this, a failure outside processNext's own handling kills the
                    // drain and leaves the foreground service (and its notification) up
                    // with nothing running. The loop below restarts only if a start
                    // arrived meanwhile.
                    Timber.tag(TAG).w(error, "download drain failed")
                }
                try {
                    manager.flushQueue()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.tag(TAG).w(error, "download queue flush failed")
                }
                // The drain claim (drainJob) is held through the flush and the stop
                // decision below, so a start arriving in that window sets drainRequested
                // instead of launching a second, overlapping drain.
                val again =
                    synchronized(drainLock) {
                        completedStartId = latestStartId
                        drainRequested.also { drainRequested = false }
                    }
                if (!again) break
            }
            if (!manager.hasRunnableDownloads() && stopSelfResult(completedStartId)) {
                leaveForeground()
            }
        } finally {
            // Release the claim and pick up a start that arrived after the loop check
            // above; dropping it would strand a queued download in a foreground service
            // with no drain running.
            val restartStartId =
                synchronized(drainLock) {
                    if (drainJob !== self) {
                        null
                    } else {
                        drainJob = null
                        if (drainRequested) {
                            drainRequested = false
                            latestStartId
                        } else {
                            null
                        }
                    }
                }
            if (restartStartId != null && currentCoroutineContext().isActive && enterForeground()) {
                drainQueue(restartStartId)
            }
        }
    }

    companion object {
        private const val TAG = "DownloadService"

        fun start(context: Context): Boolean =
            try {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
                true
            } catch (e: RuntimeException) {
                Timber.tag(TAG).w(e, "foreground download service start deferred")
                try {
                    GlobalContext.get().get<SongDownloadManager>().onServiceUnavailable()
                } catch (unavailable: RuntimeException) {
                    // Koin may not be started yet; the persisted queue is left as-is and
                    // App retries the service once infrastructure is ready.
                    Timber.tag(TAG).w(unavailable, "download manager unavailable to pause queue")
                }
                false
            }

        fun stop(context: Context) {
            context.stopService(Intent(context, DownloadService::class.java))
        }
    }
}
