package ae.sayyara.app.ui.screens.backup

import ae.sayyara.app.R
import ae.sayyara.app.appContainer
import ae.sayyara.app.platform.BackupFile
import ae.sayyara.app.platform.RestoreSummary
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.SayyaraTheme
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.time.Instant

const val MIN_PASSPHRASE = 8

@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm = viewModel { BackupViewModel(context, context.appContainer.backupManager) }
    val state by vm.state.collectAsStateWithLifecycle()
    BackupContent(state, vm, onBack)
}

/** Stateless Backup and restore screen; previewable. */
@Composable
fun BackupContent(state: BackupState, actions: BackupActions, onBack: () -> Unit) {
    val fmt = rememberUiFormatter()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) actions.onFolderPicked(uri)
    }
    var restoreTarget by remember { mutableStateOf<BackupFile?>(null) }
    var restorePass by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        val m = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(context.getString(m.labelRes()))
        actions.messageShown()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.backup_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (state.loading) {
            Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            item {
                Text(
                    stringResource(R.string.backup_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { FolderCard(state.folderName) { folderPicker.launch(null) } }
            if (state.folderName != null) {
                item { BackupNowCard(state.busy, actions::backupNow) }
                item { Overline(stringResource(R.string.backup_list_title), Modifier.padding(top = 6.dp, start = 4.dp)) }
                if (state.snapshots.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.backup_list_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
                items(state.snapshots, key = { it.uri.toString() }) { file ->
                    SnapshotRow(file, fmt, enabled = !state.busy) {
                        restoreTarget = file
                        restorePass = ""
                    }
                }
            }
        }
    }

    restoreTarget?.let { file ->
        if (state.pendingRestore == null) {
            PassphraseDialog(
                title = stringResource(R.string.backup_restore_title),
                onDismiss = { restoreTarget = null },
                onConfirm = { pass ->
                    restorePass = pass
                    actions.inspect(file, pass.toCharArray())
                },
            )
        }
    }
    state.pendingRestore?.let { pending ->
        ConfirmRestoreDialog(
            pending.summary,
            fmt,
            onDismiss = {
                actions.cancelRestore()
                restoreTarget = null
            },
            onConfirm = {
                actions.confirmRestore(restorePass.toCharArray())
                restoreTarget = null
                restorePass = ""
            },
        )
    }
}

@Composable
private fun FolderCard(folderName: String?, onPick: () -> Unit) {
    SayyaraCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TintedIcon(Icons.Filled.Folder, MaterialTheme.colorScheme.primary, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Overline(stringResource(R.string.backup_folder))
                Text(
                    folderName ?: stringResource(R.string.backup_folder_none),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (folderName == null) R.string.backup_folder_choose else R.string.backup_folder_change))
        }
    }
}

@Composable
private fun BackupNowCard(busy: Boolean, onBackup: (CharArray) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val tooShort = pass.isNotEmpty() && pass.length < MIN_PASSPHRASE
    val mismatch = confirm.isNotEmpty() && confirm != pass
    val ready = pass.length >= MIN_PASSPHRASE && confirm == pass && !busy
    SayyaraCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TintedIcon(Icons.Filled.Lock, MaterialTheme.colorScheme.primary, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.backup_now_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.backup_now_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PassField(pass, { pass = it }, stringResource(R.string.backup_passphrase),
            error = if (tooShort) stringResource(R.string.backup_passphrase_short, MIN_PASSPHRASE) else null)
        PassField(confirm, { confirm = it }, stringResource(R.string.backup_passphrase_confirm),
            error = if (mismatch) stringResource(R.string.backup_passphrase_mismatch) else null)
        Button(
            onClick = {
                onBackup(pass.toCharArray())
                pass = ""
                confirm = ""
            },
            enabled = ready,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.backup_now_action)) }
    }
}

@Composable
private fun PassField(value: String, onValue: (String) -> Unit, label: String, error: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SnapshotRow(file: BackupFile, fmt: UiFormatter, enabled: Boolean, onRestore: () -> Unit) {
    SayyaraCard(contentPadding = 14.dp) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onRestore).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    fmt.dateTime(Instant.fromEpochMilliseconds(file.lastModifiedMs)),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
                Text(
                    stringResource(R.string.backup_size_kb, fmt.number(file.sizeBytes / 1024.0, 1)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(Icons.Filled.Restore, contentDescription = stringResource(R.string.backup_restore_action), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PassphraseDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_restore_enter_passphrase))
                PassField(pass, { pass = it }, stringResource(R.string.backup_passphrase))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pass) }, enabled = pass.isNotEmpty()) {
                Text(stringResource(R.string.backup_restore_check))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ConfirmRestoreDialog(summary: RestoreSummary, fmt: UiFormatter, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Restore, null) },
        title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
        text = {
            Text(
                stringResource(
                    R.string.backup_restore_confirm_body,
                    fmt.dateTime(Instant.fromEpochMilliseconds(summary.createdAtMs)),
                    summary.vehicles,
                    summary.fills,
                    summary.expenses,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.backup_restore_action), color = SayyaraTheme.colors.alert)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun BackupMessage.labelRes(): Int = when (this) {
    BackupMessage.BACKUP_DONE -> R.string.backup_msg_done
    BackupMessage.RESTORE_DONE -> R.string.backup_msg_restored
    BackupMessage.WRONG_PASSPHRASE -> R.string.backup_msg_wrong_passphrase
    BackupMessage.NOT_A_BACKUP -> R.string.backup_msg_not_backup
    BackupMessage.NEWER_FORMAT -> R.string.backup_msg_newer
    BackupMessage.FOLDER_UNAVAILABLE -> R.string.backup_msg_folder
    BackupMessage.FAILED -> R.string.backup_msg_failed
}

// ---------------------------------------------------------------- previews

private object NoBackupActions : BackupActions {
    override fun onFolderPicked(uri: Uri) = Unit
    override fun backupNow(passphrase: CharArray) = Unit
    override fun inspect(file: BackupFile, passphrase: CharArray) = Unit
    override fun confirmRestore(passphrase: CharArray) = Unit
    override fun cancelRestore() = Unit
    override fun messageShown() = Unit
}

private fun previewState() = BackupState(
    loading = false,
    folderName = "Sayyara backups",
    snapshots = listOf(
        BackupFile(Uri.EMPTY, "sayyara-backup-20261208-0900.sayyara", 48_200, 1_765_184_400_000),
        BackupFile(Uri.parse("content://b"), "sayyara-backup-20261201-0900.sayyara", 46_900, 1_764_579_600_000),
    ),
)

@Composable
private fun BackupPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        BackupContent(previewState(), NoBackupActions, onBack = {})
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 1000)
@Composable
private fun BackupLightPreview() = BackupPreview(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 1000)
@Composable
private fun BackupDarkPreview() = BackupPreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1000)
@Composable
private fun BackupArabicPreview() = BackupPreview(false)
