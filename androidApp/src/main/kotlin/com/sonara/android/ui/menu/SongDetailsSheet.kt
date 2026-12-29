/**
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.android.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sonara.android.playback.PlayerConnection
import com.sonara.android.ui.component.AdaptiveModalBottomSheet
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.model.SongItem
import com.sonara.shared.ui.menu.SongDetailsContent
import com.sonara.shared.youtube.playback.PlaybackResource
import org.koin.compose.koinInject

@Composable
fun SongDetailsSheet(
    song: SongItem?,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    onDismiss: () -> Unit,
) {
    val database: MusicDatabase = koinInject()
    val playerConnection: PlayerConnection = koinInject()
    val currentResource by playerConnection.currentPlaybackResource.collectAsState()
    val currentVolume by playerConnection.volume.collectAsState()
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        SongDetailsContent(song, database, playbackResource ?: currentResource, volume ?: currentVolume)
    }
}
