package com.sonara.android.ui.components

import com.sonara.android.playback.PlayerConnection
import com.sonara.android.ui.utils.playSong
import com.sonara.shared.model.AlbumItem
import com.sonara.shared.model.ArtistItem
import com.sonara.shared.model.BrowseItem
import com.sonara.shared.model.EpisodeItem
import com.sonara.shared.model.PlaylistItem
import com.sonara.shared.model.PodcastItem
import com.sonara.shared.model.SongItem
import com.sonara.shared.model.YTItem
import com.sonara.shared.model.toSongItem
import com.sonara.shared.ui.components.CollectionPreviews
import kotlinx.coroutines.CoroutineScope

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String, String?) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    songs: List<SongItem> = emptyList(),
    startVideo: Boolean = false,
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope, songs, startVideo = startVideo)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            CollectionPreviews.record(item)
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id, item.thumbnail)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            playSong(item.toSongItem(), playerConnection, scope, songs)
        }

        is BrowseItem -> {
            onNavigateToBrowse(item.id, item.params, item.title)
        }
    }
}
