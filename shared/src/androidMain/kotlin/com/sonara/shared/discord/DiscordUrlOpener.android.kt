package com.sonara.shared.discord

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

/**
 * Opens OAuth authorization directly in the official Discord app.
 * Returns false when Discord is not installed / cannot handle the link, so the
 * caller can tell the user instead of silently opening a website.
 */
fun Context.openDiscordAuthorization(url: String): Boolean {
    val authorizeUri = url.toUri()
    if (authorizeUri.scheme != "https" ||
        authorizeUri.host != "discord.com" ||
        authorizeUri.path != "/oauth2/authorize"
    ) {
        return false
    }
    if (!isDiscordInstalled()) return false
    // Native app only: every candidate is pinned to com.discord, so this can
    // never fall through to a browser or WebView. Discord's link filters
    // require CATEGORY_BROWSABLE; without it startActivity throws
    // ActivityNotFoundException even though Discord is installed, which is
    // what previously sent users to the in-app browser.
    val candidates =
        listOfNotNull(
            // discord://oauth2/authorize?... — the app's own scheme form.
            authorizeUri.buildUpon().scheme("discord").authority("oauth2").build(),
            // Canonical https authorize URL, claimed by Discord's app links.
            authorizeUri,
            // Legacy discord://discord.com/oauth2/authorize?... form.
            buildDiscordSchemeUri(url),
        )
    for (candidate in candidates) {
        if (startDiscordActivity(Intent(Intent.ACTION_VIEW, candidate))) return true
    }
    // Last resort: hand the authorize link to Discord's main activity
    // directly, in case this build's link filters do not claim oauth2.
    val explicit =
        Intent(Intent.ACTION_VIEW, authorizeUri)
            .setClassName(DISCORD_PACKAGE, DISCORD_MAIN_ACTIVITY)
    return startDiscordActivity(explicit)
}

private fun Context.isDiscordInstalled(): Boolean =
    try {
        packageManager.getPackageInfo(DISCORD_PACKAGE, 0)
        true
    } catch (_: Exception) {
        false
    }

private fun Context.startDiscordActivity(intent: Intent): Boolean {
    intent
        .setPackage(DISCORD_PACKAGE)
        .addCategory(Intent.CATEGORY_DEFAULT)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    // Only start intents Discord itself resolves; never a chooser/browser.
    val resolved =
        try {
            packageManager.resolveActivity(intent, 0)
        } catch (_: Exception) {
            null
        }
    if (resolved == null || resolved.activityInfo.packageName != DISCORD_PACKAGE) return false
    return try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private const val DISCORD_PACKAGE = "com.discord"
private const val DISCORD_MAIN_ACTIVITY = "com.discord.main.MainActivity"

fun Context.openDiscordUrl(url: String) {
    if (url == "https://discord.com/oauth2/authorize" ||
        url.startsWith("https://discord.com/oauth2/authorize?")
    ) {
        // Authorization goes to the official Discord app, never a website.
        if (openDiscordAuthorization(url)) return
        throw ActivityNotFoundException("Discord app is not installed")
    } else {
        val discordUri = buildDiscordSchemeUri(url)
        if (discordUri != null) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, discordUri)
                        .setPackage(DISCORD_PACKAGE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }

    // Presence-button and account URLs are web links; never hand the OS a file/intent/custom scheme,
    // a hostless URL, or embedded credentials that disguise the real host.
    val uri = url.toUri()
    val scheme = uri.scheme?.lowercase()
    if ((scheme != "https" && scheme != "http") || uri.host.isNullOrBlank() || uri.userInfo != null) return

    val customTabsPackage = CustomTabsClient.getPackageName(this, null)
    if (customTabsPackage != null) {
        val customTabsIntent = CustomTabsIntent.Builder().build()
        customTabsIntent.launchUrl(this, uri)
        return
    }

    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    } catch (_: SecurityException) {
    }
}

actual fun openDiscordUrl(
    url: String,
    context: Any?,
) {
    val ctx = context as? Context ?: return
    ctx.openDiscordUrl(url)
}

private fun buildDiscordSchemeUri(url: String): Uri? =
    when {
        url.startsWith("https://discord.com/") -> url.replace("https://", "discord://").toUri()
        url.startsWith("https://discord.gg/") -> url.replace("https://", "discord://").toUri()
        url.startsWith("https://discord.gift/") -> url.replace("https://", "discord://").toUri()
        url.startsWith("https://discord.new/") -> url.replace("https://", "discord://").toUri()
        else -> null
    }
