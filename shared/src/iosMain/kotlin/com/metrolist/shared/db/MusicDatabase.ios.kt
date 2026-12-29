package com.metrolist.shared.db

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import androidx.sqlite.execSQL
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
internal fun iosDatabaseFilePath(): String {
    val paths = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
    val supportDir = requireNotNull(paths.firstOrNull() as? String)
    val sonaraDir = "$supportDir/sonara"
    val fileManager = NSFileManager.defaultManager
    check(
        fileManager.fileExistsAtPath(sonaraDir) ||
            fileManager.createDirectoryAtPath(sonaraDir, withIntermediateDirectories = true, attributes = null, error = null),
    )
    val target = "$sonaraDir/sonara.db"
    if (!fileManager.fileExistsAtPath(target)) {
        // Copy (never move) the legacy database; it stays as fallback until
        // Room has opened sonara.db successfully (see cleanup callback).
        val legacy = "$supportDir/metrolist/metrolist.db"
        if (fileManager.fileExistsAtPath(legacy)) {
            val copied =
                listOf("-wal", "-shm", "-journal", "").all { suffix ->
                    val source = legacy + suffix
                    !fileManager.fileExistsAtPath(source) ||
                        fileManager.copyItemAtPath(source, target + suffix, error = null)
                }
            if (!copied) {
                listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                    fileManager.removeItemAtPath(target + suffix, error = null)
                }
                return legacy
            }
        }
    }
    return target
}

@OptIn(ExperimentalForeignApi::class)
private fun iosLegacyDatabaseCleanupCallback(): RoomDatabase.Callback =
    object : RoomDatabase.Callback() {
        override suspend fun onOpen(connection: SQLiteConnection) {
            val paths = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
            val supportDir = paths.firstOrNull() as? String ?: return
            val legacy = "$supportDir/metrolist/metrolist.db"
            val fileManager = NSFileManager.defaultManager
            listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                fileManager.removeItemAtPath(legacy + suffix, error = null)
            }
        }
    }

@OptIn(ExperimentalForeignApi::class)
actual fun getDatabaseBuilder(context: Any?): RoomDatabase.Builder<MusicDatabase> =
    getIosDatabaseBuilder(context as? String ?: iosDatabaseFilePath())

internal fun getIosDatabaseBuilder(path: String): RoomDatabase.Builder<MusicDatabase> {
    if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
        val version =
            runCatching {
                BundledSQLiteDriver().open(path, SQLITE_OPEN_READONLY).use { connection ->
                    connection.prepare("PRAGMA user_version").use { statement ->
                        if (statement.step()) statement.getLong(0).toInt() else null
                    }
                }
            }.getOrNull()
        version?.let(::checkDatabaseVersion)
    }
    return Room
        .databaseBuilder<MusicDatabase>(name = path)
        .configureMusicDatabase(BundledSQLiteDriver())
        .apply { if (path.endsWith("/sonara/sonara.db")) addCallback(iosLegacyDatabaseCleanupCallback()) }
}

internal actual fun Throwable.isDatabaseReadFailure(): Boolean = false
