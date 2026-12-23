package ae.sayyara.app.ui.screens.vehicles

import ae.sayyara.app.R
import ae.sayyara.app.data.AppContainer
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.common.newId
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.EmptyState
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.SwitchRow
import ae.sayyara.app.ui.components.TextInput
import ae.sayyara.app.ui.format.parseDecimal
import ae.sayyara.app.ui.format.parseInt
import ae.sayyara.app.ui.format.toInputText
import ae.sayyara.app.ui.components.FuelGradeBadge
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.PillBadge
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.screens.home.code
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.ChipShape
import ae.sayyara.app.ui.theme.SayyaraTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import kotlin.time.Instant
import ae.sayyara.core.model.Emirate
import ae.sayyara.core.model.EnergyStore
import ae.sayyara.core.model.EnergyStoreKind
import ae.sayyara.core.model.EnergyUnit
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.Vehicle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VehiclesViewModel(private val c: AppContainer) : ViewModel(), VehiclesActions {
    val vehicles: StateFlow<List<Vehicle>> = c.vehicles.observeVehicles()
        .map { list -> list.filter { it.deletedAt == null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val selected: StateFlow<String?> = c.vehicles.observeSelectedVehicleId()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun select(id: String) {
        viewModelScope.launch { c.vehicles.selectVehicle(id) }
    }
}

/** User actions on the Vehicles list; implemented by [VehiclesViewModel]. */
interface VehiclesActions {
    fun select(id: String)
}

@Composable
fun VehiclesScreen(onBack: () -> Unit, onEdit: (String?) -> Unit) {
    val vm = appViewModel { VehiclesViewModel(it.container) }
    val list by vm.vehicles.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    VehiclesContent(list, selected, vm, onBack, onEdit)
}

/** Stateless vehicle list; previewable. */
@Composable
fun VehiclesContent(
    list: List<Vehicle>,
    selected: String?,
    actions: VehiclesActions,
    onBack: () -> Unit,
    onEdit: (String?) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.vehicles_title), onBack) },
        floatingActionButton = {
            if (list.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { onEdit(null) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.vehicle_add)) },
                    text = { Text(stringResource(R.string.vehicle_add)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        },
    ) { pad ->
        if (list.isEmpty()) {
            EmptyState(stringResource(R.string.vehicles_empty_title), stringResource(R.string.vehicles_empty_body),
                Modifier.padding(pad), stringResource(R.string.vehicle_add)) { onEdit(null) }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(list, key = { it.id }) { v ->
                    VehicleCard(v, isSelected = v.id == selected, onSelect = { actions.select(v.id) }, onEdit = { onEdit(v.id) })
                }
            }
        }
    }
}

