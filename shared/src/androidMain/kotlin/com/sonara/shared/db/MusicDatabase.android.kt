/**
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.shared.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteFullException
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.AndroidSQLiteDriver
import java.io.File


private fun legacyDatabaseCandidates(context: Context): List<File> =
    listOf(
        context.getDatabasePath(LEGACY_DATABASE_FILE_NAME),
        context.getDatabasePath(LEGACY_SONARA_DATABASE_FILE_NAME),
    )

/**
 * Renames the legacy database (song.db / metrolist.db) to sonara.db by copying
 * it before Room opens anything. Legacy files stay as fallback until Room has
 * opened sonara.db successfully. Returns the file Room should open; on copy
 * failure this is the legacy file so no data is lost.
 */
fun migrateAndroidDatabaseFile(context: Context): File =
    migrateLegacyDatabaseFile(
        target = context.getDatabasePath(DATABASE_FILE_NAME),
        legacyCandidates = legacyDatabaseCandidates(context),
    )

actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> {
    val appContext = context as? Context ?: throw IllegalArgumentException("Context is required for Android")
    checkAndroidDatabaseVersion(appContext)
    return databaseBuilder(appContext, AndroidSQLiteDriver())
}

fun getAndroidDatabaseBuilder(
    appContext: Context,
    beforeOpen: () -> Unit,
): RoomDatabase.Builder<MusicDatabase> {
    val driver = AndroidSQLiteDriver()
    val guardedDriver =
        object : SQLiteDriver by driver {
            override fun open(fileName: String): SQLiteConnection {
                beforeOpen()
                return driver.open(fileName)
            }
        }
    return databaseBuilder(appContext, guardedDriver)
}

private fun databaseBuilder(
    appContext: Context,
    driver: SQLiteDriver,
): RoomDatabase.Builder<MusicDatabase> {
    val dbFile = migrateAndroidDatabaseFile(appContext)
    return Room
        .databaseBuilder<MusicDatabase>(
            context = appContext,
            name = dbFile.absolutePath,
        ).configureMusicDatabase(driver)
        .apply {
            // Only the copied sonara.db may retire the legacy files. When the copy
            // failed Room opens a legacy file itself, and deleting that file from
            // onOpen would unlink the live database under the open connection.
            if (dbFile.canonicalFile == appContext.getDatabasePath(DATABASE_FILE_NAME).canonicalFile) {
                addCallback(legacyDatabaseCleanupCallback(legacyDatabaseCandidates(appContext)))
            }
        }.addCallback(LegacyPlaylistCoverRecovery(appContext))
}

fun checkAndroidDatabaseVersion(context: Context) {
    val dbFile = migrateAndroidDatabaseFile(context)
    if (dbFile.isFile) {
        val version =
            runCatching {
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY) { }.use { it.version }
            }.getOrNull()
        version?.let(::checkDatabaseVersion)
    }
}

internal actual fun Throwable.isDatabaseReadFailure(): Boolean =
    this is SQLiteDatabaseCorruptException ||
        this is SQLiteFullException ||
        (this is IllegalStateException && message?.startsWith("attempt to re-open an already-closed object: SQLiteDatabase:") == true)
