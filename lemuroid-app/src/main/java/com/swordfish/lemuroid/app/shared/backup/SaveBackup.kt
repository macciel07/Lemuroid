package com.swordfish.lemuroid.app.shared.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.swordfish.lemuroid.lib.library.CoreID
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Keeps zips of every save in Download/Indigo, where they outlive the app. There is one per day and the last
 * [KEPT_DAYS] stay, so a save that went wrong yesterday can still be recovered from the day before.
 */
object SaveBackup {
    private const val FOLDER = "Download/Indigo/"
    private const val PREFIX = "indigo-saves-"
    private const val BEFORE_RESTORE = "indigo-before-restore.zip"
    private const val KEPT_DAYS = 7
    // 3DS snapshots and caches are huge and can be made again. The saves themselves are small and do go in.
    private val SKIPPED_FOLDERS = setOf(CoreID.AZAHAR.coreName, "shaders", "shader", "cache", "log")
    private const val MAX_FILE_BYTES = 64L * 1024 * 1024

    private const val PREFERENCES = "save_backup"
    private const val KEY_LAST = "last"
    private const val KEY_COPY = "copy"
    private const val KEY_COPY_LAST = "copy_last"
    private const val KEY_COPY_FAILED = "copy_failed"

    /** What the document picker suggests for the copy outside of the phone. */
    const val COPY_NAME = "indigo-saves.zip"

    private val mutex = Mutex()

    fun lastBackupAt(context: Context): Long =
        preferences(context).getLong(KEY_LAST, 0L)

    /** State of the second copy, kept in a file the player chose, usually in Google Drive. */
    data class Copy(
        val lastAt: Long,
        val failed: Boolean,
    )

    /** Null while there is no such copy. */
    fun copy(context: Context): Copy? {
        val stored = preferences(context)
        if (!stored.contains(KEY_COPY)) return null
        return Copy(stored.getLong(KEY_COPY_LAST, 0L), stored.getBoolean(KEY_COPY_FAILED, false))
    }

