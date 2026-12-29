package com.metrolist.shared.db

import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.metrolist.shared.utils.XdgUtils
import java.io.File

fun desktopDatabaseFile(): File = File(XdgUtils.getXdgDataHome(), "sonara/$DATABASE_FILE_NAME")

fun legacyDesktopDatabaseFiles(): List<File> =
    listOf(
        File(XdgUtils.getXdgDataHome(), "metrolist/$LEGACY_METROLIST_DATABASE_FILE_NAME"),
        File(XdgUtils.getXdgDataHome(), "sonara/$LEGACY_DATABASE_FILE_NAME"),
    )

actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> {
    val requested = context as? File
    val dbFile =
        if (requested != null) {
            requested
        } else {
            migrateLegacyDatabaseFile(desktopDatabaseFile(), legacyDesktopDatabaseFiles())
        }
    dbFile.parentFile?.mkdirs()
    return getDesktopDatabaseBuilder(dbFile)
}

internal fun getDesktopDatabaseBuilder(dbFile: File): RoomDatabase.Builder<MusicDatabase> {
    checkDesktopDatabaseVersion(dbFile)
    return Room
        .databaseBuilder<MusicDatabase>(
            name = dbFile.absolutePath,
        ).configureMusicDatabase(JdbcSQLiteDriver())
        .apply {
            // Only the real Sonara database may retire the legacy copy;
            // explicit paths (tests, restore staging) must not touch it.
            if (dbFile.absolutePath == desktopDatabaseFile().absolutePath) {
                addCallback(legacyDatabaseCleanupCallback(legacyDesktopDatabaseFiles()))
            }
        }
}

internal actual fun Throwable.isDatabaseReadFailure(): Boolean = false
