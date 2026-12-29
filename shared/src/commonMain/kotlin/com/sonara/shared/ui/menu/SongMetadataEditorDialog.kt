package com.sonara.shared.ui.menu

import androidx.compose.runtime.Composable
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.model.SongItem
import com.sonara.shared.model.editSongMetadata
import com.sonara.shared.model.resetSongMetadata
import com.sonara.shared.state.SongMetadataState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Edits the stored title and artist of [song]. A started write finishes even if the dialog leaves the screen. */
@Composable
fun SongMetadataEditorDialog(
    song: SongItem,
    database: MusicDatabase,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
    onEdited: suspend () -> Unit = {},
) {
    val effectiveSong = SongMetadataState.displayed(song)
    EditSongDialog(
        title = effectiveSong.title,
        artist =
            effectiveSong.artists
                .firstOrNull()
                ?.name
                .orEmpty(),
        onSave = { title, artist ->
            withContext(NonCancellable + Dispatchers.IO) { editSongMetadata(database, song, title, artist) }
            onEdited()
        },
        onSaved = onSaved,
        onDismiss = onDismiss,
        onReset = { withContext(NonCancellable + Dispatchers.IO) { resetSongMetadata(database, song.id) } },
    )
}
