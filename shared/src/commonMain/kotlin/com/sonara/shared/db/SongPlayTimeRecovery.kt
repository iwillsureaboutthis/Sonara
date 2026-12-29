package com.sonara.shared.db

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

internal const val DATA_REPAIRS_TABLE = "sonara_data_repairs"

/** Pre-rebrand name of [DATA_REPAIRS_TABLE]; databases opened before the rename still carry it. */
internal const val LEGACY_DATA_REPAIRS_TABLE = "metrolist_data_repairs"
private const val PLAY_TIME_REPAIR_VERSION = 1L

internal const val REPAIR_SONG_PLAY_TIMES_SQL = """
    WITH measured AS (
        SELECT songId, SUM(playTime) AS total FROM event
        WHERE playTimeKnown = 1 AND playTime > 0 GROUP BY songId
    )
    UPDATE song SET totalPlayTime = (SELECT total FROM measured WHERE songId = song.id)
    WHERE totalPlayTime < (SELECT total FROM measured WHERE songId = song.id)
"""

internal object SongPlayTimeRecovery : RoomDatabase.Callback() {
    override suspend fun onOpen(connection: SQLiteConnection) {
        connection.recoverSongPlayTimes()
    }
}

private fun SQLiteConnection.tableExists(name: String): Boolean =
    prepare("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?").use {
        it.bindText(1, name)
        it.step()
    }

internal fun SQLiteConnection.recoverSongPlayTimes() {
    // Drop the pre-rebrand marker instead of leaving it orphaned: an orphan
    // makes backup schema validation reject this database's own backups.
    // The repair below is idempotent, so losing its version only reruns it once.
    execSQL("DROP TABLE IF EXISTS $LEGACY_DATA_REPAIRS_TABLE")
    execSQL("CREATE TABLE IF NOT EXISTS $DATA_REPAIRS_TABLE (name TEXT NOT NULL PRIMARY KEY, version INTEGER NOT NULL)")
    val version =
        prepare("SELECT version FROM $DATA_REPAIRS_TABLE WHERE name = 'song_play_time'").use {
            if (it.step()) it.getLong(0) else 0L
        }
    if (version >= PLAY_TIME_REPAIR_VERSION) return
    execSQL("SAVEPOINT song_play_time_repair")
    try {
        execSQL(REPAIR_SONG_PLAY_TIMES_SQL)
        execSQL("INSERT OR REPLACE INTO $DATA_REPAIRS_TABLE VALUES ('song_play_time', $PLAY_TIME_REPAIR_VERSION)")
        execSQL("RELEASE SAVEPOINT song_play_time_repair")
    } catch (error: Throwable) {
        runCatching { execSQL("ROLLBACK TO SAVEPOINT song_play_time_repair") }.onFailure(error::addSuppressed)
        runCatching { execSQL("RELEASE SAVEPOINT song_play_time_repair") }.onFailure(error::addSuppressed)
        throw error
    }
}

internal fun SQLiteConnection.invalidateSongPlayTimeRepair() {
    // Clear the pre-rebrand marker too, so no stale version survives the restore.
    listOf(DATA_REPAIRS_TABLE, LEGACY_DATA_REPAIRS_TABLE).forEach { table ->
        if (tableExists(table)) execSQL("DELETE FROM $table WHERE name = 'song_play_time'")
    }
}
