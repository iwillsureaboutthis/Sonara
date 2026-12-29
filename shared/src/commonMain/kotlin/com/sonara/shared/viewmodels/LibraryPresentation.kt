package com.sonara.shared.viewmodels

import com.sonara.shared.model.PlaylistItem
import com.sonara.shared.model.SongItem
import com.sonara.shared.model.SortDirection
import com.sonara.shared.model.YTItem
import com.sonara.shared.model.isSystemPlaylist
import com.sonara.shared.settings.BlockedContent
import com.sonara.shared.settings.HiddenLibraryItem
import com.sonara.shared.settings.HiddenLibraryItemKey
import com.sonara.shared.ui.screens.LibraryFilter
import com.sonara.shared.ui.screens.LibrarySortType
import com.sonara.shared.ui.screens.prepareLibraryItems
import com.sonara.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class LibraryPresentationInput(
    val items: List<YTItem>,
    val filter: LibraryFilter?,
    val hiddenItemKeys: Set<HiddenLibraryItemKey>,
    val sortType: LibrarySortType,
    val sortDirection: SortDirection,
    val manualOrder: String,
    val contentFilterVersion: Int,
    val searchQuery: String,
    val contentMatchedSongs: List<SongItem>,
    val artistAliases: Map<String, String> = emptyMap(),
    val playbackValues: Map<String, Long>,
    val downloadedCollectionSongIds: Map<String, List<String>> = emptyMap(),
)

class LibraryPresentation(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private var input: LibraryPresentationInput? = null
    private var items: List<YTItem>? = null
    private var loggedPlaylistCounts: String? = null

    internal fun cached(input: LibraryPresentationInput): List<YTItem>? = items.takeIf { this.input == input }

    internal suspend fun prepare(input: LibraryPresentationInput): List<YTItem> {
        cached(input)?.let { return it }
        val prepared =
            withContext(dispatcher) {
                val blockedContent = BlockedContent.snapshot()
                val allowedItems = BlockedContent.filterLibraryItems(input.items, blockedContent)
                logPlaylistCounts(input, allowedItems)
                prepareLibraryItems(
                    allowedItems,
                    input.filter,
                    input.hiddenItemKeys,
                    input.sortType,
                    input.manualOrder,
                    input.sortDirection,
                    input.searchQuery,
                    BlockedContent.filterSongs(input.contentMatchedSongs, blockedContent),
                    input.artistAliases,
                    input.downloadedCollectionSongIds,
                    input.playbackValues,
                )
            }
        this.input = input
        items = prepared
        return prepared
    }

    // Counts only: the log is shared in bug reports.
    private fun logPlaylistCounts(
        input: LibraryPresentationInput,
        allowedItems: List<YTItem>,
    ) {
        val playlists = input.items.filterIsInstance<PlaylistItem>()
        val allowed = allowedItems.filterIsInstance<PlaylistItem>()
        val counts =
            "Library page playlists=${playlists.size} blocked=${playlists.size - allowed.size} " +
                "system=${allowed.count { it.isSystemPlaylist() }} " +
                "hidden=${allowed.count { !it.isSystemPlaylist() && HiddenLibraryItem.from(it).key in input.hiddenItemKeys }}"
        if (counts == loggedPlaylistCounts) return
        loggedPlaylistCounts = counts
        YtLogger.w("LibrarySync", counts)
    }
}
