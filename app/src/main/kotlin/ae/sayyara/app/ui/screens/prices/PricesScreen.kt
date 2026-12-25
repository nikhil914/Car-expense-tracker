package ae.sayyara.app.ui.screens.prices

import ae.sayyara.app.R
import ae.sayyara.app.data.PriceRefresh
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.SayyaraTheme
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.FuelPrice
import ae.sayyara.core.model.PriceStatus
import ae.sayyara.core.model.YearMonth
import ae.sayyara.core.uae.UaeFuelPrices
import ae.sayyara.core.uae.isManual
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PricesScreen(onBack: () -> Unit) {
    val vm = appViewModel { PricesViewModel(it.container.fuelPrices) }
    val state by vm.state.collectAsStateWithLifecycle()
    PricesContent(state, vm, onBack)
}

/** Stateless fuel prices screen; previewable. */
@Composable
fun PricesContent(state: PricesUiState, actions: PricesActions, onBack: () -> Unit) {
    val fmt = rememberUiFormatter()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.prices_title), onBack) },
    ) { pad ->
        Column(
            Modifier.padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChoiceChips(state.months, state.month, actions::selectMonth, { fmt.monthLong(it) })
            SayyaraCard {
                checkMessage(state, fmt)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                OutlinedButton(
                    onClick = actions::check,
                    enabled = !state.checking,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(if (state.checking) R.string.prices_checking else R.string.prices_check))
                }
            }
            Overline(stringResource(R.string.prices_enter_title), Modifier.padding(start = 4.dp, top = 10.dp))
            SayyaraCard {
                state.rows.forEachIndexed { i, row ->
                    NumberField(
                        value = row.text,
                        onValueChange = { actions.onPrice(row.grade, it) },
                        label = stringResource(row.grade.labelRes()),
                        suffix = stringResource(R.string.unit_aed),
                        supportingText = supportText(row, fmt),
                        isError = row.invalid,
                        imeAction = if (i == state.rows.lastIndex) ImeAction.Done else ImeAction.Next,
                    )
                }
                Button(
                    onClick = actions::save,
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.action_save)) }
                if (state.hasManual) {
                    TextButton(onClick = actions::useOfficial, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.prices_use_official))
                    }
                }
                Text(
                    stringResource(R.string.prices_manual_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun checkMessage(state: PricesUiState, fmt: UiFormatter): String? = when {
    state.lastCheck == null -> null
    state.lastCheck == PriceRefresh.FAILED -> stringResource(R.string.prices_check_failed)
    state.missing -> stringResource(R.string.prices_not_published, fmt.monthLong(state.month))
    state.lastCheck == PriceRefresh.UPDATED -> stringResource(R.string.prices_updated)
    else -> stringResource(R.string.prices_up_to_date)
}

@Composable
private fun supportText(row: GradePriceRow, fmt: UiFormatter): String = when {
    row.invalid -> stringResource(
        R.string.prices_invalid,
        fmt.aed(UaeFuelPrices.MIN_PLAUSIBLE_AED),
        fmt.aed(UaeFuelPrices.MAX_PLAUSIBLE_AED),
    )
    row.stored != null -> stringResource(
        when {
            row.stored.isManual -> R.string.prices_source_manual
            row.stored.status == PriceStatus.PROVISIONAL -> R.string.prices_source_online
            else -> R.string.prices_source_official
        },
    )
    row.lastKnown != null -> stringResource(R.string.prices_source_missing, fmt.aed(row.lastKnown.aedPerLitre), fmt.monthShort(row.lastKnown.month))
    else -> stringResource(R.string.prices_source_none)
}

// ---------------------------------------------------------------- previews

private object NoPricesActions : PricesActions {
    override fun check() = Unit
    override fun selectMonth(month: YearMonth) = Unit
    override fun onPrice(grade: FuelGrade, text: String) = Unit
    override fun save() = Unit
    override fun useOfficial() = Unit
}

@Composable
private fun PricesPreview(dark: Boolean) {
    val dec = YearMonth(2026, 12)
    val jan = dec.next()
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        PricesContent(
            PricesUiState(
                months = listOf(dec, jan),
                month = jan,
                rows = listOf(
                    GradePriceRow(FuelGrade.SUPER_98, "3.35", UaeFuelPrices.manual(jan, FuelGrade.SUPER_98, 3.35)),
                    GradePriceRow(FuelGrade.SPECIAL_95, "", lastKnown = FuelPrice(dec, FuelGrade.SPECIAL_95, 3.16)),
                    GradePriceRow(FuelGrade.E_PLUS_91, "33", lastKnown = FuelPrice(dec, FuelGrade.E_PLUS_91, 3.09)),
                    GradePriceRow(FuelGrade.DIESEL, "", lastKnown = FuelPrice(dec, FuelGrade.DIESEL, 4.24)),
                ),
                lastCheck = PriceRefresh.FAILED,
            ),
            NoPricesActions,
            onBack = {},
        )
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 1000)
@Composable
private fun PricesLightPreview() = PricesPreview(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 1000)
@Composable
private fun PricesDarkPreview() = PricesPreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1000)
@Composable
private fun PricesArabicPreview() = PricesPreview(false)
