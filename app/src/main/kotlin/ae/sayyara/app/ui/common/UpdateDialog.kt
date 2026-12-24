package ae.sayyara.app.ui.common

import ae.sayyara.app.R
import ae.sayyara.app.platform.AppUpdater
import ae.sayyara.app.platform.UpdateState
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.SayyaraTheme
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Update prompt for the home screen. Compose it only while nothing else is open there. */
@Composable
fun UpdatePrompt(updater: AppUpdater) {
    val state by updater.state.collectAsStateWithLifecycle()
    when (val s = state) {
        is UpdateState.Available ->
            if (s.urgent) LaunchedEffect(Unit) { updater.update() }
            else UpdateDialog(
                R.string.update_available_title, R.string.update_available_body, R.string.update_action,
                onConfirm = updater::update, onLater = updater::later,
            )
        UpdateState.ReadyToInstall -> UpdateDialog(
            R.string.update_ready_title, R.string.update_ready_body, R.string.update_restart,
            onConfirm = updater::install, onLater = updater::later,
        )
        UpdateState.Failed -> UpdateDialog(
            R.string.update_failed_title, R.string.update_failed_body, R.string.update_retry,
            onConfirm = updater::update, onLater = updater::later,
        )
        UpdateState.None, UpdateState.Downloading -> Unit
    }
}

@Composable
private fun UpdateDialog(
    @StringRes title: Int,
    @StringRes body: Int,
    @StringRes confirm: Int,
    onConfirm: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        icon = { Icon(Icons.Filled.SystemUpdate, null) },
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onLater) { Text(stringResource(R.string.update_later)) } },
    )
}

@Composable
private fun UpdatePreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, dynamicColor = false) {
        UpdateDialog(R.string.update_available_title, R.string.update_available_body, R.string.update_action, {}, {})
    }
}

@Preview(name = "Light - EN")
@Composable
private fun UpdateLightPreview() = UpdatePreview(false)

@Preview(name = "Dark - EN")
@Composable
private fun UpdateDarkPreview() = UpdatePreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar")
@Composable
private fun UpdateArabicPreview() = UpdatePreview(false)
