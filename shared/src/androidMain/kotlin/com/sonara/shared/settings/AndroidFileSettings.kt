package com.sonara.shared.settings

import android.content.Context
import android.os.Looper
import android.util.AtomicFile
import com.sonara.shared.constants.AiSlopBlocklistCacheKey
import com.sonara.shared.constants.PersistentPlaybackStateKey
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import com.russhwolf.settings.Settings as MultiplatformSettings

internal class AndroidFileSettings(
    context: Context,
    private val delegate: MultiplatformSettings,
) : MultiplatformSettings by delegate,
    DeferredSecretWriteSettings,
    FlushableSettings,
    BatchSettings {
    private val files =
        largeSettingKeys.associateWith { key ->
            val root = if (key == AiSlopBlocklistCacheKey) context.cacheDir else context.noBackupFilesDir
            AtomicFile(File(root, "settings-blobs/$key"))
        }
    private val worker = Executors.newSingleThreadExecutor { task -> Thread(task, "settings-blobs").apply { isDaemon = true } }
    private val writeFailures = mutableMapOf<String, Exception>()

    // Last value read from or written to each blob file, so repeat reads do not block the
    // caller on the worker and disk. Entries are only stored from inside worker tasks, which
    // keeps them ordered against queued writes; mutate() drops the entry up front so a read
    // racing a pending write still queues behind it. ABSENT marks a known-missing value.
    private val cachedValues = ConcurrentHashMap<String, Any>()

    init {
        worker.submit {
            for ((key, file) in files) {
                try {
                    migrateLargeSetting(delegate, key, file.exists()) { write(file, it) }
                } catch (error: Exception) {
                    logSettingsFailure("Could not migrate blob $key", error)
                }
            }
        }
    }

    private fun <T> read(block: () -> T): T =
        try {
            worker.submit(Callable(block)).get()
        } catch (error: ExecutionException) {
            throw error.cause ?: error
        }

    private fun mutate(
        key: String,
        wait: Boolean = false,
        block: () -> Unit,
    ) {
        cachedValues.remove(key)
        val future =
            worker.submit {
                try {
                    block()
                    writeFailures.remove(key)
                } catch (error: Exception) {
                    writeFailures[key] = error
                    logSettingsFailure("Could not persist settings blob", error)
                    throw error
                }
            }
        if (wait || Looper.myLooper() != Looper.getMainLooper()) {
            try {
                future.get()
            } catch (error: ExecutionException) {
                throw error.cause ?: error
            }
        }
    }

    override fun flush() {
        try {
            read { writeFailures.values.firstOrNull()?.let { throw it } }
        } finally {
            (delegate as? FlushableSettings)?.flush()
        }
    }

    override fun checkSecretsSaved() {
        (delegate as? DeferredSecretWriteSettings)?.checkSecretsSaved()
    }

    override fun applyBatch(
        entries: List<PortableSetting>,
        removedKeys: Set<String>,
    ) {
        val (special, ordinary) = entries.partition { it.key in largeSettingKeys }
        removedKeys.filter { it in largeSettingKeys }.forEach { key ->
            mutate(key) {
                files.getValue(key).delete()
                cachedValues[key] = ABSENT
            }
        }
        special.forEach { entry ->
            mutate(entry.key) {
                write(files.getValue(entry.key), entry.value)
                cachedValues[entry.key] = entry.value
            }
        }
        delegate.applyBatch(ordinary, removedKeys + special.map { it.key })
    }

    override val keys: Set<String>
        get() = read { delegate.keys + files.filterValues { it.exists() }.keys }

    override val size: Int get() = keys.size

    override fun hasKey(key: String): Boolean {
        val file = files[key] ?: return delegate.hasKey(key)
        cachedValues[key]?.let { return it !== ABSENT }
        return read { file.exists() || delegate.hasKey(key) }
    }

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = getStringOrNull(key) ?: defaultValue

    override fun getStringOrNull(key: String): String? {
        val file = files[key] ?: return delegate.getStringOrNull(key)
        cachedValues[key]?.let { return it as? String }
        return read {
            val value =
                if (file.exists()) file.openRead().bufferedReader().use { it.readText() } else delegate.getStringOrNull(key)
            cachedValues[key] = value ?: ABSENT
            value
        }
    }

    fun <T> readPlaybackState(decode: (InputStream) -> T): T? =
        read {
            val file = files.getValue(PersistentPlaybackStateKey)
            if (file.exists()) {
                file.openRead().use { if (it.channel.size() == 0L) null else decode(it) }
            } else {
                delegate
                    .getStringOrNull(PersistentPlaybackStateKey)
                    ?.takeIf { it.isNotBlank() }
                    ?.byteInputStream()
                    ?.use(decode)
            }
        }

    fun writePlaybackState(encode: (OutputStream) -> Unit) =
        mutate(PersistentPlaybackStateKey) {
            write(files.getValue(PersistentPlaybackStateKey), encode)
            if (delegate.hasKey(PersistentPlaybackStateKey)) delegate.remove(PersistentPlaybackStateKey)
        }

    override fun putString(
        key: String,
        value: String,
    ) {
        val file = files[key]
        if (file == null) {
            delegate.putString(key, value)
        } else {
            mutate(key) {
                write(file, value)
                if (delegate.hasKey(key)) delegate.remove(key)
                cachedValues[key] = value
            }
        }
    }

    override fun remove(key: String) {
        val file = files[key]
        if (file == null) {
            delegate.remove(key)
        } else {
            mutate(key) {
                if (delegate.hasKey(key)) delegate.remove(key)
                file.delete()
                cachedValues[key] = ABSENT
            }
        }
    }

    override fun clear() {
        // Wait even on the main thread: ordinary writes go straight to the
        // delegate, so a queued clear would wipe values written after it.
        cachedValues.clear()
        mutate("clear", wait = true) {
            delegate.clear()
            files.values.forEach(AtomicFile::delete)
            writeFailures.clear()
            cachedValues.clear()
        }
    }

    private fun AtomicFile.exists(): Boolean =
        try {
            openRead().use { }
            true
        } catch (_: FileNotFoundException) {
            false
        }

    private fun write(
        file: AtomicFile,
        value: String,
    ) = write(file) { it.write(value.toByteArray(Charsets.UTF_8)) }

    private fun write(
        file: AtomicFile,
        encode: (OutputStream) -> Unit,
    ) {
        // AtomicFile does not create the settings-blobs directory on every
        // Android version, so the first blob write could fail outright.
        file.baseFile.parentFile?.mkdirs()
        val output = file.startWrite()
        try {
            encode(output)
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
    }

    private companion object {
        val ABSENT = Any()
    }
}

fun <T> Settings.readPlaybackState(decode: (InputStream) -> T): T? = (settings as AndroidFileSettings).readPlaybackState(decode)

fun Settings.writePlaybackState(encode: (OutputStream) -> Unit) = (settings as AndroidFileSettings).writePlaybackState(encode)
