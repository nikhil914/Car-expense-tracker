@file:OptIn(ExperimentalMaterial3Api::class)

package ae.sayyara.app.ui.screens.stats

import ae.sayyara.app.R
import ae.sayyara.app.platform.PeriodReport
import ae.sayyara.app.platform.PeriodReportPdf
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.economyValue
import ae.sayyara.app.ui.common.forStore
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.CategoryIcon
import ae.sayyara.app.ui.components.PillBadge
import ae.sayyara.app.ui.theme.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs
import ae.sayyara.app.ui.components.ChartLegend
import ae.sayyara.app.ui.components.ChartPoint
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.EmptyState
import ae.sayyara.app.ui.components.FuelGradeBadge
import ae.sayyara.app.ui.components.LineChart
import ae.sayyara.app.ui.components.LineSeries
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.StackedBar
import ae.sayyara.app.ui.components.StackedBarChart
import ae.sayyara.app.ui.components.StatTile
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.SayyaraTheme
import ae.sayyara.app.ui.theme.color
import ae.sayyara.core.model.ExpenseCategoryKey
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDate

/** User actions on the Stats screen; implemented by [StatsViewModel]. */
interface StatsActions {
    fun setPeriod(p: StatsPeriod)
}

@Composable
fun StatsScreen() {
    val vm = appViewModel { StatsViewModel(it.container, it.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fmt = rememberUiFormatter()
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val report = buildReport(context, state, fmt, rtl)
            scope.launch {
                val ok = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { PeriodReportPdf.write(report, it) }
                            ?: error("no stream")
                    }
                }.isSuccess
                Toast.makeText(context, if (ok) R.string.report_done else R.string.report_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    StatsContent(state, vm, onExportPdf = {
        val name = state.vehicleName.filter { it.isLetterOrDigit() }.ifEmpty { "car" }
        exporter.launch("dirhamdrive-report-$name.pdf")
    })
}

/** Builds the localised PDF content for the period currently shown. */
private fun buildReport(context: Context, state: StatsState, fmt: UiFormatter, rtl: Boolean): PeriodReport {
    val unit = state.settings.economyUnit.forStore(state.storeKind)
    val missing = context.getString(R.string.value_missing)
    val period = context.getString(state.period.labelRes())
    val months = state.months
    val range = if (months.isEmpty()) period else "${fmt.monthLong(months.first().month)} – ${fmt.monthLong(months.last().month)}"
    return PeriodReport(
        title = context.getString(R.string.report_title),
        subtitle = listOfNotNull(state.vehicleName, state.plate, range).joinToString(" · "),
        generated = context.getString(R.string.report_generated, fmt.date(Clock.System.now())),
        summary = listOf(
            context.getString(R.string.stats_total_spend) to fmt.aed(state.totalAed),
            context.getString(R.string.stats_distance) to "${fmt.integer(state.totalKm)} ${context.getString(R.string.unit_km)}",
            context.getString(R.string.dashboard_average) to (state.averagePer100km?.takeIf { it > 0 }
                ?.let { "${fmt.number(economyValue(it, unit), 1)} ${context.getString(unit.labelRes())}" } ?: missing),
            context.getString(R.string.stats_cost_per_km) to (state.costPerKmAed?.let { fmt.aed(it) } ?: missing),
        ),
        categoryHeader = Triple(context.getString(R.string.stats_by_category), context.getString(R.string.report_col_share), context.getString(R.string.report_col_amount)),
        categories = state.breakdown.map {
            Triple(context.getString(it.category.labelRes()), "${fmt.number(it.share * 100, 0)}%", fmt.aed(it.aed))
        },
        monthHeader = listOf(
            context.getString(R.string.report_by_month),
            context.getString(R.string.report_col_month),
            context.getString(R.string.unit_km),
            context.getString(R.string.report_col_fuel),
            context.getString(R.string.report_col_other),
            context.getString(R.string.report_col_total),
            context.getString(R.string.stats_cost_per_km),
        ),
        months = months.reversed().map { m ->
            listOf(
                fmt.monthLong(m.month),
                fmt.integer(m.km),
                fmt.integer(m.fuelAed),
                fmt.integer(m.expensesAed.values.sum()),
                fmt.integer(m.totalAed),
                m.costPerKmAed?.let { fmt.number(it, 2) } ?: missing,
            )
        },
        footer = context.getString(R.string.report_footer),
        rtl = rtl,
    )
}

/** Stateless Stats screen; previewable. */
@Composable
fun StatsContent(state: StatsState, actions: StatsActions, onExportPdf: (() -> Unit)? = null) {
    val fmt = rememberUiFormatter()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_stats)) },
                actions = {
                    if (onExportPdf != null && state.hasVehicle && state.months.isNotEmpty()) {
                        IconButton(onClick = onExportPdf) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.report_export))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            !state.hasVehicle -> EmptyState(
                title = stringResource(R.string.dashboard_no_vehicle_title),
                body = stringResource(R.string.dashboard_no_vehicle_body),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    ChoiceChips(
                        options = StatsPeriod.entries,
                        selected = state.period,
                        onSelect = actions::setPeriod,
                        label = { stringResource(it.labelRes()) },
                    )
                }
                item { SummaryCard(state, fmt) }
                item { InsightsCard(state, fmt) }
                item { BreakdownCard(state, fmt) }
                item { ConsumptionCard(state, fmt) }
                item { SpendCard(state, fmt) }
                item { CostPerKmCard(state, fmt) }
                item { PriceCard(state, fmt) }
            }
        }
    }
}

