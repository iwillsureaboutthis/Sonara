package com.sonara.shared.db

import com.sonara.shared.db.daos.DatabaseDao
import com.sonara.shared.db.entities.ArtistEntity
import com.sonara.shared.db.entities.SongArtistMap
import com.sonara.shared.model.ArtistTiny

/** Refreshes the stored name and artwork of an artist, keeping its bookmark and other local state. */
internal suspend fun DatabaseDao.storeArtist(
    artistId: String,
    artist: ArtistTiny,
) {
    val stored = getArtistById(artistId)
    upsert(
        stored?.copy(name = artist.name, thumbnailUrl = artist.thumbnail ?: stored.thumbnailUrl)
            ?: ArtistEntity(
                id = artistId,
                name = artist.name,
                thumbnailUrl = artist.thumbnail,
                isLocal = artist.id.isNullOrBlank(),
            ),
    )
}

internal suspend fun DatabaseDao.storeSongArtists(
    songId: String,
    artists: List<ArtistTiny>,
) {
    artists.forEachIndexed { index, artist ->
        // A random id for an unlinked artist duplicates the artist and its
        // map on every re-store; the deterministic id is reused instead.
        val artistId = historyArtistId(songId, index, artist.id)
        storeArtist(artistId, artist)
        upsert(SongArtistMap(songId, artistId, index))
    }
}
