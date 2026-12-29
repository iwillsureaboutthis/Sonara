package com.sonara.shared.youtube.playback

import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.findSabrProtocolException
import com.sonara.shared.generated.resources.Res
import com.sonara.shared.generated.resources.playback_error_age_restricted
import com.sonara.shared.generated.resources.playback_error_explicit_sign_in
import com.sonara.shared.generated.resources.playback_error_explicit_signed_in
import com.sonara.shared.generated.resources.playback_error_network
import com.sonara.shared.generated.resources.playback_error_no_music_video
import com.sonara.shared.generated.resources.playback_error_no_playable_stream
import com.sonara.shared.generated.resources.playback_error_offline_mode
import com.sonara.shared.generated.resources.playback_error_sabr_attestation
import com.sonara.shared.generated.resources.playback_error_track_unavailable
import com.sonara.shared.generated.resources.playback_error_unknown
import com.sonara.shared.generated.resources.playback_error_unknown_resolution
import com.sonara.shared.generated.resources.playback_error_youtube_blocked
import com.sonara.shared.generated.resources.playback_error_youtube_server
import org.jetbrains.compose.resources.StringResource

fun Throwable.playbackErrorResource(signedIn: Boolean): StringResource {
    if (PlaybackNetworkStateStore.blocked.value) return Res.string.playback_error_offline_mode
    if (findSabrProtocolException()?.kind == SabrFailureKind.ATTESTATION_REQUIRED) return Res.string.playback_error_sabr_attestation
    val failure =
        generateSequence(this) { it.cause?.takeUnless { cause -> cause === it } }
            .filterIsInstance<StreamResolveException>()
            .firstOrNull()
    return when (failure?.reason) {
        StreamResolveException.Reason.EXPLICIT_UNSUPPORTED -> {
            if (signedIn) Res.string.playback_error_explicit_signed_in else Res.string.playback_error_explicit_sign_in
        }

        StreamResolveException.Reason.NO_PLAYABLE_STREAM -> {
            Res.string.playback_error_no_playable_stream
        }

        StreamResolveException.Reason.UNAVAILABLE -> {
            Res.string.playback_error_track_unavailable
        }

        StreamResolveException.Reason.AGE_RESTRICTED -> {
            Res.string.playback_error_age_restricted
        }

        StreamResolveException.Reason.NO_MUSIC_VIDEO -> {
            Res.string.playback_error_no_music_video
        }

        StreamResolveException.Reason.NETWORK -> {
            when {
                failure.cause is YouTubeRefusedNetworkException -> Res.string.playback_error_youtube_blocked
                failure.innerTubeFailure() != null -> Res.string.playback_error_youtube_server
                else -> Res.string.playback_error_network
            }
        }

        StreamResolveException.Reason.UNKNOWN -> {
            Res.string.playback_error_unknown_resolution
        }

        null -> {
            Res.string.playback_error_unknown
        }
    }
}
