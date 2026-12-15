package com.daily.punch.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class SyncStatus(val label: String) {
    Off("OFF"),
    Linked("LINKED"),
    Pending("PENDING"),
    Error("ERROR"),
}

/** Hard cap on a user-selected sync document; ten years of history stays under 100 KB. */
private const val MAX_SYNC_BYTES = 5L * 1024L * 1024L

/**
 * Owns the SAF document link: persistable permission, overwrite writes and restore merges.
 *
 * Every file operation runs on [Dispatchers.IO] and is wrapped, so a missing network or an
 * unreachable Drive document only sets the durable dirty flag instead of failing the punch.
 * The flag is retried on the next punch, resume or midnight rollover.
 */
class PunchSyncManager(
    context: Context,
    private val repository: PunchRepository,
) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val store = SyncStore(appContext)
    private val ioLock = Mutex()

    /** Last payload written by this process, used to skip pointless Drive rewrites. */
    private var lastWrittenCsv: String? = null

    private val _status = MutableStateFlow(statusFromStore())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** Called after a punch, task change or explicit link. Always rewrites the document. */
    suspend fun writeNow() {
        write(force = true)
    }

    /** Called on launch, resume and midnight rollover. Writes only when the payload changed. */
    suspend fun syncIfNeeded() {
        write(force = false)
    }

    /** A new document was created through `CreateDocument`. Write the current state at once. */
    suspend fun onDocumentCreated(uri: Uri) {
        persistPermissions(uri)
        store.link(uri)
        lastWrittenCsv = null
        _status.value = SyncStatus.Linked
        write(force = true)
    }

    /** An existing document was picked through `OpenDocument`. Merge it, then rewrite it. */
    suspend fun onDocumentOpened(uri: Uri) {
        val document = withContext(Dispatchers.IO) {
            runCatching {
                readCsv(uri)?.let(PunchCsvCodec::decode)
            }.getOrNull()
        }

        if (document == null) {
            _status.value = SyncStatus.Error
            return
        }

        persistPermissions(uri)

        // A malformed but parseable file must never take the app down mid-merge.
        val merged = ioLock.withLock {
            runCatching { repository.mergeFromSync(document) }.isSuccess
        }
        if (!merged) {
            _status.value = SyncStatus.Error
            return
        }

        store.link(uri)
        lastWrittenCsv = null
        _status.value = SyncStatus.Linked
        write(force = true)
    }

    private suspend fun write(force: Boolean) {
        ioLock.withLock {
            val uri = store.documentUri?.let(Uri::parse)
            if (uri == null) {
                _status.value = SyncStatus.Off
                return
            }

            val snapshot = repository.readSyncSnapshot()
            if (snapshot.tasks.isEmpty()) return

            // Serialization walks every tracked day, so it must stay off the main thread.
            val csv = withContext(Dispatchers.IO) {
                PunchCsvCodec.encode(
                    tasks = snapshot.tasks.map { task ->
                        CsvTask(
                            id = task.id,
                            name = task.name,
                            colorArgb = task.colorArgb,
                            startDate = LocalDate.ofEpochDay(task.startEpochDay),
                            sortOrder = task.sortOrder,
                        )
                    },
                    entries = snapshot.entries.map { entry ->
                        CsvEntry(
                            taskId = entry.taskId,
                            epochDay = entry.epochDay,
                            timestampMillis = entry.timestampMillis,
                        )
                    },
                    today = LocalDate.now(),
                )
            }

            val pending = store.isPending
            if (!force && !pending && csv == lastWrittenCsv) return

            val written = withContext(Dispatchers.IO) {
                runCatching { writeCsv(uri, csv) }.isSuccess
            }

            if (written) {
                store.markPending(false)
                lastWrittenCsv = csv
                _status.value = SyncStatus.Linked
            } else {
                store.markPending(true)
                _status.value = SyncStatus.Pending
            }
        }
    }

    /**
     * `wt` truncates before writing, so a Drive file never keeps trailing bytes from a
     * longer previous revision.
     */
    private fun writeCsv(uri: Uri, csv: String) {
        val stream = resolver.openOutputStream(uri, "wt")
            ?: throw IOException("Unable to open the linked sync document for writing")
        stream.use { output ->
            output.write(csv.toByteArray(Charsets.UTF_8))
            output.flush()
        }
    }

    /**
     * Reads the linked document. Anything above [MAX_SYNC_BYTES] is rejected before it is
     * buffered, so a wrong file pick cannot exhaust memory. The provider's reported size is
     * only a hint, so the stream itself is also read through a bounded buffer.
     */
    private fun readCsv(uri: Uri): String? {
        if (declaredSize(uri)?.let { it > MAX_SYNC_BYTES } == true) return null

        return resolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBounded(MAX_SYNC_BYTES) ?: return null
            bytes.toString(Charsets.UTF_8)
        }
    }

    private fun declaredSize(uri: Uri): Long? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (!cursor.moveToFirst() || index < 0 || cursor.isNull(index)) {
                null
            } else {
                cursor.getLong(index)
            }
        }
    }.getOrNull()

    /** Returns null as soon as the document grows past [limit] bytes. */
    private fun InputStream.readBounded(limit: Long): ByteArray? {
        val buffer = ByteArray(8 * 1024)
        val output = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun persistPermissions(uri: Uri) {
        val persisted = runCatching {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess

        if (!persisted) {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun statusFromStore(): SyncStatus = when {
        store.documentUri == null -> SyncStatus.Off
        store.isPending -> SyncStatus.Pending
        else -> SyncStatus.Linked
    }
}
