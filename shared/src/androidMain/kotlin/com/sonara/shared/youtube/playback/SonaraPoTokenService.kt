package com.sonara.shared.youtube.playback

import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.extraction.potoken.WebViewPoTokenService
import com.sonara.shared.network.HttpFailureLog
import com.sonara.shared.network.sharedHttpTransportHandlesFailures
import com.sonara.shared.network.sharedOkHttpClient
import com.sonara.shared.youtube.logging.SonaraInnerTubeLogger
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/** Runs BotGuard in the `:potoken` process with the app's HTTP client and logs. */
class SonaraPoTokenService : WebViewPoTokenService() {
    override val logger: InnerTubeLogger get() = SonaraInnerTubeLogger

    override fun createHttpClient(): HttpClient =
        HttpClient(OkHttp) {
            engine { preconfigured = sharedOkHttpClient }
            install(HttpFailureLog) { transportHandledByEngine = sharedHttpTransportHandlesFailures }
        }
}