@Composable
private fun VehicleCard(v: Vehicle, isSelected: Boolean, onSelect: () -> Unit, onEdit: () -> Unit) {
    SayyaraCard(
        onClick = onEdit,
        container = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TintedIcon(
                if (v.defaultGrade == FuelGrade.ELECTRIC) Icons.Filled.ElectricCar else Icons.Filled.DirectionsCar,
                MaterialTheme.colorScheme.primary,
                size = 44.dp,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(v.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val details = listOfNotNull(v.make, v.model, v.year?.toString()).joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val plate = listOfNotNull(v.emirate?.code(), v.plate).joinToString(" ")
            if (plate.isNotBlank()) {
                Text(
                    plate,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier
                        .background(SayyaraTheme.colors.nested, ChipShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            FuelGradeBadge(v.defaultGrade)
            Spacer(Modifier.weight(1f))
            if (isSelected) {
                PillBadge(stringResource(R.string.vehicle_selected), MaterialTheme.colorScheme.primary, filled = true)
            } else {
                TextButton(onClick = onSelect, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vehicle_select)) }
            }
        }
    }
}

data class VehicleForm(
    val id: String? = null,
    val name: String = "",
    val make: String = "",
    val model: String = "",
    val year: String = "",
    val plate: String = "",
    val emirate: Emirate = Emirate.DUBAI,
    val grade: FuelGrade = FuelGrade.SPECIAL_95,
    /** Blank when unknown: a wrong size would trigger false fill-up warnings. */
    val tankText: String = "",
    val hasBattery: Boolean = false,
    val batteryText: String = "",
    val saved: Boolean = false,
) {
    val isEv get() = grade == FuelGrade.ELECTRIC
    val valid get() = name.isNotBlank() && (isEv || tankText.isBlank() || parseDecimal(tankText)?.let { it > 0 } == true)
}

class VehicleEditViewModel(private val c: AppContainer, private val vehicleId: String?) : ViewModel(), VehicleEditActions {
    private val _s = MutableStateFlow(VehicleForm())
    val state: StateFlow<VehicleForm> = _s.asStateFlow()
    private var existing: Vehicle? = null
    private var existingStores: List<EnergyStore> = emptyList()

    init {
        if (vehicleId != null) viewModelScope.launch {
            val v = c.vehicles.observeVehicles().first().firstOrNull { it.id == vehicleId } ?: return@launch
            val stores = c.vehicles.observeStores(v.id).first()
            existing = v; existingStores = stores
            val tank = stores.firstOrNull { it.kind == EnergyStoreKind.TANK }
            val batt = stores.firstOrNull { it.kind == EnergyStoreKind.BATTERY }
            _s.value = VehicleForm(
                id = v.id, name = v.name, make = v.make.orEmpty(), model = v.model.orEmpty(),
                year = v.year?.toString().orEmpty(), plate = v.plate.orEmpty(), emirate = v.emirate ?: Emirate.DUBAI,
                grade = v.defaultGrade, tankText = tank?.capacity?.toInputText(0).orEmpty(),
                hasBattery = batt != null && tank != null, batteryText = batt?.capacity?.toInputText(1).orEmpty(),
            )
        }
    }

    override fun update(t: (VehicleForm) -> VehicleForm) = _s.update(t)

    override fun save() {
        val f = _s.value
        if (!f.valid) return
        viewModelScope.launch {
            val now = Clock.System.now()
            val id = existing?.id ?: newId()
            val vehicle = (existing ?: Vehicle(id = id, name = f.name, updatedAt = now)).copy(
                name = f.name.trim(), make = f.make.trim().ifBlank { null }, model = f.model.trim().ifBlank { null },
                year = parseInt(f.year), plate = f.plate.trim().ifBlank { null }, emirate = f.emirate,
                defaultGrade = f.grade, updatedAt = now,
            )
            val stores = buildList {
                if (!f.isEv) {
                    val prev = existingStores.firstOrNull { it.kind == EnergyStoreKind.TANK }
                    add(EnergyStore(prev?.id ?: newId(), id, EnergyStoreKind.TANK, EnergyUnit.LITRE, parseDecimal(f.tankText), defaultGrade = f.grade))
                }
                if (f.isEv || f.hasBattery) {
                    val prev = existingStores.firstOrNull { it.kind == EnergyStoreKind.BATTERY }
                    add(EnergyStore(prev?.id ?: newId(), id, EnergyStoreKind.BATTERY, EnergyUnit.KWH, parseDecimal(f.batteryText), defaultGrade = FuelGrade.ELECTRIC))
                }
            }
            c.vehicles.upsertVehicle(vehicle, stores)
            if (existing == null) c.vehicles.selectVehicle(id)
            _s.update { it.copy(saved = true) }
        }
    }

    override fun delete() {
        viewModelScope.launch {
            existing?.let { c.vehicles.deleteVehicle(it.id) }
            _s.update { it.copy(saved = true) }
        }
    }
}

/** First-run form: name and fuel, with everything else folded away. */
@Composable
fun VehicleQuickFields(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NameField(f, update)
        FuelChoice(f, update)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).clickable { more = !more }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.vehicle_more_optional), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (more) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
        }
        if (more) {
            IdentityFields(f, update)
            CapacityFields(f, update)
        }
    }
}

/** Full vehicle form. */
@Composable
fun VehicleFormFields(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NameField(f, update)
        IdentityFields(f, update)
        FuelChoice(f, update)
        CapacityFields(f, update)
    }
}

@Composable
private fun NameField(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) =
    TextInput(f.name, { v -> update { it.copy(name = v) } }, stringResource(R.string.vehicle_name))

@Composable
private fun IdentityFields(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextInput(f.make, { v -> update { it.copy(make = v) } }, stringResource(R.string.vehicle_make))
        TextInput(f.model, { v -> update { it.copy(model = v) } }, stringResource(R.string.vehicle_model))
        NumberField(f.year, { v -> update { it.copy(year = v) } }, stringResource(R.string.vehicle_year), decimal = false)
        TextInput(f.plate, { v -> update { it.copy(plate = v) } }, stringResource(R.string.vehicle_plate))
        Overline(stringResource(R.string.vehicle_emirate))
        ChoiceChips(Emirate.entries, f.emirate, { e -> update { it.copy(emirate = e) } }, { stringResource(it.labelRes()) })
    }
}

@Composable
private fun FuelChoice(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Overline(stringResource(R.string.vehicle_grade))
        ChoiceChips(
            listOf(FuelGrade.SUPER_98, FuelGrade.SPECIAL_95, FuelGrade.E_PLUS_91, FuelGrade.DIESEL, FuelGrade.ELECTRIC),
            f.grade, { g -> update { it.copy(grade = g) } }, { stringResource(it.labelRes()) },
        )
    }
}

