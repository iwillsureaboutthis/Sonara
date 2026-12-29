package com.sonara.android.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sonara.android.App
import com.sonara.shared.backup.AutoBackupFrequency
import com.sonara.shared.backup.defaultBackupFilename
import com.sonara.shared.db.MusicDatabase
import com.sonara.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.context.GlobalContext
import java.io.File
import java.util.concurrent.TimeUnit

class AutomaticBackupWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (!inputData.getBoolean(PRUNE_ONLY_KEY, false) && !awaitStartup()) return Result.retry()
        return backupMutex.withLock { doWorkLocked() }
    }

    // A scheduled run can start the process; settings and Koin are prepared off the main thread. Crash recovery skips
    // startup, so it never completes, and a failed startup cancels it. Both retry later without holding the mutex.
    private suspend fun awaitStartup(): Boolean {
        val app = applicationContext as App
        if (app.recovery.isRecovering) return false
        return try {
            app.startup.await()
            true
        } catch (error: CancellationException) {
            currentCoroutineContext().ensureActive()
            false
        }
    }

    private suspend fun doWorkLocked(): Result {
        if (inputData.getBoolean(PRUNE_ONLY_KEY, false)) {
            // Pruning must not delete the archive a restore is reading, or a
            // backup's temporary file while it is being written.
            return runCatching {
                BackupRestoreManager.withOperationLock {
                    pruneBackups(File(applicationContext.filesDir, BACKUP_DIRECTORY))
                }
            }.onFailure { if (it is CancellationException) throw it }.fold({ Result.success() }, { Result.retry() })
        }
        val settings = Settings.shared
        if (!settings.autoBackupEnabled) return Result.success()

        val directory = File(applicationContext.filesDir, BACKUP_DIRECTORY)
        val destination = File(directory, "${defaultBackupFilename(BACKUP_FILENAME_PREFIX)}.zip")
        val backupResult =
            runCatching {
                check(directory.isDirectory || directory.mkdirs()) { "Could not create automatic backup directory" }
                BackupRestoreManager(applicationContext, GlobalContext.get().get<MusicDatabase>())
                    .backup(destination)
                    .getOrThrow()
            }
        backupResult.onFailure { if (it is CancellationException) throw it }
        if (backupResult.isFailure) return Result.retry()

        settings.autoBackupLastSuccessEpochMillis = System.currentTimeMillis()
        val _ = runCatching { settings.flush() }.onFailure { if (it is CancellationException) throw it }
        val pruneResult =
            runCatching { BackupRestoreManager.withOperationLock { pruneBackups(directory) } }
        pruneResult.onFailure { if (it is CancellationException) throw it }
        if (pruneResult.isFailure) {
            WorkManager
                .getInstance(applicationContext)
                .enqueueUniqueWork(
                    PRUNE_WORK_NAME,
                    ExistingWorkPolicy.KEEP,
                    OneTimeWorkRequestBuilder<AutomaticBackupWorker>()
                        .setInputData(workDataOf(PRUNE_ONLY_KEY to true))
                        .build(),
                )
        }
        return Result.success()
    }

    private fun pruneBackups(directory: File) {
        directory
            .listFiles { file -> file.isFile && (file.extension == "tmp" || file.name.endsWith(".tmp")) }
            ?.forEach { it.delete() }
        directory
            .listFiles { file -> file.isFile && file.extension == "zip" }
            .orEmpty()
            .sortedByDescending(File::lastModified)
            .drop(MAX_RETAINED_BACKUPS)
            .forEach { check(it.delete()) { "Could not remove expired automatic backup" } }
    }

    companion object {
        private val backupMutex = Mutex()
        private const val BACKUP_DIRECTORY = "automatic-backups"
        private const val BACKUP_FILENAME_PREFIX = "sonara-backup"
        private const val MAX_RETAINED_BACKUPS = 10
        private const val WORK_NAME = "automatic-backup"
        private const val PRUNE_WORK_NAME = "automatic-backup-prune"
        private const val PRUNE_ONLY_KEY = "pruneOnly"

        fun schedule(
            context: Context,
            enabled: Boolean,
            frequency: AutoBackupFrequency,
        ) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(WORK_NAME)
                return
            }
            val request =
                PeriodicWorkRequestBuilder<AutomaticBackupWorker>(frequency.intervalMillis, TimeUnit.MILLISECONDS)
                    .build()
            workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
