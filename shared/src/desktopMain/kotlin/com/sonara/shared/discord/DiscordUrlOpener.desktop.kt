package com.sonara.shared.discord

import com.sonara.shared.utils.OsUtil
import com.sonara.shared.utils.openUrl
import java.awt.Desktop
import java.net.URI

actual fun openDiscordUrl(
    url: String,
    context: Any?,
) {
    // Presence-button and account URLs are web links; never hand the OS a file/custom scheme
    // (the authorize link below is the one deliberate discord:// exception).
    val scheme = url.substringBefore(':', "").lowercase()
    if (scheme != "https" && scheme != "http") return
    val targetUrl =
        if (url.startsWith("https://discord.com/oauth2/authorize")) {
            url.replace("https://discord.com", "discord://action")
        } else {
            url
        }

    val opened =
        runCatching {
            check(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))
            try {
                Desktop.getDesktop().browse(URI(targetUrl))
            } catch (_: Exception) {
                if (targetUrl != url) {
                    Desktop.getDesktop().browse(URI(url))
                } else {
                    throw IllegalStateException("Failed to open Discord URL")
                }
            }
        }.isSuccess
    if (!opened && (OsUtil.isLinux || OsUtil.isMac)) {
        // xdg-open and open report an unhandled discord:// link only through their exit status.
        val opener = if (OsUtil.isLinux) "xdg-open" else "open"
        runCatching { ProcessBuilder(opener, targetUrl).start() }
            .onSuccess { process ->
                if (targetUrl != url) {
                    process.onExit().thenAccept {
                        if (it.exitValue() != 0) {
                            val _ = runCatching { openUrl(url) }
                        }
                    }
                }
            }.onFailure {
                if (targetUrl != url) {
                    val _ = runCatching { openUrl(url) }
                }
            }
    }
}
