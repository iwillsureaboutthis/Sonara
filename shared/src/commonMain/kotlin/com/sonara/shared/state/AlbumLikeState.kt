/**
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.state

import com.sonara.shared.api.YouTubeRepository
import com.sonara.shared.auth.isDelegationInstallationOf
import com.sonara.shared.auth.isVisitorPublicationOf
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.db.entities.AlbumArtistMap
import com.sonara.shared.db.entities.AlbumEntity
import com.sonara.shared.db.storeAlbumArtists
import com.sonara.shared.db.storeArtist
import com.sonara.shared.db.withDatabaseTransaction
import com.sonara.shared.model.AlbumItem
import com.sonara.shared.model.SongItem
import com.sonara.shared.playlist.LibraryBookmarkMutations
import com.sonara.shared.playlist.LibraryBookmarkSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.mp.KoinPlatform
import kotlin.time.Clock

object AlbumLikeState {
    /** The account a bookmark action started under, so a later account switch cannot receive it. */
    class Account internal constructor(
        internal val snapshot: LibraryBookmarkSnapshot,
    )

    fun captureAccount(): Account = Account(LibraryBookmarkMutations.capture())

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _inFlightAlbumIds = MutableStateFlow<Set<String>>(emptySet())
    val inFlightAlbumIds = _inFlightAlbumIds.asStateFlow()

    /** One shared query, so a screen full of album badges does not query the database per album. */
    val likedAlbumIds: StateFlow<Set<String>> =
        flow {
            emitAll(
                KoinPlatform
                    .getKoin()
                    .get<MusicDatabase>()
                    .dao()
                    .bookmarkedAlbumIds(),
            )
        }.map { it.toSet() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun albumLiked(albumId: String): Flow<Boolean> =
        KoinPlatform
            .getKoin()
            .get<MusicDatabase>()
            .dao()
            .album(albumId)
            .map { it?.album?.bookmarkedAt != null }

    fun toggleAlbumLike(
        album: AlbumItem,
        songs: List<SongItem>,
        account: Account = captureAccount(),
        onResult: (Result<Boolean>) -> Unit,
    ) {
        while (true) {
            val current = _inFlightAlbumIds.value
            if (album.id in current) {
                scope.launch { onResult(Result.failure(AlbumLikeToggleAlreadyInProgressException())) }
                return
            }
            if (_inFlightAlbumIds.compareAndSet(current, current + album.id)) break
        }
        scope.launch {
            try {
                val result =
                    withContext(Dispatchers.Default) {
                        try {
                            val db = KoinPlatform.getKoin().get<MusicDatabase>()
                            Result.success(db.toggleAlbumLiked(album, songs, GlobalYouTubeRepository.instance, account = account))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                onResult(result)
            } finally {
                _inFlightAlbumIds.update { it - album.id }
            }
        }
    }
}

class AlbumLikeToggleAlreadyInProgressException : IllegalStateException()

private val albumBookmarkGuard = Mutex()
private val albumBookmarkLocks = mutableMapOf<String, AlbumBookmarkLock>()

private class AlbumBookmarkLock {
    val mutex = Mutex()
    var users = 0
}

internal suspend fun <T> withAlbumBookmarkLock(
    albumId: String,
    block: suspend () -> T,
): T {
    val lock =
        albumBookmarkGuard.withLock {
            albumBookmarkLocks.getOrPut(albumId) { AlbumBookmarkLock() }.also { it.users++ }
        }
    try {
        return lock.mutex.withLock { block() }
    } finally {
        withContext(NonCancellable) {
            albumBookmarkGuard.withLock {
                if (--lock.users == 0) albumBookmarkLocks.remove(albumId)
            }
        }
    }
}

// Delegation and visitor data can be installed for the same account while an action runs; any other
// session or account change means the bookmark would land on an account the user did not act under.
private fun requireAlbumBookmarkAccount(account: AlbumLikeState.Account) {
    val current = LibraryBookmarkMutations.capture()
    check(
        current.accountKey == account.snapshot.accountKey &&
            (
                current.session == account.snapshot.session ||
                    current.session.isDelegationInstallationOf(account.snapshot.session) ||
                    current.session.isVisitorPublicationOf(account.snapshot.session)
            ),
    ) { "Account changed" }
}

private suspend fun <T> albumBookmarkRemote(block: suspend () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        // Playlist edits cancel themselves when the session changes. That is a failure the caller
        // must see, not coroutine cancellation, which would swallow the result callback.
        if (currentCoroutineContext().isActive) throw IllegalStateException("Account changed", e)
        throw e
    }

/** Saves or removes the album, or switches between the two when [saved] is null. */
internal suspend fun MusicDatabase.toggleAlbumLiked(
    album: AlbumItem,
    songs: List<SongItem>,
    repository: YouTubeRepository,
    saved: Boolean? = null,
    account: AlbumLikeState.Account = AlbumLikeState.captureAccount(),
): Boolean =
    withAlbumBookmarkLock(album.id) {
        requireAlbumBookmarkAccount(account)
        val existing = dao().album(album.id).first()?.album
        val liked = saved ?: (existing?.bookmarkedAt == null)
        var playlistId = album.playlistId?.takeIf { it.isNotBlank() } ?: existing?.playlistId?.takeIf { it.isNotBlank() }
        if (repository.canManagePlaylists()) {
            albumBookmarkRemote {
                if (playlistId == null) {
                    playlistId =
                        repository
                            .getAlbum(album.id, loadAllPages = false)
                            ?.album
                            ?.playlistId
                            ?.takeIf { it.isNotBlank() }
                }
                requireAlbumBookmarkAccount(account)
                repository.setPlaylistSaved(checkNotNull(playlistId), liked, account.snapshot.session).getOrThrow()
            }
            requireAlbumBookmarkAccount(account)
        }
        LibraryBookmarkMutations.withLock {
            requireAlbumBookmarkAccount(account)
            withDatabaseTransaction {
                requireAlbumBookmarkAccount(account)
                val dao = dao()
                val current = dao.album(album.id).first()?.album
                val duration =
                    songs
                        .sumOf { song -> song.duration?.coerceIn(0L, Int.MAX_VALUE.toLong()) ?: 0L }
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                val entity =
                    current ?: AlbumEntity(
                        id = album.id,
                        playlistId = playlistId,
                        title = album.title,
                        year = album.year?.toIntOrNull(),
                        thumbnailUrl = album.thumbnail,
                        songCount = songs.size,
                        duration = duration,
                        explicit = album.isExplicit,
                    )
                dao.upsert(
                    entity.copy(
                        playlistId = playlistId ?: entity.playlistId,
                        songCount = entity.songCount.takeIf { it > 0 } ?: songs.size,
                        duration = entity.duration.takeIf { it > 0 } ?: duration,
                        bookmarkedAt = if (liked) entity.bookmarkedAt ?: Clock.System.now().toLocalDateTime(TimeZone.UTC) else null,
                    ),
                )
                if (album.artists.isNotEmpty()) {
                    dao.clearAlbumArtists(album.id)
                    album.artists.distinctBy { it.id?.takeIf(String::isNotBlank) ?: it.name }.forEachIndexed { index, artist ->
                        val artistId = artist.id?.takeIf { it.isNotBlank() } ?: "LA:${album.id}:$index"
                        dao.storeArtist(artistId, artist)
                        dao.upsert(AlbumArtistMap(album.id, artistId, index))
                    }
                }
                requireAlbumBookmarkAccount(account)
            }
            requireAlbumBookmarkAccount(account)
            LibraryBookmarkMutations.record(account.snapshot.accountKey, "album:${album.id}", liked)
        }
        liked
    }

internal suspend fun MusicDatabase.saveBookmarkedAlbum(
    albumId: String,
    repository: YouTubeRepository,
    account: AlbumLikeState.Account = AlbumLikeState.captureAccount(),
) = withAlbumBookmarkLock(albumId) {
    requireAlbumBookmarkAccount(account)
    checkNotNull(
        dao()
            .album(albumId)
            .first()
            ?.album
            ?.bookmarkedAt,
    )
    requireAlbumBookmarkAccount(account)
    val album = albumBookmarkRemote { repository.saveAlbumToLibrary(albumId, account.snapshot.session) }
    requireAlbumBookmarkAccount(account)
    withDatabaseTransaction {
        requireAlbumBookmarkAccount(account)
        val existing = checkNotNull(dao().album(albumId).first()?.album)
        dao().upsert(
            existing.copy(
                title = album.title,
                playlistId = album.playlistId,
                thumbnailUrl = album.thumbnail ?: existing.thumbnailUrl,
                year = album.year?.toIntOrNull() ?: existing.year,
                explicit = album.isExplicit,
            ),
        )
        storeAlbumArtists(album)
        requireAlbumBookmarkAccount(account)
    }
}
