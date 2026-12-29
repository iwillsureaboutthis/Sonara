package com.metrolist.shared.api

/** Live recordings need video lyrics providers; studio lyrics rarely line up. */
fun isLiveLyricsVideo(
    musicVideoType: String?,
    title: String?,
): Boolean =
    musicVideoType?.contains("LIVE", ignoreCase = true) == true ||
        title?.contains("(live", ignoreCase = true) == true ||
        title?.contains("[live", ignoreCase = true) == true ||
        title?.contains("live at", ignoreCase = true) == true