    /** Null stops making the copy. */
    fun setCopyTarget(
        context: Context,
        target: Uri?,
    ) {
        val resolver = context.contentResolver
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        preferences(context).getString(KEY_COPY, null)?.let { old ->
            if (old != target?.toString()) {
                runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), access) }
            }
        }
        // Without this the file stops being ours when the phone restarts.
        target?.let { uri ->
            runCatching { resolver.takePersistableUriPermission(uri, access) }
                .onFailure { Timber.w(it, "The copy may stop working after a restart") }
        }
        preferences(context)
            .edit()
            .remove(KEY_COPY_LAST)
            .remove(KEY_COPY_FAILED)
            .apply { if (target == null) remove(KEY_COPY) else putString(KEY_COPY, target.toString()) }
            .apply()
    }

    private fun preferences(context: Context) = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    /** Writes today's backup if any save changed since the last one. Returns false only when it failed. */
    suspend fun run(
        context: Context,
        force: Boolean = false,
    ): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withLock false
                runCatching {
                    val files = saveFiles(context)
                    val newest = files.values.maxOfOrNull { it.lastModified() } ?: return@runCatching
                    val startedAt = System.currentTimeMillis()
                    updateCopy(context, files, newest, force)
                    if (!force && newest <= lastBackupAt(context)) return@runCatching

                    val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    write(context, "$PREFIX$day.zip", files)
                    preferences(context)
                        .edit()
                        .putLong(KEY_LAST, startedAt)
                        .apply()
                    deleteOld(context)
                }.onFailure { Timber.e(it, "Could not back up saves") }.isSuccess
            }
        }

    /** A failure here is only remembered: the copy on the phone matters more, and this one is tried again next time. */
    private fun updateCopy(
        context: Context,
        files: Map<String, File>,
        newest: Long,
        force: Boolean,
    ) {
        val target = preferences(context).getString(KEY_COPY, null) ?: return
        if (!force && newest <= preferences(context).getLong(KEY_COPY_LAST, 0L)) return
        val startedAt = System.currentTimeMillis()
        val result =
            runCatching {
                val prepared = File(context.cacheDir, "backup-copy.zip")
                try {
                    prepared.outputStream().use { zip(it, files) }
                    val output = context.contentResolver.openOutputStream(Uri.parse(target), "wt")
                    checkNotNull(output) { "The copy is not writable" }
                        .use { stream -> prepared.inputStream().use { it.copyTo(stream) } }
                } finally {
                    prepared.delete()
                }
            }.onFailure { Timber.e(it, "Could not update the copy of the saves") }
        preferences(context)
            .edit()
            .putBoolean(KEY_COPY_FAILED, result.isFailure)
            .apply { if (result.isSuccess) putLong(KEY_COPY_LAST, startedAt) }
            .apply()
    }

    /** Puts back every save of [source]. What was here before is kept in a backup of its own. */
    suspend fun restore(
        context: Context,
        source: Uri,
    ): Int =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val roots = roots(context)
                val unpacked = File(context.cacheDir, "restore").apply { deleteRecursively() }
                try {
                    // First everything goes to a side folder: a broken zip must not leave half of the saves replaced.
                    val names = mutableListOf<String>()
                    val input = checkNotNull(context.contentResolver.openInputStream(source)) { "Unreadable file" }
                    ZipInputStream(input.buffered()).use { zip ->
                        generateSequence { zip.nextEntry }
                            .filter { !it.isDirectory && isSafe(it.name, roots.keys) }
                            .forEach { entry ->
                                val target = File(unpacked, entry.name)
                                target.parentFile?.mkdirs()
                                target.outputStream().use { zip.copyTo(it) }
                                names += entry.name
                            }
                    }
                    if (names.isEmpty()) return@withLock 0

                    val current = saveFiles(context)
                    if (current.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        write(context, BEFORE_RESTORE, current)
                    }
                    names.forEach { name ->
                        val target = File(roots.getValue(name.substringBefore('/')), name.substringAfter('/'))
                        target.parentFile?.mkdirs()
                        File(unpacked, name).copyTo(target, overwrite = true)
                    }
                    names.count { it.startsWith("saves/") }.coerceAtLeast(1)
                } finally {
                    unpacked.deleteRecursively()
                }
            }
        }

    private fun isSafe(
        name: String,
        folders: Set<String>,
    ): Boolean {
        val parts = name.split('/')
        return parts.size >= 2 && parts.first() in folders && parts.none { it.isEmpty() || it == "." || it == ".." }
    }

    private fun roots(context: Context): Map<String, File> {
        val directories = DirectoriesManager(context)
        return mapOf(
            "saves" to directories.getSavesDirectory(),
            "states" to directories.getStatesDirectory(),
            "state-previews" to directories.getStatesPreviewDirectory(),
        )
    }

    private fun saveFiles(context: Context): Map<String, File> =
        roots(context)
            .flatMap { (name, root) ->
                root
                    .walkTopDown()
                    .onEnter { it.name !in SKIPPED_FOLDERS }
                    .filter { it.isFile && it.length() in 1..MAX_FILE_BYTES }
                    .map { "$name/${it.relativeTo(root).invariantSeparatorsPath}" to it }
                    .toList()
            }.toMap()

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun write(
        context: Context,
        name: String,
        files: Map<String, File>,
    ) {
        // Built aside first, so that a crash never damages the backup that already exists.
        val prepared = File(context.cacheDir, "backup.zip")
        try {
            prepared.outputStream().use { zip(it, files) }
            val resolver = context.contentResolver
            val existing = ownBackups(context).firstOrNull { it.name == name }?.uri
            val uri =
                existing ?: resolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER)
                    },
                )
            val output = checkNotNull(uri?.let { resolver.openOutputStream(it, "wt") }) { "Download is not writable" }
            output.use { stream -> prepared.inputStream().use { it.copyTo(stream) } }
        } finally {
            prepared.delete()
        }
    }

    private fun zip(
        output: OutputStream,
        files: Map<String, File>,
    ) {
        ZipOutputStream(output.buffered()).use { zip ->
            files.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(name).apply { time = file.lastModified() })
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private data class Backup(
        val uri: Uri,
        val name: String,
    )

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun ownBackups(context: Context): List<Backup> {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val result = mutableListOf<Backup>()
        context.contentResolver
            .query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(FOLDER),
                null,
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    result += Backup(ContentUris.withAppendedId(collection, cursor.getLong(0)), cursor.getString(1))
                }
            }
        return result
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteOld(context: Context) {
        ownBackups(context)
            .filter { it.name.startsWith(PREFIX) }
            .sortedByDescending { it.name }
            .drop(KEPT_DAYS)
            .forEach { context.contentResolver.delete(it.uri, null, null) }
    }
}
