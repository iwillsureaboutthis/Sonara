package com.sonara.android.playback

import com.sonara.shared.model.SongItem
import com.sonara.shared.playback.PlaybackErrorContext
import com.sonara.shared.youtube.playback.PlaybackResource

internal object PlaybackErrorReporter {
    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource?,
    ) = Unit

    fun clearActivePlayback() = Unit

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) = Unit
}
