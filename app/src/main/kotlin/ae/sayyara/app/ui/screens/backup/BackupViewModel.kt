package ae.sayyara.app.ui.screens.backup

import ae.sayyara.app.platform.BackupException
import ae.sayyara.app.platform.BackupFile
import ae.sayyara.app.platform.BackupManager
import ae.sayyara.app.platform.RestoreSummary
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BackupMessage { BACKUP_DONE, RESTORE_DONE, WRONG_PASSPHRASE, NOT_A_BACKUP, NEWER_FORMAT, FOLDER_UNAVAILABLE, FAILED }

data class PendingRestore(val file: BackupFile, val summary: RestoreSummary)

data class BackupState(
    val loading: Boolean = true,
    val folderName: String? = null,
    val snapshots: List<BackupFile> = emptyList(),
    val busy: Boolean = false,
    val message: BackupMessage? = null,
    /** Set after a backup decrypted fine; the user confirms before anything is replaced. */
    val pendingRestore: PendingRestore? = null,
)

/** User actions on the Backup screen; implemented by [BackupViewModel]. */
interface BackupActions {
    fun onFolderPicked(uri: Uri)
    fun backupNow(passphrase: CharArray)
    fun inspect(file: BackupFile, passphrase: CharArray)
    fun confirmRestore(passphrase: CharArray)
    fun cancelRestore()
    fun messageShown()
}

class BackupViewModel(context: Context, private val manager: BackupManager) : ViewModel(), BackupActions {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    init {
        refresh()
    }

    private fun refresh() {
        viewModelScope.launch {
            val folder = runCatching { manager.backupFolder() }.getOrNull()
            val name = folder?.let { runCatching { DocumentFile.fromTreeUri(appContext, it)?.name }.getOrNull() }
            val files = if (folder != null) runCatching { manager.listSnapshots() }.getOrDefault(emptyList()) else emptyList()
            _state.update { it.copy(loading = false, folderName = name ?: folder?.lastPathSegment, snapshots = files) }
        }
    }

    override fun onFolderPicked(uri: Uri) {
        viewModelScope.launch {
            runCatching { manager.setBackupFolder(uri) }
                .onFailure { _state.update { s -> s.copy(message = BackupMessage.FOLDER_UNAVAILABLE) } }
            refresh()
        }
    }

    override fun backupNow(passphrase: CharArray) = work {
        manager.writeSnapshot(passphrase)
        _state.update { it.copy(message = BackupMessage.BACKUP_DONE) }
        refresh()
    }

    override fun inspect(file: BackupFile, passphrase: CharArray) = work {
        val summary = manager.inspect(file.uri, passphrase)
        _state.update { it.copy(pendingRestore = PendingRestore(file, summary)) }
    }

    override fun confirmRestore(passphrase: CharArray) {
        val pending = _state.value.pendingRestore ?: return
        _state.update { it.copy(pendingRestore = null) }
        work {
            manager.restore(pending.file.uri, passphrase)
            _state.update { it.copy(message = BackupMessage.RESTORE_DONE) }
        }
    }

    override fun cancelRestore() {
        _state.update { it.copy(pendingRestore = null) }
    }

    override fun messageShown() {
        _state.update { it.copy(message = null) }
    }

    private fun work(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: BackupException) {
                _state.update { it.copy(message = e.toMessage()) }
            } catch (e: Exception) {
                _state.update { it.copy(message = BackupMessage.FAILED) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    private fun BackupException.toMessage(): BackupMessage = when (this) {
        is BackupException.WrongPassphraseOrCorrupt -> BackupMessage.WRONG_PASSPHRASE
        is BackupException.NotABackup -> BackupMessage.NOT_A_BACKUP
        is BackupException.UnsupportedVersion -> BackupMessage.NEWER_FORMAT
        is BackupException.FolderUnavailable -> BackupMessage.FOLDER_UNAVAILABLE
        is BackupException.VerificationFailed -> BackupMessage.FAILED
    }
}
