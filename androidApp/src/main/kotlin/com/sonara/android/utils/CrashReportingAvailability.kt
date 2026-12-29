package com.sonara.android.utils

import com.sonara.android.BuildConfig
import com.sonara.shared.utils.isCrashReportingAvailable

/** The FOSS flavor and debug builds ship without the Sentry SDK, so they never offer crash reporting. */
internal fun isAndroidCrashReportingAvailable(): Boolean =
    BuildConfig.FLAVOR != "foss" && BuildConfig.BUILD_TYPE != "debug" && isCrashReportingAvailable()
