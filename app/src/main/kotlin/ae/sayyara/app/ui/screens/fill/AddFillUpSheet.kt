@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ae.sayyara.app.ui.screens.fill

import ae.sayyara.app.ui.ReceiptScanAction
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.theme.NestedShape
import ae.sayyara.app.ui.theme.PillShape
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.ocr.ReceiptFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import ae.sayyara.app.ui.components.PillBadge
import ae.sayyara.app.ui.theme.badgeColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import ae.sayyara.app.R
import ae.sayyara.app.ui.LocalAppDeps
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.economyText
import ae.sayyara.app.ui.common.forStore
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.DateField
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.SwitchRow
import ae.sayyara.app.ui.components.WarningList
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.navigation.FillDraft
import ae.sayyara.core.consumption.EconomyUnit
import ae.sayyara.core.consumption.FillFeedback
import ae.sayyara.core.consumption.ValidationWarning
import ae.sayyara.core.consumption.WarningCodes
import ae.sayyara.core.model.EnergyStoreKind
import ae.sayyara.core.model.Id
import ae.sayyara.core.model.PriceSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** What the fill-up sheet should open with. [nonce] makes each request a fresh sheet. */
data class FillSheetRequest(
    val eventId: Id? = null,
    val draft: FillDraft? = null,
    val savedDraftId: Id? = null,
    val nonce: Long = System.nanoTime(),
)

/**
 * Add / edit fill-up bottom sheet. The common path is 3 taps: FAB, type the amount, Save
 * (odometer, grade and the official monthly price are prefilled; full tank defaults to on).
 */
@Composable
fun AddFillUpSheet(request: FillSheetRequest, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    // A ViewModelStore scoped to this sheet instance, cleared when the sheet leaves composition.
    val owner = remember(request) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            val vm = appViewModel { FillViewModel(it.container, request.eventId, request.draft, request.savedDraftId) }
            val state by vm.state.collectAsStateWithLifecycle()
            val settings by LocalAppDeps.current.settings.state.collectAsStateWithLifecycle()
            val unit = settings.economyUnit.forStore(if (state.isElectric) EnergyStoreKind.BATTERY else EnergyStoreKind.TANK)
            val message = if (state.draftSaved) {
                stringResource(R.string.draft_saved)
            } else {
                state.feedback?.let { feedbackText(it, unit, state.isElectric, rememberUiFormatter()) }
            }
            LaunchedEffect(state.done) {
                if (state.done) {
                    message?.let(onSaved)
                    close()
                }
            }
            FillSheetContent(state, vm, LocalAppDeps.current.receiptScanner, onCancel = close)
        }
    }
}

/** One line about the saved fill for the message bar. */
@Composable
private fun feedbackText(feedback: FillFeedback, unit: EconomyUnit, electric: Boolean, fmt: UiFormatter): String = when (feedback) {
    is FillFeedback.Economy -> {
        val now = economyText(feedback.per100km, unit, fmt)
        val usual = economyText(feedback.usualPer100km, unit, fmt)
        when (feedback.trend) {
            FillFeedback.Trend.BETTER -> stringResource(R.string.saved_economy_better, now, usual)
            FillFeedback.Trend.SAME -> stringResource(R.string.saved_economy_same, now)
            FillFeedback.Trend.WORSE -> stringResource(R.string.saved_economy_worse, now, usual)
            null -> stringResource(R.string.saved_economy_first, now)
        }
    }
    FillFeedback.NeedsNextFullTank -> stringResource(if (electric) R.string.saved_fill else R.string.saved_first_full)
    FillFeedback.Partial -> stringResource(if (electric) R.string.saved_fill else R.string.saved_partial)
    FillFeedback.Saved -> stringResource(R.string.saved_fill)
}

@Composable
fun FillSheetContent(state: FillUiState, vm: FillActions, scanner: ReceiptScanAction?, onCancel: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FillHeader(state)
        when {
            state.loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            state.noVehicle -> {
                Text(stringResource(R.string.fill_no_vehicle), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onCancel) { Text(stringResource(R.string.action_close)) }
            }
            else -> FillForm(state, vm, scanner, onCancel)
        }
    }
}