private fun StatsPeriod.labelRes(): Int = when (this) {
    StatsPeriod.M3 -> R.string.period_3m
    StatsPeriod.M6 -> R.string.period_6m
    StatsPeriod.M12 -> R.string.period_12m
    StatsPeriod.ALL -> R.string.period_all
}

@Composable
private fun SummaryCard(state: StatsState, fmt: UiFormatter) {
    val unit = state.settings.economyUnit.forStore(state.storeKind)
    val missing = stringResource(R.string.value_missing)
    val aed = stringResource(R.string.unit_aed)
    SayyaraCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.stats_total_spend), fmt.integer(state.totalAed), Modifier.weight(1f), unit = aed)
            StatTile(stringResource(R.string.stats_distance), fmt.integer(state.totalKm), Modifier.weight(1f), unit = stringResource(R.string.unit_km))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val avg = state.averagePer100km?.takeIf { it > 0 }
            StatTile(
                stringResource(R.string.dashboard_average),
                avg?.let { fmt.number(economyValue(it, unit), 1) } ?: missing,
                Modifier.weight(1f),
                unit = avg?.let { stringResource(unit.labelRes()) },
                valueColor = MaterialTheme.colorScheme.primary,
            )
            StatTile(
                stringResource(R.string.stats_cost_per_km),
                state.costPerKmAed?.let { fmt.number(it, 2) } ?: missing,
                Modifier.weight(1f),
                unit = state.costPerKmAed?.let { aed },
            )
        }
    }
}

