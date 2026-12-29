package com.sonara.android.ui

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.sonara.android.utils.startActivitySafely
import com.sonara.shared.playlistimport.AmazonMusicPlaylistImporter
import io.ktor.http.Url

internal fun isTrustedLoginUrl(
    value: String,
    loginUrl: String,
): Boolean {
    val url = runCatching { Url(value) }.getOrNull() ?: return false
    if (url.protocol.name != "https" || url.port != 443 || url.user != null || url.password != null) return false
    val provider = runCatching { Url(loginUrl).host.lowercase() }.getOrNull() ?: return false
    val host = url.host.lowercase()
    val providerRoots = listOf("youtube.com", "spotify.com", "deezer.com", "tidal.com", "apple.com")
    val root =
        providerRoots.firstOrNull { provider == it || provider.endsWith(".$it") }
            ?: AmazonMusicPlaylistImporter.marketplaceHosts.firstOrNull { it == provider }?.removePrefix("music.")
            ?: return false
    if (host == root || host.endsWith(".$root")) return true
    return when (root) {
        // Google sign-in can pass through interstitials such as gds.google.com and regional hosts such as accounts.google.co.uk.
        "youtube.com" -> {
            host == "google.com" || host.endsWith(".google.com") || REGIONAL_GOOGLE_ACCOUNTS.matches(host)
        }

        "spotify.com", "deezer.com", "tidal.com" -> {
            host in setOf("accounts.google.com", "appleid.apple.com", "account.apple.com", "www.facebook.com", "m.facebook.com")
        }

        else -> {
            false
        }
    }
}

internal fun openExternalLoginUrl(
    context: Context,
    url: String,
) {
    // An untrusted redirect leaves the login shell, so it must be a plain https
    // web URL: no hostless form and no embedded credentials to disguise the host.
    val parsed = runCatching { Url(url) }.getOrNull() ?: return
    if (parsed.protocol.name != "https" || parsed.host.isBlank() || parsed.user != null || parsed.password != null) return
    context.startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

private val REGIONAL_GOOGLE_ACCOUNTS = Regex("""accounts\.google\.(com?\.)?[a-z]{2}""")
