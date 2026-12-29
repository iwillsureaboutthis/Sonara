package com.sonara.shared.utils

expect fun restartApp()

expect fun getUrlHost(url: String): String?

expect fun getDeviceDisplayMaxVideoHeight(): Int

expect val isPullToRefreshSupported: Boolean

expect val isDesktop: Boolean

/** Whether lyrics motion steps on the 16 ms position grid instead of every vsync. */
expect val pacesLyricsFrames: Boolean

/**
 * True only for a plain http/https URL with a host and no embedded credentials.
 * Callers pass server-provided links, so anything else (a file/content/intent/custom scheme,
 * a hostless form, or credentials disguising the real host) must not reach the OS opener.
 */
internal fun isSafeExternalWebUrl(url: String): Boolean {
    if (url.any { it <= ' ' || it == '\\' || it == '\u007F' }) return false
    val schemeEnd = url.indexOf("://")
    if (schemeEnd <= 0) return false
    val scheme = url.substring(0, schemeEnd)
    if (!scheme.equals("https", ignoreCase = true) && !scheme.equals("http", ignoreCase = true)) return false
    val authority = url.substring(schemeEnd + 3).takeWhile { it != '/' && it != '?' && it != '#' }
    if (authority.isEmpty() || '@' in authority || '%' in authority) return false
    val host =
        if (authority.startsWith("[")) {
            authority.substring(1).substringBefore(']')
        } else {
            authority.substringBefore(':')
        }
    if (host.isBlank()) return false
    val port =
        if (authority.startsWith("[")) {
            authority.substringAfter("]:", "")
        } else {
            authority.substringAfter(':', "")
        }
    return port.isEmpty() || port.all { it.isDigit() }
}

expect fun openUrl(url: String)

expect fun tryOpenUrl(
    url: String,
    onResult: (Boolean) -> Unit,
)

expect fun getSystemLanguage(): String

expect fun getAppArchitecture(): String
