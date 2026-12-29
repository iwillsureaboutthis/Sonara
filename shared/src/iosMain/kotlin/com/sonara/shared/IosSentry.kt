package com.sonara.shared

import com.sonara.shared.settings.Settings
import com.sonara.shared.utils.isCrashReportingAvailable
import com.sonara.shared.youtube.playback.PlaybackNetworkStateStore

/** Sideloading changes bundle IDs and drops version suffixes, so neither identifies the release. */
fun iosSentryRelease(): String = "com.sonara.ios@${BuildConfig.APP_VERSION}"

/** Swift cannot see [BuildConfig]. */
fun iosSentryDsn(): String = BuildConfig.SENTRY_DSN

fun iosCrashReportingAvailable(): Boolean = isCrashReportingAvailable()

/** The crash screen opens before [SonaraPlatform.initialize], so crash reporting has to apply the saved mode itself. */
fun applyOfflineModeToIosCrashReports() = PlaybackNetworkStateStore.setOfflineMode(Settings.shared.offlineMode)

fun iosCrashReportsBlockedByOfflineMode(): Boolean = PlaybackNetworkStateStore.blocked.value
