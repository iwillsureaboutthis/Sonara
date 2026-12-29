package com.sonara.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.sonara.shared.model.PlaylistItem
import com.sonara.shared.ui.components.images.AsyncImage

@Composable
fun PlaylistCoverImage(
    playlist: PlaylistItem,
    modifier: Modifier = Modifier,
    crossfade: Boolean = true,
) {
    PlaylistCoverImage(
        url = libraryArtwork(playlist.id, playlist.thumbnail, playlist.customThumbnail),
        modifier = modifier,
        crossfade = crossfade,
    )
}

@Composable
fun PlaylistCoverImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    previewUrl: String? = null,
    crossfade: Boolean = true,
) {
    val coverModifier = modifier.background(MaterialTheme.colorScheme.secondaryContainer)
    if (url.isAutoPlaylistIcon()) {
        AutoPlaylistThumbnail(url, coverModifier)
    } else if (!url.isNullOrBlank()) {
        AsyncImage(
            url = url,
            modifier = coverModifier,
            contentScale = contentScale,
            previewUrl = previewUrl,
            crossfade = crossfade,
        )
    } else {
        // Plain neutral placeholder when there is no cover (e.g. offline and uncached).
        Box(modifier = coverModifier)
    }
}
