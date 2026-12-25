package ae.sayyara.app.ui.screens.route

import ae.sayyara.app.R
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.CategoryIconPill
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.DateField
import ae.sayyara.app.ui.components.FuelGradeBadge
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.PillBadge
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.StatTile
import ae.sayyara.app.ui.components.SwitchRow
import ae.sayyara.app.ui.components.TabularMetricText
import ae.sayyara.app.ui.components.TextInput
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.parseInt
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.ContextPillShape
import ae.sayyara.app.ui.theme.MetricSize
import ae.sayyara.app.ui.theme.SayyaraTheme
import ae.sayyara.core.model.Emirate
import ae.sayyara.core.model.ExpenseCategoryKey
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.YearMonth
import ae.sayyara.core.route.RouteCostEstimate
import ae.sayyara.core.uae.PriceQuote
import ae.sayyara.core.uae.QuoteStatus
import ae.sayyara.core.uae.TollCharge
import ae.sayyara.core.uae.TollGate
import ae.sayyara.core.uae.TollTariffs
import ae.sayyara.core.model.LatLon
import ae.sayyara.app.ui.theme.NestedShape
import androidx.compose.ui.draw.clip
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** User actions on the trip cost screen; implemented by [RouteCostViewModel]. */
interface RouteActions {
    fun update(transform: (RouteUiState) -> RouteUiState)
    fun swap()
    fun estimate()
}

/** UAE-only trip cost: fuel at the departure month's official price + Salik/Darb + parking. */
@Composable
fun RouteCostScreen(onBack: () -> Unit) {
    val vm = appViewModel { RouteCostViewModel(it.container, it.routeProvider) }
    val s by vm.state.collectAsStateWithLifecycle()
    RouteCostContent(s, vm, onBack)
}

