package com.sonara.shared.youtube.playback

import com.sonara.shared.network.HttpFailureLog
import com.sonara.shared.network.OfflineModeGuard
import com.sonara.shared.network.sharedHttpTransportHandlesFailures
import io.ktor.client.HttpClient

/** Shares the engine of [client] without its cookies, and pauses with the rest of the extraction after a rate limit. */
internal fun pageAttestationHttpClient(client: HttpClient): HttpClient =
    HttpClient(client.engine) {
        install(OfflineModeGuard)
        install(HttpFailureLog) { transportHandledByEngine = sharedHttpTransportHandlesFailures }
        expectSuccess = false
        followRedirects = false
    }
