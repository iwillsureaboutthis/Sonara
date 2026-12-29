/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.android.utils

import android.app.Application
import com.sonara.shared.BuildConfig
import com.sonara.shared.playback.PlaybackClientStats
import com.sonara.shared.settings.Settings
import com.sonara.shared.utils.PLAYBACK_CLIENT_STATS_MESSAGE
import com.sonara.shared.utils.PLAYBACK_FAILURE_LOG_PREFIX
import com.sonara.shared.utils.isCrashReportingAvailable
import com.sonara.shared.utils.sanitizeBreadcrumb
import com.sonara.shared.utils.sanitizeSentryEvent
import com.sonara.shared.utils.sendPlaybackClientStats
import com.sonara.shared.youtube.playback.PlaybackNetworkStateStore
import io.sentry.Sentry
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun androidSentryRelease(version: String): String = "com.sonara.music@$version"

object SentryManager {
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(dispatcher)
    private lateinit var application: Application

    @Volatile
    private var consented = false

    @Synchronized
    fun initialize(application: Application) {
        this.application = application
        applyEnabled(Settings.shared.sentryEnabled)
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        Settings.shared.sentryEnabled = enabled
        applyEnabled(enabled)
    }

    suspend fun reportPlaybackClientStats() {
        val report = PlaybackClientStats.takeReportOnLaunch() ?: return
        // Wait for startup initialization before sending the launch report.
        withContext(dispatcher) {
            if (consented && Sentry.isEnabled()) sendPlaybackClientStats(report)
        }
    }

    private fun applyEnabled(enabled: Boolean) {
        val shouldEnable = enabled && isCrashReportingAvailable()
        if (consented == shouldEnable) return
        consented = shouldEnable
        scope.launch {
            if (!shouldEnable) {
                Sentry.close()
            } else if (consented && !Sentry.isEnabled()) {
                initializeSdk()
            }
        }
    }

    private fun initializeSdk() {
        SentryAndroid.init(application) { options ->
            options.dsn = BuildConfig.SENTRY_DSN
            options.release = androidSentryRelease(BuildConfig.APP_VERSION)
            options.sampleRate = 1.0
            options.tracesSampleRate = 0.0
            options.isDebug = false
            options.setTransportGate { PlaybackNetworkStateStore.current.connected }
            options.environment = "production"
            options.isAttachServerName = false
            // Explicit, not SDK defaults: no PII, screenshots or view hierarchy in crash reports.
            options.isSendDefaultPii = false
            options.isAttachScreenshot = false
            options.isAttachViewHierarchy = false
            options.isEnableUncaughtExceptionHandler = true
            options.isEnableAutoSessionTracking = true
            options.isAnrEnabled = true
            options.isAttachAnrThreadDump = false
            options.isTombstoneEnabled = true
            options.isAttachRawTombstone = true
            options.addInAppInclude("com.sonara")
            options.logs.isEnabled = true
            options.logs.beforeSend =
                SentryOptions.Logs.BeforeSendLogCallback { log ->
                    log.takeIf {
                        consented && (it.body == PLAYBACK_CLIENT_STATS_MESSAGE || it.body.startsWith(PLAYBACK_FAILURE_LOG_PREFIX))
                    }
                }
            options.beforeBreadcrumb =
                SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
                    sanitizeBreadcrumb(breadcrumb)
                }
            options.beforeSend =
                SentryOptions.BeforeSendCallback { event, hint ->
                    event
                        .takeUnless { !consented || it.getTag("playback.recovered") == "true" }
                        ?.let(::sanitizeSentryEvent)
                        ?.also { tagAnrReason(application, it, hint) }
                }
        }
    }
}