@Composable
private fun InsightsCard(state: StatsState, fmt: UiFormatter) {
    val i = state.insights ?: return
    val unit = state.settings.economyUnit.forStore(state.storeKind)
    val tiles = buildList<Triple<String, String, String?>> {
        i.bestEconomy?.let {
            add(Triple(stringResource(R.string.insight_best_economy), fmt.monthLong(it.month), "${fmt.number(economyValue(it.value, unit), 1)} ${stringResource(unit.labelRes())}"))
        }
        i.priciestMonth?.let {
            add(Triple(stringResource(R.string.insight_priciest_month), fmt.monthLong(it.month), fmt.aed(it.value)))
        }
        i.averageMonthlyAed?.let {
            add(Triple(stringResource(R.string.insight_average_month), fmt.aed(it), null))
        }
    }
    if (tiles.isEmpty() && i.changeVsPrevious == null) return
    SayyaraCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline(stringResource(R.string.insight_title), Modifier.weight(1f))
            i.changeVsPrevious?.let { change ->
                val up = change > 0
                PillBadge(
                    stringResource(
                        if (up) R.string.insight_vs_previous_up else R.string.insight_vs_previous_down,
                        fmt.number(abs(change) * 100, 0),
                    ),
                    color = if (up) SayyaraTheme.colors.warning else SayyaraTheme.colors.success,
                )
            }
        }
        tiles.forEach { (label, value, detail) ->
            Row(
                Modifier.fillMaxWidth()
                    .background(SayyaraTheme.colors.nested, MaterialTheme.shapes.medium)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.titleSmall.tabular(), color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(state: StatsState, fmt: UiFormatter) {
    SayyaraCard {
        Overline(stringResource(R.string.stats_by_category))
        if (state.breakdown.isEmpty()) {
            Text(
                stringResource(R.string.stats_by_category_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SayyaraCard
        }
        state.breakdown.forEach { share ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryIcon(share.category, size = 32.dp)
                    Text(
                        stringResource(share.category.labelRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${fmt.number(share.share * 100, 0)}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(fmt.aed(share.aed), style = MaterialTheme.typography.titleSmall.tabular(), maxLines = 1)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(SayyaraTheme.colors.nested)) {
                    Box(
                        Modifier.fillMaxWidth(share.share.toFloat().coerceIn(0.02f, 1f)).fillMaxHeight()
                            .clip(CircleShape).background(share.category.color()),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, explain: String? = null, content: @Composable () -> Unit) {
    SayyaraCard {
        Overline(title)
        content()
        if (explain != null) {
            Text(explain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun epochDayLabel(x: Double, fmt: UiFormatter): String =
    fmt.date(LocalDate.fromEpochDays(Math.round(x)))

@Composable
private fun ConsumptionCard(state: StatsState, fmt: UiFormatter) {
    val unit = state.settings.economyUnit.forStore(state.storeKind)
    val title = stringResource(R.string.stats_consumption_trend, stringResource(unit.labelRes()))
    ChartCard(title, stringResource(R.string.stats_consumption_explain)) {
        LineChart(
            series = listOf(
                LineSeries(
                    points = state.consumption.map { ChartPoint(it.x, economyValue(it.y, unit)) },
                    color = MaterialTheme.colorScheme.primary,
                ),
            ),
            yLabel = { fmt.number(it, 1) },
            xLabel = { epochDayLabel(it, fmt) },
            contentDescription = title,
        )
    }
}

@Composable
private fun SpendCard(state: StatsState, fmt: UiFormatter) {
    val title = stringResource(R.string.stats_monthly_spend)
    val used = linkedSetOf<ExpenseCategoryKey>()
    val bars = state.months.map { m ->
        val segs = buildList {
            if (m.fuelAed > 0) { add(ExpenseCategoryKey.FUEL.color() to m.fuelAed); used += ExpenseCategoryKey.FUEL }
            m.expensesAed.entries
                .filter { it.key != ExpenseCategoryKey.FUEL && it.value > 0 }
                .sortedBy { it.key.ordinal }
                .forEach { add(it.key.color() to it.value); used += it.key }
        }
        StackedBar(fmt.monthShort(m.month), segs)
    }
    ChartCard(title) {
        StackedBarChart(bars = bars, yLabel = { fmt.integer(it) }, contentDescription = title)
        ChartLegend(used.sortedBy { it.ordinal }.map { it.color() to stringResource(it.labelRes()) })
    }
}

@Composable
private fun CostPerKmCard(state: StatsState, fmt: UiFormatter) {
    val title = stringResource(R.string.stats_cost_per_km_trend)
    ChartCard(title, stringResource(R.string.stats_cost_per_km_explain)) {
        LineChart(
            series = listOf(
                LineSeries(state.costPerKm.map { ChartPoint(it.x, it.y) }, MaterialTheme.colorScheme.secondary),
            ),
            yLabel = { fmt.number(it, 2) },
            xLabel = { fmt.monthShort(monthOfIndex(it)) },
            contentDescription = title,
        )
    }
}

@Composable
private fun PriceCard(state: StatsState, fmt: UiFormatter) {
    val title = stringResource(R.string.stats_price_history, stringResource(state.grade.labelRes()))
    val official = MaterialTheme.colorScheme.primary
    val mine = MaterialTheme.colorScheme.secondary
    SayyaraCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline(title, Modifier.weight(1f))
            FuelGradeBadge(state.grade)
        }
        LineChart(
            series = listOf(
                LineSeries(state.officialPrices.map { ChartPoint(it.x, it.y) }, official),
                LineSeries(state.userPrices.map { ChartPoint(it.x, it.y) }, mine, drawLine = false, dotRadius = 4.dp),
            ),
            yLabel = { fmt.number(it, 2) },
            xLabel = { fmt.monthShort(monthOfIndex(it)) },
            contentDescription = title,
        )
        ChartLegend(
            listOf(
                official to stringResource(R.string.stats_legend_official),
                mine to stringResource(R.string.stats_legend_your_fills),
            ),
        )
    }
}

// ---------------------------------------------------------------- previews

private object NoStatsActions : StatsActions {
    override fun setPeriod(p: StatsPeriod) = Unit
}

@Composable
private fun StatsPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        StatsContent(StatsPreviewData.state(), NoStatsActions)
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 1800)
@Composable
private fun StatsLightPreview() = StatsPreview(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 1800)
@Composable
private fun StatsDarkPreview() = StatsPreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1800)
@Composable
private fun StatsArabicPreview() = StatsPreview(false)
