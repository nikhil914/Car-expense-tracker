package ae.sayyara.app.ui.screens.more

import ae.sayyara.app.R
import ae.sayyara.app.BuildConfig
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.format.parseDecimal
import ae.sayyara.app.ui.format.toInputText
import ae.sayyara.app.ui.settings.UiSettings
import ae.sayyara.app.ui.theme.SayyaraTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import ae.sayyara.app.ui.LocalAppDeps
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.SwitchRow
import ae.sayyara.app.ui.settings.AppLanguage
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.core.consumption.EconomyUnit
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of the More screen. */
data class MoreEntry(val icon: ImageVector, val title: Int, val subtitle: Int, val tint: Color, val onClick: () -> Unit)

@Composable
fun MoreScreen(
    onVehicles: () -> Unit, onReminders: () -> Unit, onRoute: () -> Unit, onPrices: () -> Unit,
    onImport: () -> Unit, onBackup: () -> Unit, onSettings: () -> Unit, onAbout: () -> Unit,
) {
    val c = SayyaraTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val groups = listOf(
        R.string.more_group_car to listOf(
            MoreEntry(Icons.Filled.DirectionsCar, R.string.vehicles_title, R.string.more_vehicles_sub, primary, onVehicles),
            MoreEntry(Icons.Filled.Notifications, R.string.reminders_title, R.string.more_reminders_sub, c.warning, onReminders),
        ),
        R.string.more_group_plan to listOf(
            MoreEntry(Icons.Filled.Route, R.string.route_title, R.string.more_route_sub, accent, onRoute),
            MoreEntry(Icons.Filled.LocalGasStation, R.string.prices_title, R.string.more_prices_sub, primary, onPrices),
        ),
        R.string.more_group_data to listOf(
            MoreEntry(Icons.Filled.CloudUpload, R.string.backup_title, R.string.more_backup_sub, c.success, onBackup),
            MoreEntry(Icons.Filled.FileDownload, R.string.import_title, R.string.more_import_sub, primary, onImport),
        ),
        R.string.more_group_app to listOf(
            MoreEntry(Icons.Filled.Settings, R.string.settings_title, R.string.more_settings_sub, MaterialTheme.colorScheme.onSurfaceVariant, onSettings),
            MoreEntry(Icons.Filled.Info, R.string.about_title, R.string.more_about_sub, MaterialTheme.colorScheme.onSurfaceVariant, onAbout),
        ),
    )
    MoreContent(groups)
}

/** Stateless grouped menu; previewable. */
@Composable
fun MoreContent(groups: List<Pair<Int, List<MoreEntry>>>) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_more)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            groups.forEach { (title, entries) ->
                item(key = title) {
                    Overline(stringResource(title), Modifier.padding(start = 4.dp, top = 10.dp))
                }
                item(key = "g$title") {
                    SayyaraCard(contentPadding = 6.dp) {
                        entries.forEachIndexed { i, e ->
                            if (i > 0) HorizontalDivider(Modifier.padding(start = 66.dp), color = SayyaraTheme.colors.hairline)
                            MoreRow(e)
                        }
                    }
                }
            }
            item(key = "version") {
                Text(
                    stringResource(R.string.more_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun MoreRow(e: MoreEntry) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = e.onClick)
            .heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TintedIcon(e.icon, e.tint, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(e.title), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(e.subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onBackup: () -> Unit, onImport: () -> Unit) {
    val deps = LocalAppDeps.current
    val s by deps.settings.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val bytes = deps.container.importer.exportCsv()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } }
            }.isSuccess
            Toast.makeText(context, if (ok) R.string.export_done else R.string.export_failed, Toast.LENGTH_SHORT).show()
        }
    }
    SettingsContent(
        settings = s,
        actions = object : SettingsActions {
            override fun setLanguage(language: AppLanguage) = deps.settings.setLanguage(language)
            override fun update(transform: (UiSettings) -> UiSettings) = deps.settings.update(transform)
            override fun exportCsv() = exporter.launch("sayyara-export.csv")
            override fun openBackup() = onBackup()
            override fun openImport() = onImport()
        },
        onBack = onBack,
    )
}

interface SettingsActions {
    fun setLanguage(language: AppLanguage)
    fun update(transform: (UiSettings) -> UiSettings)
    fun exportCsv()
    fun openBackup()
    fun openImport()
}

