/*
 * Sonara Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.sonara.android.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.os.Process
import android.system.Os
import androidx.core.database.sqlite.transaction
import androidx.room3.Room
import androidx.room3.exclusiveTransaction
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.sonara.shared.backup.BACKUP_DATABASE_ENTRY
import com.sonara.shared.backup.BACKUP_MANIFEST_ENTRY
import com.sonara.shared.backup.BACKUP_SETTINGS_ENTRY
import com.sonara.shared.backup.BackupArchiveLimits
import com.sonara.shared.backup.BackupDatabaseInfo
import com.sonara.shared.backup.BackupManifest
import com.sonara.shared.backup.BackupPlatform
import com.sonara.shared.backup.LEGACY_SETTINGS_ENTRY
import com.sonara.shared.backup.checkpointBackupDatabase
import com.sonara.shared.backup.copyLegacyBackupTables
import com.sonara.shared.backup.copyLimited
import com.sonara.shared.backup.discard
import com.sonara.shared.backup.isAppTrigger
import com.sonara.shared.backup.prepareRestoredDatabase
import com.sonara.shared.backup.readLegacySettings
import com.sonara.shared.backup.readLimited
import com.sonara.shared.backup.requireBackupSize
import com.sonara.shared.backup.requireSupportedFormat
import com.sonara.shared.backup.verifyRestoredDatabaseOpens
import com.sonara.shared.backup.withLegacyArtistNameAliases
import com.sonara.shared.db.DATABASE_FILE_NAME
import com.sonara.shared.db.DATABASE_VERSION
import com.sonara.shared.db.LEGACY_DATABASE_FILE_NAME
import com.sonara.shared.db.LEGACY_SONARA_DATABASE_FILE_NAME
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.db.getDatabaseBuilder
import com.sonara.shared.db.migrateAndroidDatabaseFile
import com.sonara.shared.discord.DiscordTokenStore
import com.sonara.shared.model.SongItem
import com.sonara.shared.settings.ArtistNameAliases
import com.sonara.shared.settings.PortableSettings
import com.sonara.shared.settings.Settings
import com.sonara.shared.state.restoreDatabaseLikes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal fun createFrameworkDatabaseSnapshot(
    database: SQLiteDatabase,
    source: File,
    destination: File,
) {
    check(File(database.path).canonicalFile == source.canonicalFile) { "Unexpected database snapshot source" }
    check(source.canonicalFile != destination.canonicalFile) { "Database snapshot must not replace its source" }
    check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create snapshot directory" }
    destination.delete()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        database.execSQL("VACUUM main INTO '${destination.canonicalPath.sqliteLiteral()}'")
        return
    }

    // Android 9 compatibility WAL is not reflected by isWriteAheadLoggingEnabled.
    val wasWriteAheadLoggingEnabled =
        database.rawQuery("PRAGMA journal_mode", null).use { cursor ->
            check(cursor.moveToFirst()) { "Could not read database journal mode" }
            cursor.getString(0).equals("wal", ignoreCase = true)
        }
    database.disableWriteAheadLogging()
    try {
        database.rawQuery("PRAGMA journal_mode", null).use { cursor ->
            check(cursor.moveToFirst() && !cursor.getString(0).equals("wal", ignoreCase = true)) {
                "Could not disable write-ahead logging for snapshot"
            }
        }
        database.transaction {
            source.copyTo(destination, overwrite = true)
        }
    } finally {
        if (wasWriteAheadLoggingEnabled) {
            check(database.enableWriteAheadLogging()) { "Could not restore write-ahead logging" }
        }
    }
}

internal suspend fun MusicDatabase.createRoomDatabaseSnapshot(
    source: File,
    destination: File,
) {
    check(source.canonicalFile != destination.canonicalFile) { "Database snapshot must not replace its source" }
    check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create snapshot directory" }
    useReaderConnection { connection ->
        connection.usePrepared("PRAGMA database_list") { statement ->
            check(statement.step() && File(statement.getText(2)).canonicalFile == source.canonicalFile) {
                "Unexpected database snapshot source"
            }
        }
    }
    val destinationWal = File("${destination.path}-wal")
    destination.delete()
    destinationWal.delete()
    File("${destination.path}-shm").delete()
    try {
        useWriterConnection<Unit> { connection ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                connection.usePrepared("VACUUM main INTO '${destination.canonicalPath.sqliteLiteral()}'") { it.step() }
            } else {
                connection.exclusiveTransaction {
                    source.copyTo(destination, overwrite = true)
                    val sourceWal = File("${source.path}-wal")
                    if (sourceWal.isFile) sourceWal.copyTo(destinationWal, overwrite = true)
                }
            }
        }
        AndroidSQLiteDriver().open(destination.path).use(::checkpointBackupDatabase)
    } catch (error: Throwable) {
        destination.delete()
        throw error
    } finally {
        destinationWal.delete()
        File("${destination.path}-shm").delete()
    }
}

private fun String.sqliteLiteral(): String = replace("'", "''")

class BackupRestoreManager(
    private val context: Context,
    private val database: MusicDatabase,
) {
    // BACKUP_DATABASE_ENTRY is only the entry name inside the archive; the live
    // file is sonara.db (or the legacy file while its copy to sonara.db fails).
    private fun liveDatabaseFile(): File = migrateAndroidDatabaseFile(context)

    suspend fun backup(uri: Uri): Result<Unit> =
        backup { archive ->
            context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                archive.inputStream().buffered().use { it.copyTo(output) }
                output.flush()
            } ?: error("Could not open backup destination")
        }

    /** Writes a v13 recovery database as a backup archive that Restore converts like any v13 backup. */
    suspend fun exportRecoveryCopy(
        database: File,
        uri: Uri,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            withOperationLock {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                        ZipOutputStream(output.buffered()).use { zip ->
                            // Restore only recognises the backup entry name, whatever the recovery file is called.
                            listOf(
                                database to BACKUP_DATABASE_ENTRY,
                                File("${database.path}-wal") to "$BACKUP_DATABASE_ENTRY-wal",
                            ).filter { (file, _) -> file.isFile }.forEach { (file, entryName) ->
                                zip.putNextEntry(ZipEntry(entryName))
                                file.inputStream().buffered().use { it.copyTo(zip) }
                                zip.closeEntry()
                            }
                        }
                    } ?: error("Could not open backup destination")
                }.onFailure { if (it is CancellationException) throw it }
            }
        }

    suspend fun backup(destination: File): Result<Unit> =
        backup { archive ->
            val protectedPaths =
                listOf(
                    liveDatabaseFile(),
                    context.getDatabasePath(DATABASE_FILE_NAME),
                    context.getDatabasePath(LEGACY_DATABASE_FILE_NAME),
                    context.getDatabasePath(LEGACY_SONARA_DATABASE_FILE_NAME),
                ).flatMap { file ->
                        listOf(file, File(file.path + "-wal"), File(file.path + "-shm"), File(file.path + "-journal"))
                    }.map { it.canonicalFile }
            check(destination.canonicalFile !in protectedPaths) { "Backup destination cannot replace the live database or its sidecars" }
            check(destination.parentFile?.let { it.mkdirs() || it.isDirectory } != false) { "Could not create backup directory" }
            val temporary = File(destination.parentFile, ".${destination.name}.tmp")
            try {
                archive.inputStream().buffered().use { input -> temporary.outputStream().buffered().use(input::copyTo) }
                Os.rename(temporary.absolutePath, destination.absolutePath)
            } finally {
                temporary.delete()
            }
        }

    // Backup, restore and automatic-backup pruning share fixed staging and
    // destination names, so they must never overlap: an automatic backup
    // landing mid-restore (or two restores) could pair one archive's
    // database with another's settings.
    private suspend fun backup(writeArchive: (File) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) { withOperationLock { backupLocked(writeArchive) } }

    private suspend fun backupLocked(writeArchive: (File) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                DiscordTokenStore.migrateLegacyCredentials(context)
                Settings.shared.flush()
                database.useReaderConnection { }
                val databasePath = liveDatabaseFile().path
                val staging = File(context.cacheDir, "sonara-backup-${UUID.randomUUID()}")
                check(staging.mkdir()) { "Could not create backup directory" }
                try {
                    val snapshot = File(staging, BACKUP_DATABASE_ENTRY)
                    val archive = File(staging, "backup.zip")
                    createDatabaseSnapshot(File(databasePath), snapshot)
                    ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry(BACKUP_MANIFEST_ENTRY))
                        zip.write(
                            json
                                .encodeToString(
                                    BackupManifest.serializer(),
                                    BackupManifest(
                                        BackupManifest.CURRENT_FORMAT_VERSION,
                                        BackupPlatform.ANDROID,
                                        readDatabaseVersion(snapshot),
                                    ),
                                ).toByteArray(),
                        )
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry(BACKUP_SETTINGS_ENTRY))
                        zip.write(
                            json.encodeToString(PortableSettings.serializer(), Settings.shared.exportBackupSettings()).toByteArray().also {
                                check(it.size <= BackupArchiveLimits.SETTINGS_BYTES) { "Backup settings are too large" }
                            },
                        )
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry(BACKUP_DATABASE_ENTRY))
                        snapshot.inputStream().buffered().use { it.copyLimited(zip, BackupArchiveLimits.DATABASE_BYTES) }
                        zip.closeEntry()
                    }
                    writeArchive(archive)
                } finally {
                    staging.deleteRecursively()
                }
            }.onFailure { if (it is CancellationException) throw it }
        }

    suspend fun restore(uri: Uri): Result<Unit> = restoreInput { context.contentResolver.openInputStream(uri) }

    suspend fun restore(file: File): Result<Unit> = restoreInput { file.inputStream() }

    private suspend fun restoreInput(openInput: () -> InputStream?): Result<Unit> =
        withContext(Dispatchers.IO) { withOperationLock { restoreInputLocked(openInput) } }

    private suspend fun restoreInputLocked(openInput: () -> InputStream?): Result<Unit> =
        withContext(Dispatchers.IO) {
            var restoreStage = RestoreStage.READING_BACKUP
            val stagedDb = File(context.cacheDir, "restore-$BACKUP_DATABASE_ENTRY")
            val stagedWal = File("${stagedDb.path}-wal")
            val stagedSettings = File(context.cacheDir, "restore-$BACKUP_SETTINGS_ENTRY")
            val stagedLegacySettings = File(context.cacheDir, "restore-$LEGACY_SETTINGS_ENTRY")

            runCatching {
                try {
                    database.useReaderConnection { }
                    val currentDbPath = liveDatabaseFile().path
                    val currentDbVersion = DATABASE_VERSION

                    stagedDb.delete()
                    stagedWal.delete()
                    File("${stagedDb.path}-shm").delete()
                    stagedSettings.delete()
                    stagedLegacySettings.delete()

                    var aliasJson: String? = null
                    var foundDb = false
                    var foundSettings = false
                    var foundLegacySettings = false
                    var manifest: BackupManifest? = null
                    var entryCount = 0
                    var extractedBytes = 0L
                    openInput()?.use { rawInput ->
                        ZipInputStream(rawInput.buffered()).use { zip ->
                            var entry = zip.nextEntry
                            while (entry != null) {
                                check(++entryCount <= BackupArchiveLimits.ENTRY_COUNT) { "Backup contains too many entries" }
                                when (entry.name) {
                                    // Archives written from a recovery copy may carry the live file name.
                                    BACKUP_DATABASE_ENTRY, DATABASE_FILE_NAME -> {
                                        check(!foundDb) { "Backup contains duplicate database entries" }
                                        foundDb = true
                                        extractedBytes +=
                                            stagedDb.outputStream().buffered().use {
                                                zip.copyLimited(it, BackupArchiveLimits.DATABASE_BYTES)
                                            }
                                    }

                                    BACKUP_SETTINGS_ENTRY -> {
                                        check(!foundSettings) { "Backup contains duplicate settings entries" }
                                        foundSettings = true
                                        extractedBytes +=
                                            stagedSettings.outputStream().buffered().use {
                                                zip.copyLimited(it, BackupArchiveLimits.SETTINGS_BYTES)
                                            }
                                    }

                                    LEGACY_SETTINGS_ENTRY -> {
                                        check(!foundLegacySettings) { "Backup contains duplicate legacy settings entries" }
                                        foundLegacySettings = true
                                        extractedBytes +=
                                            stagedLegacySettings.outputStream().buffered().use {
                                                zip.copyLimited(it, BackupArchiveLimits.SETTINGS_BYTES)
                                            }
                                    }

                                    ArtistNameAliases.BACKUP_FILENAME -> {
                                        check(aliasJson == null) { "Backup contains duplicate artist aliases" }
                                        val bytes = zip.readLimited(BackupArchiveLimits.SETTINGS_BYTES)
                                        extractedBytes += bytes.size
                                        aliasJson = bytes.decodeToString()
                                    }

                                    BACKUP_MANIFEST_ENTRY -> {
                                        check(manifest == null) { "Backup contains duplicate manifests" }
                                        val bytes = zip.readLimited(BackupArchiveLimits.MANIFEST_BYTES)
                                        extractedBytes += bytes.size
                                        manifest = json.decodeFromString(BackupManifest.serializer(), bytes.decodeToString())
                                    }

                                    "$BACKUP_DATABASE_ENTRY-wal", "$DATABASE_FILE_NAME-wal" -> {
                                        check(!stagedWal.exists()) { "Backup contains duplicate WAL entries" }
                                        extractedBytes +=
                                            stagedWal.outputStream().buffered().use {
                                                zip.copyLimited(it, BackupArchiveLimits.DATABASE_BYTES)
                                            }
                                    }

                                    "$BACKUP_DATABASE_ENTRY-shm", "$DATABASE_FILE_NAME-shm" -> {
                                        extractedBytes += zip.discard(BackupArchiveLimits.DATABASE_BYTES)
                                    }

                                    else -> {
                                        extractedBytes += zip.discard(BackupArchiveLimits.UNKNOWN_ENTRY_BYTES)
                                    }
                                }
                                check(extractedBytes <= BackupArchiveLimits.TOTAL_UNCOMPRESSED_BYTES) { "Backup is too large" }
                                zip.closeEntry()
                                entry = zip.nextEntry
                            }
                        }
                    } ?: error("Could not open backup")

                    if (!foundDb && !foundSettings && !foundLegacySettings && aliasJson == null) {
                        error("Backup does not contain Sonara data")
                    }
                    check(!stagedWal.exists() || foundDb) { "Backup WAL has no database" }
                    manifest?.requireSupportedFormat()

                    restoreStage = RestoreStage.READING_SETTINGS
                    var restoredSettings =
                        if (foundSettings) {
                            json
                                .decodeFromString(
                                    PortableSettings.serializer(),
                                    stagedSettings.readText(),
                                ).also(Settings.shared::validatePortableSettings)
                        } else if (foundLegacySettings) {
                            readLegacySettings(stagedLegacySettings)
                        } else {
                            null
                        }

                    aliasJson?.let { restoredSettings = restoredSettings.withLegacyArtistNameAliases(it) }

                    if (foundDb) {
                        restoreStage = RestoreStage.VALIDATING_DATABASE
                        if (stagedWal.exists()) {
                            // Writable so SQLite before 3.22 can recover the WAL; without localized collators,
                            // nothing writes android_metadata before the trigger check.
                            SQLiteDatabase
                                .openDatabase(
                                    stagedDb.path,
                                    null,
                                    SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                                ).use(::checkBackupTriggers)
                            AndroidSQLiteDriver().open(stagedDb.path).use(::checkpointBackupDatabase)
                            requireBackupSize(stagedDb.length(), BackupArchiveLimits.DATABASE_BYTES)
                        }
                        val backupMetadata = readDatabaseMetadata(stagedDb)
                        if (backupMetadata.version > currentDbVersion) {
                            throw IncompatibleBackupException(backupMetadata.version, currentDbVersion)
                        }
                        prepareStagedDatabase(stagedDb, backupMetadata, manifest, readRoomIdentityHash(File(currentDbPath))) {
                            restoreStage = RestoreStage.CONVERTING_DATABASE
                            convertLegacyDatabase(stagedDb, File(currentDbPath))
                            restoreStage = RestoreStage.VALIDATING_DATABASE
                        }
                    }

                    restoreStage = RestoreStage.INSTALLING_DATABASE
                    Settings.shared.flush()
                    pendingRestore(context).stage(
                        database = stagedDb.takeIf { foundDb },
                        settings = json.encodeToString(PendingRestoreRequest(foundDb, restoredSettings)),
                    )
                    stagedDb.delete()
                    stagedSettings.delete()
                    stagedLegacySettings.delete()
                    restoreStage = RestoreStage.RESTARTING_APP
                    try {
                        scheduleRestart()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        // The restore is already staged durably and applies on
                        // next launch; do not report it as a failed restore.
                        throw RestoreStagedException(error)
                    }
                    withContext(Dispatchers.Main) {
                        Process.killProcess(Process.myPid())
                    }
                } finally {
                    stagedDb.delete()
                    File("${stagedDb.path}-wal").delete()
                    File("${stagedDb.path}-shm").delete()
                    stagedSettings.delete()
                    stagedLegacySettings.delete()
                }
            }.recoverCatching { error ->
                if (error is CancellationException || error is RestoreException) throw error
                throw RestoreFailedException(restoreStage, error)
            }
        }

    private suspend fun createDatabaseSnapshot(
        source: File,
        destination: File,
    ) {
        database.createRoomDatabaseSnapshot(source, destination)
        readDatabaseVersion(destination)
    }

    internal suspend fun convertLegacyDatabase(
        legacy: File,
        current: File,
    ) {
        val legacyVersion = readDatabaseVersion(legacy)
        val converted = File(context.cacheDir, "converted-$BACKUP_DATABASE_ENTRY")
        try {
            createDatabaseSnapshot(current, converted)
            AndroidSQLiteDriver().open(converted.path).use { copyLegacyBackupTables(it, legacy.absolutePath, legacyVersion) }
            check(readDatabaseVersion(converted) == DATABASE_VERSION) { "Legacy database conversion failed" }
            converted.copyTo(legacy, overwrite = true)
        } finally {
            converted.delete()
            File("${converted.path}-wal").delete()
            File("${converted.path}-shm").delete()
        }
    }

    internal fun verifyRestoredDatabaseOpens(): List<SongItem> = verifyRestoredDatabaseOpens(getDatabaseBuilder(context))

    private suspend fun scheduleRestart() =
        withContext(Dispatchers.Main) {
            context.startActivity(
                Intent(context, RestoreRestartActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                },
            )
        }

    private suspend fun prepareStagedDatabase(
        file: File,
        backup: BackupDatabaseInfo,
        manifest: BackupManifest?,
        currentIdentityHash: String?,
        convertLegacy: suspend (Int) -> Unit,
    ) {
        val reference = File.createTempFile("restore-schema-", ".db", context.cacheDir)
        try {
            prepareRestoredDatabase(
                path = file.path,
                referencePath = reference.path,
                driver = AndroidSQLiteDriver(),
                backup = backup,
                manifest = manifest,
                currentIdentityHash = currentIdentityHash,
                convertLegacy = convertLegacy,
            ) { Room.databaseBuilder<MusicDatabase>(context = context, name = it) }
        } finally {
            reference.delete()
            File("${reference.path}-wal").delete()
            File("${reference.path}-shm").delete()
        }
    }

    private fun readDatabaseVersion(file: File): Int = readDatabaseMetadata(file).version

    private fun readDatabaseMetadata(file: File): BackupDatabaseInfo =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            checkBackupTriggers(database)
            val integrityCheck =
                database.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    cursor.moveToFirst() && cursor.getString(0) == "ok"
                }
            check(integrityCheck) { "Backup database failed integrity check" }
            BackupDatabaseInfo(database.version, database.readRoomIdentityHash())
        }

    private fun checkBackupTriggers(database: SQLiteDatabase) {
        database.rawQuery("SELECT name, sql FROM sqlite_master WHERE type = 'trigger'", null).use { cursor ->
            while (cursor.moveToNext()) {
                check(isAppTrigger(cursor.getString(0), cursor.getString(1))) { "Backup database contains unexpected triggers" }
            }
        }
    }

    private fun readRoomIdentityHash(file: File): String? =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            database.readRoomIdentityHash()
        }

    private fun SQLiteDatabase.readRoomIdentityHash(): String? =
        runCatching {
            rawQuery("SELECT identity_hash FROM room_master_table WHERE id = 42", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

    open class RestoreException(
        message: String,
        cause: Throwable? = null,
    ) : Exception(message, cause)

    class IncompatibleBackupException(
        val backupVersion: Int,
        val currentVersion: Int,
    ) : RestoreException("Backup database version $backupVersion is newer than supported version $currentVersion")

    class RestoreStagedException(
        cause: Throwable,
    ) : RestoreException("Restore staged; reopen Sonara to finish", cause)

    class RestoreFailedException(
        val stage: RestoreStage,
        cause: Throwable,
    ) : RestoreException(cause.message ?: "Restore failed", cause)

    enum class RestoreStage {
        READING_BACKUP,
        READING_SETTINGS,
        VALIDATING_DATABASE,
        CONVERTING_DATABASE,
        STOPPING_APP,
        INSTALLING_DATABASE,
        VERIFYING_DATABASE,
        APPLYING_SETTINGS,
        RESTARTING_APP,
    }

    @Serializable
    private data class PendingRestoreRequest(
        val hasDatabase: Boolean,
        val settings: PortableSettings?,
    )

    companion object {
        private val json by lazy { Json { ignoreUnknownKeys = true } }
        private val operationMutex = Mutex()

        internal suspend fun <T> withOperationLock(block: suspend () -> T): T = operationMutex.withLock { block() }

        private fun pendingRestore(context: Context) = PendingRestore(File(context.noBackupFilesDir, "pending-restore"))

        fun hasPendingRestore(context: Context): Boolean = pendingRestore(context).request.exists()

        fun applyPendingRestore(context: Context) {
            val pending = pendingRestore(context)
            if (!pending.request.exists()) return
            DiscordTokenStore.migrateLegacyCredentials(context)
            val request =
                try {
                    json.decodeFromString<PendingRestoreRequest>(pending.request.readText()).also {
                        // A request that disagrees with the staged files is
                        // corrupt: installing it would replace the database
                        // without verifying it, or verify the live one and
                        // import settings over the wrong library.
                        check(it.hasDatabase == pending.hasStagedDatabase) { "Pending restore is incomplete" }
                    }
                } catch (error: Exception) {
                    // Discard before rethrowing so the next launch starts
                    // normally and the user can retry from the backup file,
                    // instead of failing startup on this request forever.
                    // discardUnreadableRequest refuses once installation has
                    // begun, when install() still owes a rollback.
                    pending.discardUnreadableRequest()
                    throw error
                }
            pending.install(
                currentDatabase = migrateAndroidDatabaseFile(context),
                exportSettings = { json.encodeToString(Settings.shared.exportBackupSettings()) },
                restoreSettings = { Settings.shared.restoreBackupSettingsSnapshot(json.decodeFromString(it)) },
            ) {
                val likedSongs =
                    if (request.hasDatabase) {
                        verifyRestoredDatabaseOpens(getDatabaseBuilder(context))
                    } else {
                        emptyList()
                    }
                if (request.settings == null) ArtistNameAliases.restore(emptyMap())
                request.settings?.let(Settings.shared::importBackupSettings)
                if (request.hasDatabase) {
                    Settings.shared.restoreDatabaseLikes(likedSongs, request.settings?.entries?.mapTo(mutableSetOf()) { it.key })
                }
                Settings.shared.flush()
            }
        }
    }
}
