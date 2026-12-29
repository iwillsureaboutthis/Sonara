package com.sonara.shared.utils

import com.sonara.shared.BuildConfig

/** Nightlies and builds without a `SENTRY_DSN`, such as forks, never initialize Sentry or offer crash reporting. */
fun isCrashReportingAvailable(): Boolean = BuildConfig.SENTRY_DSN.isNotEmpty() && '+' !in BuildConfig.APP_VERSION