/** Stateless settings screen; previewable. */
@Composable
fun SettingsContent(settings: UiSettings, actions: SettingsActions, onBack: () -> Unit) {
    val s = settings
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.settings_title), onBack) },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsSection(R.string.settings_section_appearance) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
                ChoiceChips(AppLanguage.entries, s.language, actions::setLanguage, {
                    when (it) {
                        AppLanguage.SYSTEM -> stringResource(R.string.settings_system)
                        AppLanguage.ENGLISH -> "English"
                        AppLanguage.ARABIC -> "العربية"
                    }
                })
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
                ChoiceChips(ThemeMode.entries, s.theme, { t -> actions.update { it.copy(theme = t) } }, {
                    stringResource(when (it) {
                        ThemeMode.SYSTEM -> R.string.settings_system
                        ThemeMode.LIGHT -> R.string.settings_theme_light
                        ThemeMode.DARK -> R.string.settings_theme_dark
                    })
                })
                SwitchRow(stringResource(R.string.settings_dynamic_color), s.dynamicColor, { v -> actions.update { it.copy(dynamicColor = v) } })
            }
            SettingsSection(R.string.settings_section_units) {
                Text(stringResource(R.string.settings_economy_unit), style = MaterialTheme.typography.titleSmall)
                ChoiceChips(listOf(EconomyUnit.KM_PER_L, EconomyUnit.L_PER_100KM, EconomyUnit.MPG_US), s.economyUnit,
                    { u -> actions.update { it.copy(economyUnit = u) } }, { stringResource(it.labelRes()) })
            }
            SettingsSection(R.string.settings_section_budget) {
                var text by rememberSaveable { mutableStateOf(s.monthlyBudgetAed?.toInputText(0).orEmpty()) }
                val parsed = parseDecimal(text)
                val invalid = text.isNotBlank() && (parsed == null || parsed <= 0)
                NumberField(
                    value = text,
                    onValueChange = { v ->
                        text = v
                        val b = parseDecimal(v)
                        if (v.isBlank()) actions.update { it.copy(monthlyBudgetAed = null) }
                        else if (b != null && b > 0) actions.update { it.copy(monthlyBudgetAed = b) }
                    },
                    label = stringResource(R.string.settings_budget),
                    suffix = stringResource(R.string.unit_aed),
                    supportingText = stringResource(if (invalid) R.string.settings_budget_invalid else R.string.settings_budget_help),
                    isError = invalid,
                    decimal = false,
                    imeAction = ImeAction.Done,
                )
            }
            SettingsSection(R.string.settings_section_data) {
                SettingsLink(Icons.Filled.CloudUpload, R.string.backup_title, actions::openBackup)
                SettingsLink(Icons.Filled.FileDownload, R.string.import_title, actions::openImport)
                SettingsLink(Icons.Filled.FileUpload, R.string.settings_export, actions::exportCsv)
            }
        }
    }
}

@Composable
private fun SettingsSection(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Overline(stringResource(title), Modifier.padding(start = 4.dp, top = 10.dp))
    SayyaraCard(content = content)
}

@Composable
private fun SettingsLink(icon: ImageVector, title: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TintedIcon(icon, MaterialTheme.colorScheme.primary, size = 36.dp)
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val PRIVACY_POLICY_URL = "https://nikhil914.github.io/sayyara/privacy/"
private const val PRICE_SOURCE_URL = "https://www.wam.ae/en"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Scaffold(topBar = { BackTopBar(stringResource(R.string.about_title), onBack) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.about_body))
            Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.privacy_body))
            TextButton(onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) }) { Text(stringResource(R.string.privacy_policy_link)) }
            Text(stringResource(R.string.about_price_disclaimer), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { uriHandler.openUri(PRICE_SOURCE_URL) }) { Text(stringResource(R.string.about_price_source_link)) }
        }
    }
}

// ---------------------------------------------------------------- previews

private object NoSettingsActions : SettingsActions {
    override fun setLanguage(language: AppLanguage) = Unit
    override fun update(transform: (UiSettings) -> UiSettings) = Unit
    override fun exportCsv() = Unit
    override fun openBackup() = Unit
    override fun openImport() = Unit
}

@Composable
private fun MorePreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        MoreScreen({}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "More Light - EN", showBackground = true, heightDp = 900)
@Composable
private fun MoreLightPreview() = MorePreview(false)

@Preview(name = "More Dark - EN", showBackground = true, heightDp = 900)
@Composable
private fun MoreDarkPreview() = MorePreview(true)

@Preview(name = "More Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 900)
@Composable
private fun MoreArabicPreview() = MorePreview(false)

@Composable
private fun SettingsPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        SettingsContent(UiSettings(monthlyBudgetAed = 1500.0), NoSettingsActions, onBack = {})
    }
}

@Preview(name = "Settings Light - EN", showBackground = true, heightDp = 1200)
@Composable
private fun SettingsLightPreview() = SettingsPreview(false)

@Preview(name = "Settings Dark - EN", showBackground = true, heightDp = 1200)
@Composable
private fun SettingsDarkPreview() = SettingsPreview(true)

@Preview(name = "Settings Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1200)
@Composable
private fun SettingsArabicPreview() = SettingsPreview(false)
