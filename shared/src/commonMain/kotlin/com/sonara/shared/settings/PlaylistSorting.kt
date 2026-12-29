package com.sonara.shared.settings

import com.sonara.shared.model.CollectionSort
import com.sonara.shared.model.PlaylistSongSort
import com.sonara.shared.model.SortDirection
import kotlinx.serialization.Serializable

@Serializable
data class SavedPlaylistSongSorting(
    val sort: PlaylistSongSort,
    val direction: SortDirection,
)

@Serializable
data class SavedPlaylistCollectionSorting(
    val sort: CollectionSort,
    val direction: SortDirection,
)
