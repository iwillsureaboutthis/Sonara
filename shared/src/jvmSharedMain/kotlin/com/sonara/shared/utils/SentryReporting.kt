/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.utils

import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryAttribute
import io.sentry.SentryAttributes
import io.sentry.SentryEvent
import io.sentry.SentryLogLevel
import io.sentry.logger.SentryLogParameters
import io.sentry.protocol.Request

const val PLAYBACK_CLIENT_STATS_MESSAGE = "Playback client stats"
const val PLAYBACK_FAILURE_LOG_PREFIX = "Playback failure log\n"

fun sendPlaybackClientStats(report: Map<String, Map<String, Int>>) {
    report.forEach { (profile, counts) ->
        val attributes =
            listOf(SentryAttribute.stringAttribute("playback.profile", profile)) +
                counts.map { (counter, value) -> SentryAttribute.integerAttribute("playback.$counter", value) }
        Sentry.logger().log(
            SentryLogLevel.INFO,
            SentryLogParameters.create(SentryAttributes.of(*attributes.toTypedArray())),
            PLAYBACK_CLIENT_STATS_MESSAGE,
        )
    }
}

fun sanitizeSentryEvent(event: SentryEvent): SentryEvent {
    event.serverName = null
    event.user = null
    event.tags = event.tags?.mapValues { (_, value) -> redactDiagnosticText(value) }
    event.fingerprints = event.fingerprints?.map(::redactDiagnosticText)
    event.request =
        event.request?.let { request ->
            Request().apply {
                url = request.url?.let(::redactDiagnosticUrl)
                method = request.method
            }
        }
    event.message?.let { message ->
        message.formatted = message.formatted?.let(::redactDiagnosticText)
        message.message = message.message?.let(::redactDiagnosticText)
        message.params = message.params?.map(::redactDiagnosticText)
    }
    event.throwable = null
    event.exceptions?.forEach { exception ->
        exception.value = exception.value?.let(::redactDiagnosticText)
        exception.stacktrace?.frames?.forEach { it.vars = null }
    }
    event.threads?.forEach { thread ->
        thread.name = thread.name?.let(::redactDiagnosticText)
        thread.stacktrace?.frames?.forEach { it.vars = null }
    }
    event.breadcrumbs?.forEach(::sanitizeBreadcrumb)
    event.extras = event.extras?.mapValues { (_, value) -> sanitizeSentryValue(value) }
    return event
}

fun sanitizeBreadcrumb(breadcrumb: Breadcrumb): Breadcrumb {
    breadcrumb.message = breadcrumb.message?.let(::redactDiagnosticText)
    breadcrumb.data.keys.removeAll { it == "http.query" || it == "http.fragment" }
    breadcrumb.data.replaceAll { _, value -> sanitizeSentryValue(value) }
    return breadcrumb
}

// Extras and breadcrumb data can nest maps/lists (auto-instrumentation does); a string
// buried inside one must be redacted just like a top-level one.
private fun sanitizeSentryValue(value: Any?): Any =
    when (value) {
        is String -> redactDiagnosticText(value)
        is Map<*, *> -> value.entries.associate { (key, entry) -> key to sanitizeSentryValue(entry) }
        is List<*> -> value.map(::sanitizeSentryValue)
        else -> value ?: ""
    }
