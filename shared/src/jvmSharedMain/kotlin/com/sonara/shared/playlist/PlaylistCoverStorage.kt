package com.sonara.shared.playlist

import com.sonara.shared.api.YouTubeRepository
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.model.PlaylistItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

/** Stores [image] as the cover of [playlist], or removes its custom cover when [image] is null. */
suspend fun savePlaylistCover(
    database: MusicDatabase,
    repository: YouTubeRepository,
    directory: File,
    playlist: PlaylistItem,
    image: ByteArray?,
    uploadToYouTube: Boolean,
): Result<Unit> =
    playlistMutation {
        // A cancelled save could delete a file that the database already refers to.
        withContext(NonCancellable + Dispatchers.IO) {
            val previousCover = database.dao().findPlaylistEntity(playlist.id)?.customThumbnailUrl ?: playlist.customThumbnail
            if (image == null) {
                val _ = removeStoredPlaylistCover(database, repository, playlist.id, playlist, uploadToYouTube).getOrThrow()
            } else if (uploadToYouTube) {
                val _ = uploadStoredPlaylistCover(database, repository, playlist.id, image, playlist).getOrThrow()
            } else {
                directory.mkdirs()
                // Playlist IDs can arrive from a restored backup; never let one escape the cover directory.
                val safeId = playlist.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
                var created: File? = File(directory, "${safeId}_${System.currentTimeMillis()}.jpg")
                try {
                    created!!.writeBytes(image)
                    setStoredPlaylistCover(database, playlist.id, created.absolutePath, playlist).getOrThrow()
                    created = null
                } finally {
                    created?.delete()
                }
            }
            previousCover?.let(::File)?.takeIf { it.parentFile == directory }?.delete()
        }
    }
