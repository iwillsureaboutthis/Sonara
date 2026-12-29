package com.sonara.shared.auth

/**
 * Hosts the in-app Google sign-in WebView may load in its main frame.
 *
 * Sign-in is where the user types their Google password, so navigation must stay on Google and
 * YouTube sign-in pages. Anything else (a lookalike host, an open-redirect target, a Workspace
 * identity provider) is blocked instead of being shown inside the trusted login page; token
 * login remains available for accounts whose sign-in leaves these hosts.
 */
private val allowedLoginHosts =
    setOf(
        "music.youtube.com",
        "www.youtube.com",
        "youtube.com",
        "m.youtube.com",
        "accounts.youtube.com",
        "consent.youtube.com",
        "accounts.google.com",
        "signin.google.com",
        "myaccount.google.com",
        "consent.google.com",
        "gds.google.com",
    )

private fun String.hasUnsafeUrlCharacters(): Boolean = any { it <= ' ' || it == '\\' || it == '\u007F' }

/** True only for an `https` URL on an allowlisted sign-in host, with no embedded credentials. */
fun isAllowedLoginUrl(url: String): Boolean {
    if (url.hasUnsafeUrlCharacters()) return false
    val schemeEnd = url.indexOf("://")
    if (schemeEnd <= 0 || !url.substring(0, schemeEnd).equals("https", ignoreCase = true)) return false
    val authority = url.substring(schemeEnd + 3).takeWhile { it != '/' && it != '?' && it != '#' }
    if (authority.isEmpty() || '@' in authority || '%' in authority) return false
    val host = authority.substringBefore(':').lowercase()
    val port = authority.substringAfter(':', "")
    if (port.isNotEmpty() && port != "443") return false
    return host in allowedLoginHosts
}

/**
 * Resolves a server-provided account sign-in URL against YouTube Music, or returns null when it
 * points anywhere the login page must not open. Relative paths stay on `music.youtube.com`;
 * protocol-relative, backslash and non-https URLs are rejected rather than reinterpreted.
 */
fun resolveLoginSignInUrl(signinUrl: String?): String? {
    val url = signinUrl?.trim()?.takeIf(String::isNotEmpty) ?: return null
    if (url.hasUnsafeUrlCharacters()) return null
    return when {
        url.startsWith("//") -> null
        url.startsWith("/") -> "https://music.youtube.com$url"
        "://" in url -> url.takeIf(::isAllowedLoginUrl)
        // A scheme such as javascript:, data: or http: without slashes is never a relative path.
        url.substringBefore('/').substringBefore('?').substringBefore('#').contains(':') -> null
        else -> "https://music.youtube.com/$url"
    }
}
