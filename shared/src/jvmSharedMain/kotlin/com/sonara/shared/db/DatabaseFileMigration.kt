package com.sonara.shared.db

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import java.io.File
import java.io.FileOutputStream

const val DATABASE_FILE_NAME = "sonara.db"
const val LEGACY_DATABASE_FILE_NAME = "song.db"
const val LEGACY_SONARA_DATABASE_FILE_NAME = "metrolist.db"

private val SIDECAR_SUFFIXES = listOf("-wal", "-shm", "-journal")

/**
 * Copies a legacy database file (plus -wal/-shm/-journal sidecars) to [target]
 * before Room opens it. The legacy files are kept untouched: they are only
 * deleted by [legacyDatabaseCleanupCallback] after Room has successfully
 * opened the new file. On any copy failure the partial new files are removed
 * and the legacy file is returned so the app keeps working on the old name
 * and retries on next launch.
 *
 * Returns the file Room should open.
 */
fun migrateLegacyDatabaseFile(
    target: File,
    legacyCandidates: List<File>,
): File {
    val legacy = legacyCandidates.firstOrNull { it.isFile && it.absolutePath != target.absolutePath }
    // An empty or non-SQLite target is a partial copy, not a library: while the
    // legacy file still exists it stays authoritative and the copy is retried.
    if (target.isFile && (legacy == null || hasSqliteHeader(target))) return target
    if (legacy == null) return target
    return runCatching {
        target.parentFile?.mkdirs()
        if (target.isFile) check(target.delete()) { "Could not remove partial database copy" }
        // A stale sidecar without a legacy counterpart must not be replayed
        // into the fresh copy.
        SIDECAR_SUFFIXES.forEach { suffix ->
            if (!File(legacy.path + suffix).isFile) File(target.path + suffix).delete()
        }
        // Sidecars first, main file last: the main file appearing is the commit
        // point, so a crash mid-copy never leaves a main file without its WAL.
        for (suffix in SIDECAR_SUFFIXES) {
            val sidecar = File(legacy.path + suffix)
            if (sidecar.isFile) copyAtomically(sidecar, File(target.path + suffix))
        }
        copyAtomically(legacy, target)
        check(target.length() == legacy.length()) { "Database copy size mismatch" }
        check(hasSqliteHeader(target)) { "Database copy is not a SQLite file" }
        target
    }.getOrElse {
        // Roll back partial copies; legacy stays authoritative.
        target.delete()
        SIDECAR_SUFFIXES.forEach { suffix -> File(target.path + suffix).delete() }
        legacy
    }
}

private fun copyAtomically(
    source: File,
    destination: File,
) {
    val temporary = File(destination.parentFile, ".${destination.name}.sonara-migrating")
    temporary.delete()
    try {
        source.inputStream().use { input ->
            FileOutputStream(temporary).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }
        check(temporary.length() == source.length()) { "Copy size mismatch for ${source.name}" }
        // renameTo does not replace an existing file on every platform; the
        // destination is only an uncommitted sidecar or an absent main file.
        check(!destination.exists() || destination.delete()) { "Could not replace ${destination.name}" }
        check(temporary.renameTo(destination)) { "Could not install ${destination.name}" }
    } finally {
        temporary.delete()
    }
}

private fun hasSqliteHeader(file: File): Boolean =
    runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(16)
            var read = 0
            while (read < header.size) {
                val count = input.read(header, read, header.size - read)
                if (count < 0) break
                read += count
            }
            read == header.size && header.decodeToString() == "SQLite format 3\u0000"
        }
    }.getOrDefault(false)

/**
 * Deletes legacy database files once Room has successfully opened the new
 * [DATABASE_FILE_NAME]. Until then the legacy copy remains as a fallback.
 */
fun legacyDatabaseCleanupCallback(legacyCandidates: List<File>): RoomDatabase.Callback =
    object : RoomDatabase.Callback() {
        override suspend fun onOpen(connection: SQLiteConnection) {
            legacyCandidates.forEach { legacy ->
                if (legacy.name == DATABASE_FILE_NAME) return@forEach
                legacy.delete()
                SIDECAR_SUFFIXES.forEach { suffix -> File(legacy.path + suffix).delete() }
            }
        }
    }
