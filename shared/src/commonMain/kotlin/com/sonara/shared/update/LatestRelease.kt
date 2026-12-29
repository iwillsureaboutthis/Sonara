package com.sonara.shared.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sonara update source: the user's own GitHub repository, where Sonara
 * releases are published. Only Sonara's own release files are fetched.
 */
const val UPDATE_API_BASE = "https://api.github.com/repos/iwillsureaboutthis/Sonara"

/** The repository's latest stable release; GitHub excludes drafts and prereleases from `releases/latest`. */
const val LATEST_RELEASE_URL = "$UPDATE_API_BASE/releases/latest"

/**
 * True only for an HTTPS URL with a plain host authority. The update source decides which
 * package gets installed, so a cleartext, credential-bearing or hostless URL must never be
 * fetched, even if [UPDATE_API_BASE] is pasted in that form.
 */
fun isSecureUpdateUrl(url: String): Boolean {
    if (!url.startsWith("https://", ignoreCase = true)) return false
    val authority = url.substring(8).substringBefore('/').substringBefore('?').substringBefore('#')
    if (authority.isBlank() || '@' in authority || authority.any { it.isWhitespace() || it.isISOControl() }) return false
    return authority.substringBefore(':').isNotBlank()
}

/** The configured update source may be fetched only once it is a secure HTTPS base. */
val updateApiBaseIsSecure: Boolean
    get() = isSecureUpdateUrl(UPDATE_API_BASE) && '?' !in UPDATE_API_BASE && '#' !in UPDATE_API_BASE

@Serializable
data class LatestRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
) {
    val version: String get() = tagName.removePrefix("v")
}

private val json = Json { ignoreUnknownKeys = true }

/** Returns the latest release when it is newer than [currentVersion]. */
fun newerLatestRelease(
    responseJson: String,
    currentVersion: String,
): LatestRelease? {
    val release = json.decodeFromString<LatestRelease>(responseJson)
    val latest = ReleaseVersion.parse(release.version) ?: return null
    val current = ReleaseVersion.parse(currentVersion) ?: return null
    // The release page is opened in the browser, so a compromised or misconfigured update
    // source must not be able to hand the OS a file/custom-scheme URL.
    val safePage = isSecureUpdateUrl(release.htmlUrl)
    return release.takeIf { latest > current && safePage }
}