@Composable
private fun CapacityFields(f: VehicleForm, update: ((VehicleForm) -> VehicleForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!f.isEv) {
            NumberField(f.tankText, { v -> update { it.copy(tankText = v) } }, stringResource(R.string.vehicle_tank), supportingText = stringResource(R.string.vehicle_tank_hint), suffix = stringResource(R.string.unit_litre))
            SwitchRow(stringResource(R.string.vehicle_phev), f.hasBattery, { v -> update { it.copy(hasBattery = v) } })
        }
        if (f.isEv || f.hasBattery) {
            NumberField(f.batteryText, { v -> update { it.copy(batteryText = v) } }, stringResource(R.string.vehicle_battery), suffix = stringResource(R.string.unit_kwh))
        }
    }
}

/** Edits to the vehicle form; implemented by [VehicleEditViewModel]. */
interface VehicleEditActions {
    fun update(t: (VehicleForm) -> VehicleForm)
    fun save()
    fun delete()
}

@Composable
fun VehicleEditScreen(vehicleId: String?, onDone: () -> Unit) {
    val vm = appViewModel(key = "vehicle-$vehicleId") { VehicleEditViewModel(it.container, vehicleId) }
    val f by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(f.saved) { if (f.saved) onDone() }
    VehicleEditContent(f, isNew = vehicleId == null, actions = vm, onBack = onDone)
}

@Composable
fun VehicleEditContent(f: VehicleForm, isNew: Boolean, actions: VehicleEditActions, onBack: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(stringResource(if (isNew) R.string.vehicle_add else R.string.vehicle_edit), onBack) {
                if (!isNew) TextButton(onClick = actions::delete) { Text(stringResource(R.string.action_delete)) }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SayyaraCard { VehicleFormFields(f, actions::update) }
            Button(onClick = actions::save, enabled = f.valid, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

// ---------------------------------------------------------------- previews

private object VehiclesPreviewData {
    private val now = Instant.parse("2026-11-09T08:00:00Z")
    val list = listOf(
        Vehicle(id = "v1", name = "Nissan Altima", make = "Nissan", model = "Altima", year = 2021,
            plate = "5", emirate = Emirate.ABU_DHABI, defaultGrade = FuelGrade.SPECIAL_95, updatedAt = now),
        Vehicle(id = "v2", name = "Toyota Land Cruiser", make = "Toyota", model = "Land Cruiser", year = 2023,
            plate = "Q 48213", emirate = Emirate.DUBAI, defaultGrade = FuelGrade.SUPER_98, updatedAt = now),
        Vehicle(id = "v3", name = "Tesla Model Y", make = "Tesla", model = "Model Y", year = 2024,
            plate = "3 7781", emirate = Emirate.SHARJAH, defaultGrade = FuelGrade.ELECTRIC, updatedAt = now),
    )
    val form = VehicleForm(id = "v2", name = "Toyota Land Cruiser", make = "Toyota", model = "Land Cruiser",
        year = "2023", plate = "Q 48213", emirate = Emirate.DUBAI, grade = FuelGrade.SUPER_98, tankText = "110")
}

private object NoVehicleActions : VehiclesActions, VehicleEditActions {
    override fun select(id: String) = Unit
    override fun update(t: (VehicleForm) -> VehicleForm) = Unit
    override fun save() = Unit
    override fun delete() = Unit
}

@Composable
private fun VehiclesPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        VehiclesContent(VehiclesPreviewData.list, selected = "v1", actions = NoVehicleActions, onBack = {}, onEdit = {})
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 900)
@Composable
private fun VehiclesLightPreview() = VehiclesPreview(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 900)
@Composable
private fun VehiclesDarkPreview() = VehiclesPreview(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 900)
@Composable
private fun VehiclesArabicPreview() = VehiclesPreview(false)

@Composable
private fun VehicleEditPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        VehicleEditContent(VehiclesPreviewData.form, isNew = false, actions = NoVehicleActions, onBack = {})
    }
}

@Preview(name = "Edit - Light - EN", showBackground = true, heightDp = 1300)
@Composable
private fun VehicleEditLightPreview() = VehicleEditPreview(false)

@Preview(name = "Edit - Dark - EN", showBackground = true, heightDp = 1300)
@Composable
private fun VehicleEditDarkPreview() = VehicleEditPreview(true)

@Preview(name = "Edit - Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1300)
@Composable
private fun VehicleEditArabicPreview() = VehicleEditPreview(false)
