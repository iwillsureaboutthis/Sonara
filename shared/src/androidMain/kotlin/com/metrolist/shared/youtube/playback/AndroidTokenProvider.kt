package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.TokenProvider

/** Android token provider that can warm its WebView before the first song needs a token. */
interface AndroidTokenProvider : TokenProvider {
    suspend fun prewarm()
}
