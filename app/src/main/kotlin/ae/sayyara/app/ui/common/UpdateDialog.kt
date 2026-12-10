package ae.sayyara.app.ui.common

import ae.sayyara.app.R
import ae.sayyara.app.platform.UpdatePrompt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

@Composable
fun UpdateDialog(prompt: UpdatePrompt, onUpdate: () -> Unit, onLater: () -> Unit) {
    val ready = prompt is UpdatePrompt.ReadyToInstall
    AlertDialog(
        onDismissRequest = onLater,
        icon = { Icon(Icons.Filled.SystemUpdate, null) },
        title = { Text(stringResource(if (ready) R.string.update_ready_title else R.string.update_available_title)) },
        text = {
            Text(
                when (prompt) {
                    is UpdatePrompt.Available -> stringResource(R.string.update_available_body, prompt.version)
                    UpdatePrompt.ReadyToInstall -> stringResource(R.string.update_ready_body)
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onUpdate) {
                Text(stringResource(if (ready) R.string.update_restart else R.string.update_action))
            }
        },
        dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.update_later)) } },
    )
}
