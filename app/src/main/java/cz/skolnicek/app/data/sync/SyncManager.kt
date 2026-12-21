package cz.skolnicek.app.data.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import cz.skolnicek.app.notify.SyncWorker
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.BackupCodec
import cz.skolnicek.app.data.prefs.UserPrefs
import cz.skolnicek.app.util.BoundedText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class SyncState(val label: String) {
    LOCAL_ONLY("Pouze lokálně"),
    CONNECTED("Připojeno k souboru"),
    SYNCED("Synchronizováno"),
    PENDING("Čeká na změnu"),
    CONFLICT("Konflikt – vyžaduje kontrolu"),
    ERROR("Chyba přístupu k souboru"),
}

data class SyncStatus(
    val state: SyncState = SyncState.LOCAL_ONLY,
    val fileName: String? = null,
    val lastSyncAt: Long = 0L,
    val message: String? = null,
)

enum class SyncResult { UP_TO_DATE, WROTE_LOCAL, PULLED_REMOTE, CONFLICT, ERROR, NO_FILE }

class SyncManager(
    private val context: Context,
    private val prefs: UserPrefs,
    private val scope: CoroutineScope,
) {

    companion object {
        const val SYNC_FILE_NAME = "skolnicek-sync.json"
        private const val BACKGROUND_SYNC = "skolnicek-background-sync"
    }

    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val mutex = Mutex()
    private var debounceJob: Job? = null
    private var watcherJob: Job? = null
    private var lastSeenModified: Long = -1L
    private var lastSeenLength: Long = -1L

    var stateProvider: (suspend () -> AppState)? = null
    var remoteApplier: (suspend (AppState) -> Unit)? = null

    fun start() {
        scope.launch {
            prefs.settings.collect { settings ->
                val current = _status.value
                if (settings.syncUri == null) {
                    _status.value = SyncStatus(SyncState.LOCAL_ONLY)
                } else if (current.state == SyncState.LOCAL_ONLY) {
                    _status.value = SyncStatus(
                        state = SyncState.CONNECTED,
                        fileName = settings.syncName,
                        lastSyncAt = settings.lastSyncAt,
                    )
                } else {
                    _status.value = current.copy(
                        fileName = settings.syncName,
                        lastSyncAt = if (settings.lastSyncAt > current.lastSyncAt) settings.lastSyncAt else current.lastSyncAt,
                    )
                }
            }
        }
        startWatcher()
    }

    fun startWatcher() {
        if (watcherJob?.isActive == true) return
        watcherJob = scope.launch {
            while (isActive) {
                delay(30_000)
                val settings = prefs.current()
                val uriString = settings.syncUri ?: continue
                val uri = Uri.parse(uriString)
                try {
                    val document = DocumentFile.fromSingleUri(context, uri)
                    val modified = document?.lastModified() ?: 0L
                    val length = document?.length() ?: -1L
                    if (modified != 0L && modified == lastSeenModified) continue
                    if (modified == 0L && length > 0 && length == lastSeenLength) continue
                    val remoteText = readRemoteText(uri)
                    if (remoteText.isBlank()) continue
                    val remote = runCatching { BackupCodec.decode(remoteText) }.getOrNull() ?: continue
                    val remoteHash = sha256(BackupCodec.encodeCompact(remote))
                    lastSeenModified = modified
                    lastSeenLength = length
                    if (remoteHash == settings.lastSyncHash) continue
                    sync()
                } catch (_: Exception) {
                    // Sledování nesmí spadnout; stav se projeví při ruční synchronizaci.
                }
            }
        }
    }

    suspend fun attachDocument(uri: Uri, displayName: String?) {
        takePersistablePermission(uri)
        prefs.setSyncFile(uri.toString(), displayName ?: uri.lastPathSegment ?: SYNC_FILE_NAME)
        _status.value = SyncStatus(SyncState.CONNECTED, displayName, 0L, null)
        lastSeenModified = -1L
        lastSeenLength = -1L
        scheduleBackgroundSync()
        startWatcher()
        sync()
    }

    suspend fun attachFolder(treeUri: Uri) {
        takePersistablePermission(treeUri)
        val folder = DocumentFile.fromTreeUri(context, treeUri)
        if (folder == null || !folder.canWrite()) {
            _status.value = SyncStatus(SyncState.ERROR, null, 0L, "Do vybrané složky nelze zapisovat.")
            return
        }
        val file = folder.findFile(SYNC_FILE_NAME)
            ?: folder.createFile("application/json", SYNC_FILE_NAME)
        if (file == null) {
            _status.value = SyncStatus(SyncState.ERROR, null, 0L, "Soubor pro synchronizaci se nepodařilo vytvořit.")
            return
        }
        takePersistablePermission(file.uri)
        prefs.setSyncFile(file.uri.toString(), file.name ?: SYNC_FILE_NAME)
        _status.value = SyncStatus(SyncState.CONNECTED, file.name, 0L, null)
        lastSeenModified = -1L
        lastSeenLength = -1L
        scheduleBackgroundSync()
        startWatcher()
        sync()
    }

    suspend fun disconnect() {
        prefs.clearSyncFile()
        lastSeenModified = -1L
        lastSeenLength = -1L
        watcherJob?.cancel()
        watcherJob = null
        try {
            WorkManager.getInstance(context).cancelUniqueWork(BACKGROUND_SYNC)
        } catch (_: Exception) {
            // WorkManager nemusí být v testech inicializovaný.
        }
        _status.value = SyncStatus(SyncState.LOCAL_ONLY)
    }

    private fun scheduleBackgroundSync() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).build()
        try {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(BACKGROUND_SYNC, ExistingPeriodicWorkPolicy.UPDATE, request)
        } catch (_: Exception) {
            // WorkManager nemusí být v testech inicializovaný.
        }
    }

    fun onLocalChange() {
        scope.launch {
            val settings = prefs.current()
            if (settings.syncUri == null) return@launch
            if (_status.value.state != SyncState.CONFLICT) {
                _status.value = _status.value.copy(state = SyncState.PENDING, message = null)
            }
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(1_500)
                sync()
            }
        }
    }

    suspend fun sync(preferLocal: Boolean = false, preferRemote: Boolean = false): SyncResult {
        val settings = prefs.current()
        val uriString = settings.syncUri
        if (uriString == null) {
            _status.value = SyncStatus(SyncState.LOCAL_ONLY)
            return SyncResult.NO_FILE
        }
        val uri = Uri.parse(uriString)
        val local = stateProvider?.invoke() ?: return SyncResult.NO_FILE

        return mutex.withLock {
            val localHash = sha256(BackupCodec.encodeCompact(local))
            val lastHash = settings.lastSyncHash

            val remoteFile = try {
                readRemote(uri)
            } catch (_: Exception) {
                _status.value = SyncStatus(
                    SyncState.ERROR,
                    settings.syncName,
                    settings.lastSyncAt,
                    "Soubor nelze přečíst. Zkontroluj oprávnění k souboru.",
                )
                return SyncResult.ERROR
            }

            if (remoteFile.text.isBlank()) {
                return writeLocal(uri, local, localHash, settings)
            }

            val remoteState = runCatching { BackupCodec.decode(remoteFile.text) }.getOrNull()
            if (remoteState == null || BackupCodec.validateState(remoteState).isNotEmpty()) {
                _status.value = SyncStatus(
                    SyncState.ERROR,
                    settings.syncName,
                    settings.lastSyncAt,
                    "Soubor neobsahuje platná data Školníčku.",
                )
                return SyncResult.ERROR
            }

            val remoteHash = sha256(BackupCodec.encodeCompact(remoteState))
            lastSeenModified = remoteFile.modified

            if (localHash == remoteHash) {
                prefs.markSynced(localHash)
                _status.value = SyncStatus(SyncState.SYNCED, settings.syncName, System.currentTimeMillis(), null)
                return SyncResult.UP_TO_DATE
            }

            val localChanged = lastHash == null || localHash != lastHash
            val remoteChanged = lastHash == null || remoteHash != lastHash

            if (preferRemote) return applyRemote(remoteState, remoteHash, settings, remoteFile.modified)
            if (preferLocal) return writeLocal(uri, local, localHash, settings)

            when {
                localChanged && !remoteChanged -> writeLocal(uri, local, localHash, settings)
                !localChanged && remoteChanged -> applyRemote(remoteState, remoteHash, settings, remoteFile.modified)
                else -> when (compareVersions(local, remoteState)) {
                    1 -> writeLocal(uri, local, localHash, settings)
                    -1 -> applyRemote(remoteState, remoteHash, settings, remoteFile.modified)
                    else -> {
                        _status.value = SyncStatus(
                            SyncState.CONFLICT,
                            settings.syncName,
                            settings.lastSyncAt,
                            "Soubor i zařízení mají novější změny. Vyber, kterou verzi ponechat.",
                        )
                        SyncResult.CONFLICT
                    }
                }
            }
        }
    }

    suspend fun applyRemoteManually(): SyncResult = sync(preferRemote = true)

    private suspend fun writeLocal(uri: Uri, state: AppState, hash: String, settings: cz.skolnicek.app.data.prefs.UserSettings): SyncResult {
        return try {
            writeRemoteText(uri, BackupCodec.encode(state))
            prefs.markSynced(hash)
            lastSeenModified = DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: -1L
            _status.value = SyncStatus(SyncState.SYNCED, settings.syncName, System.currentTimeMillis(), null)
            SyncResult.WROTE_LOCAL
        } catch (_: Exception) {
            _status.value = SyncStatus(
                SyncState.ERROR,
                settings.syncName,
                settings.lastSyncAt,
                "Zápis do souboru se nezdařil. Zkontroluj oprávnění.",
            )
            SyncResult.ERROR
        }
    }

    private suspend fun applyRemote(
        remote: AppState,
        hash: String,
        settings: cz.skolnicek.app.data.prefs.UserSettings,
        modified: Long,
    ): SyncResult {
        remoteApplier?.invoke(remote)
        prefs.markSynced(hash)
        lastSeenModified = modified
        _status.value = SyncStatus(
            SyncState.SYNCED,
            settings.syncName,
            System.currentTimeMillis(),
            "Načtena novější verze ze sdíleného souboru.",
        )
        return SyncResult.PULLED_REMOTE
    }

    /** 1 = místní je novější, -1 = soubor je novější, 0 = nelze rozhodnout. */
    private fun compareVersions(local: AppState, remote: AppState): Int {
        val localTime = local.updatedAt?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
        val remoteTime = remote.updatedAt?.let { runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
        if (localTime != remoteTime) return if (localTime > remoteTime) 1 else -1
        return local.revision.compareTo(remote.revision)
    }

    private data class RemoteFile(val text: String, val modified: Long)

    private suspend fun readRemote(uri: Uri): RemoteFile = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { BoundedText.read(it) } ?: ""
        val modified = DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: 0L
        RemoteFile(text, modified)
    }

    private suspend fun readRemoteText(uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { BoundedText.read(it) } ?: ""
    }

    private suspend fun writeRemoteText(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val stream = try {
            context.contentResolver.openOutputStream(uri, "wt")
        } catch (_: Exception) {
            null
        } ?: context.contentResolver.openOutputStream(uri, "w")
        ?: throw IllegalStateException("Soubor nelze otevřít pro zápis.")
        stream.use {
            it.write(bytes)
            it.flush()
        }
    }

    private fun takePersistablePermission(uri: Uri) {
        val resolver = context.contentResolver
        try {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Někteří poskytovatelé trvalé oprávnění nepodporují.
            }
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