/** Stateless trip cost form and result; previewable. */
@Composable
fun RouteCostContent(s: RouteUiState, actions: RouteActions, onBack: () -> Unit) {
    val fmt = rememberUiFormatter()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.route_title), onBack) },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            s.estimate?.let { EstimateCard(it, s.grade, fmt) }

            SayyaraCard {
                Overline(stringResource(R.string.route_section_where))
                ChoiceChips(
                    options = DistanceMode.entries, selected = s.mode,
                    onSelect = { m -> actions.update { it.copy(mode = m) } },
                    label = { stringResource(if (it == DistanceMode.COORDINATES) R.string.route_mode_coords else R.string.route_mode_manual) },
                )
                if (s.mode == DistanceMode.COORDINATES) {
                    val from = latLonOrNull(s.fromLat, s.fromLon)
                    val to = latLonOrNull(s.toLat, s.toLon)
                    RouteMap(
                        from = from,
                        to = to,
                        polyline = s.route?.polyline.orEmpty(),
                        chargedGates = s.estimate?.tolls.orEmpty().mapNotNull { t -> TollGates[t.gateId] }.distinct(),
                        onTap = { p ->
                            val lat = String.format(Locale.US, "%.5f", p.lat)
                            val lon = String.format(Locale.US, "%.5f", p.lon)
                            if (from == null || to != null) {
                                actions.update { it.copy(fromLat = lat, fromLon = lon, toLat = "", toLon = "", route = null, estimate = null) }
                            } else {
                                actions.update { it.copy(toLat = lat, toLon = lon, route = null, estimate = null) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(280.dp).clip(NestedShape),
                    )
                    Text(stringResource(R.string.route_map_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextInput(s.fromLat, { v -> actions.update { it.copy(fromLat = v) } }, stringResource(R.string.route_from_lat), Modifier.weight(1f))
                        TextInput(s.fromLon, { v -> actions.update { it.copy(fromLon = v) } }, stringResource(R.string.route_from_lon), Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = actions::swap, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.route_swap), Modifier.padding(start = 8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextInput(s.toLat, { v -> actions.update { it.copy(toLat = v) } }, stringResource(R.string.route_to_lat), Modifier.weight(1f))
                        TextInput(s.toLon, { v -> actions.update { it.copy(toLon = v) } }, stringResource(R.string.route_to_lon), Modifier.weight(1f))
                    }
                } else {
                    NumberField(s.distanceText, { v -> actions.update { it.copy(distanceText = v) } },
                        stringResource(R.string.route_distance), suffix = stringResource(R.string.unit_km))
                }
            }

            SayyaraCard {
                Overline(stringResource(R.string.route_section_when))
                DateField(stringResource(R.string.route_departure), s.date, { d -> actions.update { it.copy(date = d) } }, fmt)
                NumberField(s.hour.toString(), { v -> parseInt(v)?.takeIf { it in 0..23 }?.let { h -> actions.update { it.copy(hour = h) } } },
                    stringResource(R.string.route_hour), decimal = false)
            }

            SayyaraCard {
                Overline(stringResource(R.string.route_section_car))
                ChoiceChips(
                    options = listOf(FuelGrade.SUPER_98, FuelGrade.SPECIAL_95, FuelGrade.E_PLUS_91, FuelGrade.DIESEL),
                    selected = s.grade, onSelect = { g -> actions.update { it.copy(grade = g) } },
                    label = { stringResource(it.labelRes()) },
                )
                NumberField(s.per100kmText, { v -> actions.update { it.copy(per100kmText = v, per100kmFromHistory = false) } },
                    stringResource(R.string.route_consumption), suffix = stringResource(R.string.unit_l_per_100km),
                    supportingText = if (s.per100kmFromHistory) stringResource(R.string.route_consumption_history) else null)
            }

            SayyaraCard {
                Overline(stringResource(R.string.route_section_trip))
                SwitchRow(stringResource(R.string.route_round_trip), s.roundTrip, { v -> actions.update { it.copy(roundTrip = v) } })
                NumberField(s.passengers.toString(), { v -> parseInt(v)?.takeIf { it in 1..20 }?.let { p -> actions.update { it.copy(passengers = p) } } },
                    stringResource(R.string.route_passengers), decimal = false)
                SwitchRow(stringResource(R.string.route_parking), s.parking, { v -> actions.update { it.copy(parking = v) } })
                if (s.parking) {
                    ChoiceChips(listOf(Emirate.DUBAI, Emirate.ABU_DHABI, Emirate.SHARJAH), s.parkingEmirate,
                        { e -> actions.update { it.copy(parkingEmirate = e) } }, { stringResource(it.labelRes()) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextInput(s.parkingZone, { v -> actions.update { it.copy(parkingZone = v) } }, stringResource(R.string.parking_zone), Modifier.weight(1f))
                        NumberField(s.parkingHoursText, { v -> actions.update { it.copy(parkingHoursText = v) } },
                            stringResource(R.string.parking_hours), Modifier.weight(1f))
                    }
                }
            }

            s.error?.let { ErrorRow(stringResource(errorRes(it))) }

            Button(onClick = actions::estimate, enabled = !s.busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                if (s.busy) {
                    CircularProgressIndicator(Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                }
                Text(stringResource(R.string.route_estimate))
            }
        }
    }
}

@Composable
private fun EstimateCard(e: RouteCostEstimate, grade: FuelGrade, fmt: UiFormatter) {
    SayyaraCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline(stringResource(R.string.route_result), Modifier.weight(1f))
            when (e.priceQuote?.status) {
                QuoteStatus.PROVISIONAL -> PillBadge(stringResource(R.string.price_provisional), MaterialTheme.colorScheme.secondary)
                QuoteStatus.FORECAST -> PillBadge(stringResource(R.string.price_forecast), MaterialTheme.colorScheme.secondary)
                else -> {}
            }
        }
        TabularMetricText(fmt.number(e.totalAed, 2), unit = stringResource(R.string.unit_aed), size = MetricSize.Hero)
        Text(
            stringResource(R.string.route_band, fmt.aed(e.lowAed), fmt.aed(e.highAed)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CategoryIconPill(
            ExpenseCategoryKey.FUEL,
            Modifier.fillMaxWidth(),
            amount = fmt.aed(e.fuelAed),
            label = stringResource(R.string.route_fuel, fmt.number(e.litres, 1)),
        )
        CategoryIconPill(
            ExpenseCategoryKey.SALIK,
            Modifier.fillMaxWidth(),
            amount = fmt.aed(e.tollAed),
            label = stringResource(R.string.route_tolls, fmt.integer(e.tolls.size)),
        )
        e.tolls.forEach { t ->
            Row(Modifier.fillMaxWidth().padding(start = 52.dp, end = 10.dp)) {
                Text(t.gateName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmt.aed(t.aed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        Text(
            stringResource(R.string.route_tolls_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (e.parkingAed > 0) {
            CategoryIconPill(ExpenseCategoryKey.PARKING, Modifier.fillMaxWidth(), amount = fmt.aed(e.parkingAed), label = stringResource(R.string.route_parking))
        }
        if (e.perPersonAed != e.totalAed) {
            StatTile(stringResource(R.string.route_per_person), fmt.number(e.perPersonAed, 2), Modifier.fillMaxWidth(), unit = stringResource(R.string.unit_aed))
        }

        e.priceQuote?.let { q ->
            Column(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, ContextPillShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FuelGradeBadge(grade)
                    Text(
                        stringResource(R.string.route_price_note, fmt.monthLong(q.month), fmt.aed(q.aedPerLitre)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (q.status != QuoteStatus.FINAL) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.route_price_change_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorRow(message: String) {
    Row(
        Modifier.fillMaxWidth()
            .background(SayyaraTheme.colors.alertContainer, ContextPillShape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = SayyaraTheme.colors.alert, modifier = Modifier.size(18.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = SayyaraTheme.colors.alert)
    }
}

private val TollGates: Map<String, TollGate> by lazy { TollTariffs.default2026().gates.associateBy { it.id } }

private fun latLonOrNull(lat: String, lon: String): LatLon? {
    val la = lat.trim().toDoubleOrNull() ?: return null
    val lo = lon.trim().toDoubleOrNull() ?: return null
    return if (la in -90.0..90.0 && lo in -180.0..180.0) LatLon(la, lo) else null
}

private fun errorRes(e: RouteError): Int = when (e) {
    RouteError.BAD_COORDINATES -> R.string.route_err_coords
    RouteError.BAD_DISTANCE -> R.string.route_err_distance
    RouteError.BAD_CONSUMPTION -> R.string.route_err_consumption
    RouteError.NO_ROUTE -> R.string.route_err_no_route
    RouteError.FAILED -> R.string.route_err_failed
}

// ---------------------------------------------------------------- previews

/** Dubai Marina to Abu Dhabi Corniche, round trip, provisional December price. */
private object RoutePreviewData {
    private val at = Instant.parse("2026-12-05T04:00:00Z")
    val estimate = RouteCostEstimate(
        litres = 26.4,
        fuelAed = 106.66,
        tolls = listOf(
            TollCharge("Salik", "jebel_ali", "Jebel Ali", at, 4.0),
            TollCharge("Darb", "saadiyat", "Sheikh Khalifa Bridge", at, 4.0),
            TollCharge("Salik", "jebel_ali", "Jebel Ali", at, 4.0),
        ),
        tollAed = 12.0,
        parkingAed = 6.0,
        totalAed = 124.66,
        perPersonAed = 62.33,
        priceQuote = PriceQuote(YearMonth(2026, 12), FuelGrade.SPECIAL_95, 4.04, QuoteStatus.PROVISIONAL),
        lowAed = 116.40,
        highAed = 133.10,
    )
    val state = RouteUiState(
        mode = DistanceMode.COORDINATES,
        fromLat = "25.0805", fromLon = "55.1403", toLat = "24.4764", toLon = "54.3215",
        date = LocalDate(2026, 12, 5), hour = 8, roundTrip = true, passengers = 2,
        parking = true, parkingEmirate = Emirate.ABU_DHABI, parkingZone = "E3", parkingHoursText = "2",
        per100kmText = "8.9", per100kmFromHistory = true, grade = FuelGrade.SPECIAL_95,
        estimate = estimate,
    )
}

private object NoRouteActions : RouteActions {
    override fun update(transform: (RouteUiState) -> RouteUiState) = Unit
    override fun swap() = Unit
    override fun estimate() = Unit
}

@Composable
private fun RoutePreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        RouteCostContent(RoutePreviewData.state, NoRouteActions, onBack = {})
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 2000)
@Composable
private fun RouteLightPreview() = RoutePreview(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 2000)
@Composable
private fun RouteDarkPreview() = RoutePreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 2000)
@Composable
private fun RouteArabicPreview() = RoutePreview(false)