@Composable
private fun ColumnScope.FillForm(state: FillUiState, vm: FillActions, scanner: ReceiptScanAction?, onCancel: () -> Unit) {
    val fmt = rememberUiFormatter()
    val amountFocus = remember { FocusRequester() }
    var moreDetails by rememberSaveable { mutableStateOf(state.showLevels || state.missedPrevious) }

    // Header: vehicle + car-detected badge + scan receipt.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(state.vehicleName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (scanner != null) {
            FilledTonalIconButton(onClick = { scanner.scan(vm::onReceipt) }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.CameraAlt, contentDescription = stringResource(R.string.fill_scan_receipt))
            }
        }
    }
    if (state.scanFailed) {
        Text(stringResource(R.string.fill_scan_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }

    // Tap 1: amount (AED first: UAE drivers pay round amounts at the pump).
    val unitLabel = stringResource(if (state.isElectric) R.string.unit_kwh else R.string.unit_litres)
    val unitShort = stringResource(if (state.isElectric) R.string.unit_kwh else R.string.unit_litre)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val modes = listOf(AmountMode.AED, AmountMode.LITRES)
        modes.forEachIndexed { i, mode ->
            SegmentedButton(
                selected = state.amountMode == mode,
                onClick = { vm.onAmountMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
            ) {
                Text(
                    when (mode) {
                        AmountMode.LITRES -> stringResource(R.string.fill_mode_by_amount, unitLabel)
                        AmountMode.AED -> stringResource(R.string.fill_mode_by_aed)
                    },
                )
            }
        }
    }
    when (state.amountMode) {
        AmountMode.LITRES -> NumberField(
            value = state.litresText,
            onValueChange = vm::onLitres,
            label = stringResource(R.string.fill_amount_label, unitLabel),
            suffix = unitShort,
            modifier = Modifier.focusRequester(amountFocus),
            imeAction = ImeAction.Done,
        )
        AmountMode.AED -> {
            NumberField(
                value = state.totalText,
                onValueChange = vm::onTotal,
                label = stringResource(R.string.fill_total_label),
                suffix = stringResource(R.string.currency_aed),
                modifier = Modifier.focusRequester(amountFocus),
                imeAction = ImeAction.Done,
            )
            // Quick pump denominations: no keyboard needed for the common AED 50 / 100 fill.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 100, 150, 200).forEach { aed ->
                    FilterChip(
                        selected = state.totalText.trim() == aed.toString(),
                        onClick = { vm.onTotal(aed.toString()) },
                        label = { Text(stringResource(R.string.fill_quick_aed, aed)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
    // Live computed counterpart.
    val computed = when (state.amountMode) {
        AmountMode.AED -> state.amount?.let { "≈ ${fmt.number(it, 2)} $unitShort" }
        AmountMode.LITRES -> state.total?.let { "≈ ${fmt.aed(it)}" }
    }
    if (computed != null) PillBadge(computed, MaterialTheme.colorScheme.primary)
    OfficialPricePill(state, unitShort, fmt, onUseOfficial = vm::useOfficialPrice)
    AnimatedVisibility(visible = state.suggestPartial, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        PartialFillBanner(onAccept = vm::acceptPartial)
    }
    LaunchedEffect(state.amountMode) {
        if (!state.isEdit) runCatching { amountFocus.requestFocus() }
    }

    // Tap 2: odometer, prefilled, with quick steppers.
    val odo = state.odometer
    NumberField(
        value = state.odometerText,
        onValueChange = vm::onOdometer,
        label = stringResource(R.string.fill_odometer),
        suffix = stringResource(R.string.unit_km),
        supportingText = when {
            state.odometerEstimated && state.lastOdometerKm != null ->
                stringResource(R.string.fill_odometer_estimated_last, fmt.integer(state.lastOdometerKm))
            state.odometerEstimated -> stringResource(R.string.fill_odometer_estimated)
            state.lastOdometerKm != null && odo != null ->
                stringResource(R.string.fill_odometer_last_delta, fmt.integer(state.lastOdometerKm), fmt.integer(odo - state.lastOdometerKm))
            state.lastOdometerKm != null -> stringResource(R.string.fill_odometer_last, fmt.integer(state.lastOdometerKm))
            else -> null
        },
    )
    val base = odo ?: state.lastOdometerKm
    if (base != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 400).forEach { step ->
                AssistChip(
                    onClick = { vm.onOdometer((base + step).roundToInt().toString()) },
                    label = { Text(stringResource(R.string.fill_odo_step, step)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }

    DateField(stringResource(R.string.expense_date), state.date, vm::onDate, fmt, allowFuture = false)

    // Prefilled defaults: grade and station chips, pump-coded.
    if (state.grades.size > 1) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.grades.forEach { g ->
                FilterChip(
                    selected = state.grade == g,
                    onClick = { vm.onGrade(g) },
                    label = { Text(stringResource(g.labelRes())) },
                    leadingIcon = { Box(Modifier.size(10.dp).background(g.badgeColor(), CircleShape)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = g.badgeColor().copy(alpha = 0.18f)),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
    if (!state.isElectric) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StationBrands.forEach { brand ->
                FilterChip(
                    selected = state.stationBrand == brand,
                    onClick = { vm.onStation(brand) },
                    label = { Text(brand) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
    SwitchRow(
        title = stringResource(R.string.fill_full_tank),
        subtitle = stringResource(R.string.fill_full_tank_hint),
        checked = state.isFull,
        onCheckedChange = vm::onFull,
    )

    // Collapsible details keep the primary sheet short.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).clickable { moreDetails = !moreDetails }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.fill_more_details), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(if (moreDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
    }
    AnimatedVisibility(visible = moreDetails) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(
                value = state.unitPriceText,
                onValueChange = vm::onUnitPrice,
                label = stringResource(if (state.isElectric) R.string.fill_price_per_kwh else R.string.fill_price_per_litre),
                suffix = stringResource(R.string.currency_aed),
                supportingText = priceSupport(state, fmt),
            )
            if (state.officialPrice != null && state.priceSource != PriceSource.OFFICIAL_MONTH) {
                TextButton(onClick = vm::useOfficialPrice) {
                    Text(stringResource(R.string.fill_use_official_price, fmt.aed(state.officialPrice)))
                }
            }
            SwitchRow(
                title = stringResource(R.string.fill_missed_previous),
                subtitle = stringResource(R.string.fill_missed_previous_hint),
                checked = state.missedPrevious,
                onCheckedChange = vm::onMissedPrevious,
            )
            SwitchRow(
                title = stringResource(if (state.isElectric) R.string.fill_battery_level else R.string.fill_tank_level),
                checked = state.showLevels,
                onCheckedChange = vm::onShowLevels,
            )
            if (state.showLevels) {
                LevelSlider(stringResource(R.string.fill_level_before), state.levelBefore, vm::onLevelBefore)
                LevelSlider(stringResource(R.string.fill_level_after), state.levelAfter, vm::onLevelAfter)
            }
        }
    }

    WarningList(state.warnings.map { warningText(it) })

    // Tap 3: save.
    Button(
        onClick = vm::save,
        enabled = state.canSave,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        val total = state.total
        Text(
            if (total != null) stringResource(R.string.fill_save_with_total, fmt.aed(total)) else stringResource(R.string.fill_save),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
        )
    }
    if (!state.isEdit) {
        OutlinedButton(
            onClick = vm::saveDraft,
            enabled = state.canSaveDraft,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text(stringResource(R.string.draft_save)) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
        if (state.isEdit || state.isDraft) {
            TextButton(onClick = vm::delete) {
                Text(stringResource(if (state.isDraft) R.string.draft_delete else R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Everything the fill-up form can ask of its owner; FillViewModel implements it, previews fake it. */
interface FillActions {
    fun onDate(date: LocalDate?)
    fun onOdometer(text: String)
    fun onAmountMode(mode: AmountMode)
    fun onLitres(text: String)
    fun onTotal(text: String)
    fun onUnitPrice(text: String)
    fun useOfficialPrice()
    fun onGrade(grade: FuelGrade)
    fun onFull(full: Boolean)
    fun onMissedPrevious(missed: Boolean)
    fun onShowLevels(show: Boolean)
    fun onLevelBefore(v: Float)
    fun onLevelAfter(v: Float)
    fun onStation(brand: String)
    fun acceptPartial()
    fun onReceipt(fields: ReceiptFields?)
    fun save()
    fun saveDraft()
    fun delete()
}

/** Title row; car-detected fill-ups get a tinted "Detected by your car" header. */
@Composable
private fun FillHeader(state: FillUiState) {
    if (state.fromCar) {
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, NestedShape)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TintedIcon(Icons.Filled.DirectionsCar, MaterialTheme.colorScheme.secondary, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text("✨ " + stringResource(R.string.fill_from_car), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(stringResource(if (state.usesProvisionalPrice) R.string.fill_from_car_hint_provisional else R.string.fill_from_car_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    } else {
        Text(
            stringResource(
                when {
                    state.isEdit -> R.string.fill_title_edit
                    state.isDraft -> R.string.fill_title_draft
                    else -> R.string.fill_title_add
                },
            ),
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

/** Always-visible price source: official monthly UAE price, or a tap to switch back to it. */
@Composable
private fun OfficialPricePill(state: FillUiState, unitShort: String, fmt: ae.sayyara.app.ui.format.UiFormatter, onUseOfficial: () -> Unit) {
    val price = state.unitPrice
    val month = state.priceMonth
    when {
        state.priceSource == PriceSource.OFFICIAL_MONTH && price != null && month != null -> Row(
            Modifier.background(MaterialTheme.colorScheme.primaryContainer, PillShape).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(
                stringResource(R.string.fill_official_pill, fmt.monthShort(month), fmt.aed(price), unitShort),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
            )
        }
        state.usesProvisionalPrice && price != null && state.provisionalMonth != null -> PillBadge(
            stringResource(R.string.fill_provisional_pill, fmt.monthShort(state.provisionalMonth), fmt.aed(price), unitShort),
            MaterialTheme.colorScheme.secondary,
            maxLines = 2,
        )
        state.officialPrice != null -> AssistChip(
            onClick = onUseOfficial,
            label = { Text(stringResource(R.string.fill_use_official_price, fmt.aed(state.officialPrice))) },
            leadingIcon = { Icon(Icons.Filled.Verified, contentDescription = null, Modifier.size(18.dp)) },
            modifier = Modifier.heightIn(min = 48.dp),
        )
        price != null -> PillBadge(stringResource(R.string.fill_at_price, fmt.aed(price), unitShort), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Round AED amount or small volume: suggest marking the fill as partial. */
@Composable
private fun PartialFillBanner(onAccept: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer, NestedShape)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text(
            stringResource(R.string.fill_suggest_partial),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAccept, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.fill_mark_partial)) }
    }
}

@Composable
private fun priceSupport(state: FillUiState, fmt: ae.sayyara.app.ui.format.UiFormatter): String? {
    val month = state.priceMonth
    return when (state.priceSource) {
        PriceSource.OFFICIAL_MONTH -> month?.let { stringResource(R.string.fill_price_official, fmt.monthLong(it)) }
        PriceSource.RECEIPT_OCR -> stringResource(R.string.fill_price_receipt)
        PriceSource.IMPORT -> null
        PriceSource.USER -> when {
            state.usesProvisionalPrice -> stringResource(R.string.price_provisional_explain)
            state.officialPrice == null && !state.isElectric -> stringResource(R.string.fill_price_unknown)
            else -> null
        }
    }
}

@Composable
private fun LevelSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.percent_value, (value * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = value, onValueChange = onChange, valueRange = 0f..1f, steps = 19)
    }
}

/** Localized text for engine warning codes; the engine's English message is the fallback. */
@Composable
private fun warningText(w: ValidationWarning): String = when (w.code) {
    WarningCodes.ODO_NOT_INCREASING -> stringResource(R.string.warning_odo_not_increasing)
    WarningCodes.ODO_DATE_MISMATCH -> stringResource(R.string.warning_odo_date_mismatch)
    WarningCodes.IMPLAUSIBLE_CONSUMPTION -> stringResource(R.string.warning_implausible_consumption)
    WarningCodes.POSSIBLE_MISSED_FILL -> stringResource(R.string.warning_possible_missed_fill)
    WarningCodes.GAUGE_RECALIBRATE -> stringResource(R.string.warning_gauge_recalibrate)
    WarningCodes.AMOUNT_NOT_POSITIVE -> stringResource(R.string.warning_amount_not_positive)
    WarningCodes.AMOUNT_EXCEEDS_CAPACITY -> stringResource(R.string.warning_amount_exceeds_capacity)
    WarningCodes.IMPLAUSIBLE_PRICE -> stringResource(R.string.warning_implausible_price)
    WarningCodes.TOTAL_MISMATCH -> stringResource(R.string.warning_total_mismatch)
    WarningCodes.LEVEL_OUT_OF_RANGE -> stringResource(R.string.warning_level_out_of_range)
    else -> w.message
}


// ---------------------------------------------------------------- previews

private object NoFillActions : FillActions {
    override fun onDate(date: LocalDate?) = Unit
    override fun onOdometer(text: String) = Unit
    override fun onAmountMode(mode: AmountMode) = Unit
    override fun onLitres(text: String) = Unit
    override fun onTotal(text: String) = Unit
    override fun onUnitPrice(text: String) = Unit
    override fun useOfficialPrice() = Unit
    override fun onGrade(grade: FuelGrade) = Unit
    override fun onFull(full: Boolean) = Unit
    override fun onMissedPrevious(missed: Boolean) = Unit
    override fun onShowLevels(show: Boolean) = Unit
    override fun onLevelBefore(v: Float) = Unit
    override fun onLevelAfter(v: Float) = Unit
    override fun onStation(brand: String) = Unit
    override fun acceptPartial() = Unit
    override fun onReceipt(fields: ReceiptFields?) = Unit
    override fun save() = Unit
    override fun saveDraft() = Unit
    override fun delete() = Unit
}

private val previewFill = FillUiState(
    loading = false,
    vehicleName = "Nissan Altima · AUH 5",
    odometerText = "45622",
    lastOdometerKm = 45210.0,
    odometerEstimated = true,
    date = LocalDate(2026, 11, 9),
    amountMode = AmountMode.AED,
    totalText = "100",
    unitPriceText = "4.04",
    priceSource = PriceSource.OFFICIAL_MONTH,
    officialPrice = 4.04,
    priceMonth = ae.sayyara.core.model.YearMonth(2026, 11),
    grades = listOf(FuelGrade.SUPER_98, FuelGrade.SPECIAL_95, FuelGrade.E_PLUS_91, FuelGrade.DIESEL),
    grade = FuelGrade.SPECIAL_95,
    stationBrand = "ADNOC",
    suggestPartial = true,
)

@Composable
private fun FillPreview(state: FillUiState, dark: Boolean) {
    ae.sayyara.app.ui.theme.SayyaraTheme(themeMode = if (dark) ae.sayyara.app.ui.settings.ThemeMode.DARK else ae.sayyara.app.ui.settings.ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            FillSheetContent(state, NoFillActions, scanner = ReceiptScanAction { }, onCancel = {})
        }
    }
}

@Preview(name = "Light - EN", heightDp = 1300) @Composable private fun FillLight() = FillPreview(previewFill, false)
@Preview(name = "Dark - EN", heightDp = 1300) @Composable private fun FillDark() = FillPreview(previewFill, true)
@Preview(name = "Light - AR (RTL)", locale = "ar", heightDp = 1300) @Composable private fun FillArabic() = FillPreview(previewFill, false)
@Preview(name = "Detected by car - EN", heightDp = 1300) @Composable private fun FillFromCar() =
    FillPreview(previewFill.copy(fromCar = true, amountMode = AmountMode.LITRES, totalText = "", litresText = "32.5", suggestPartial = false), false)
@Preview(name = "Price not announced - EN", heightDp = 1300) @Composable private fun FillProvisional() =
    FillPreview(
        previewFill.copy(
            priceSource = PriceSource.USER, officialPrice = null, provisionalPrice = 4.04,
            provisionalMonth = ae.sayyara.core.model.YearMonth(2026, 11), priceMonth = ae.sayyara.core.model.YearMonth(2026, 12),
        ),
        false,
    )
