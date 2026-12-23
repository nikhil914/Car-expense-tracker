package ae.sayyara.app.ui.screens.reminders

import ae.sayyara.app.R
import ae.sayyara.app.data.AppContainer
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.common.newId
import ae.sayyara.app.ui.common.rememberNotificationRequest
import ae.sayyara.app.ui.common.rememberNotificationsOn
import ae.sayyara.app.ui.common.rememberTurnOnNotifications
import ae.sayyara.app.ui.common.selectedVehicleData
import ae.sayyara.app.ui.components.BackTopBar
import ae.sayyara.app.ui.components.ChoiceChips
import ae.sayyara.app.ui.components.DateField
import ae.sayyara.app.ui.components.EmptyState
import ae.sayyara.app.ui.components.NumberField
import ae.sayyara.app.ui.components.TextInput
import ae.sayyara.app.ui.format.parseDecimal
import ae.sayyara.app.ui.format.parseInt
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.app.ui.format.toInputText
import ae.sayyara.app.ui.screens.home.ReminderDue
import ae.sayyara.app.ui.screens.home.ReminderDueRow
import ae.sayyara.app.ui.components.Overline
import ae.sayyara.app.ui.components.SayyaraCard
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.screens.home.MulkiyaSetupBanner
import ae.sayyara.app.ui.settings.ThemeMode
import ae.sayyara.app.ui.theme.NestedShape
import ae.sayyara.app.ui.theme.SayyaraTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import ae.sayyara.core.model.Reminder
import ae.sayyara.core.model.ReminderKind
import ae.sayyara.core.reminders.ReminderPlanner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

private fun today(): LocalDate = Clock.System.todayIn(TimeZone.of("Asia/Dubai"))

class RemindersViewModel(private val c: AppContainer) : ViewModel(), RemindersActions {
    val items: StateFlow<List<ReminderDue>> = c.selectedVehicleData().map { d ->
        if (d == null) return@map emptyList()
        val odo = d.lastOdometerKm(); val kmDay = d.kmPerDay(); val t = today()
        d.reminders.filter { !it.done }
            .mapNotNull { r -> runCatching { ReminderDue(r, ReminderPlanner.due(r, t, odo, kmDay)) }.getOrNull() }
            .sortedWith(compareBy({ !it.due.overdue }, { it.due.daysLeft ?: Int.MAX_VALUE }))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Mark done; repeating reminders roll forward via ReminderPlanner.next. */
    override fun complete(r: Reminder) {
        viewModelScope.launch {
        val odo = c.selectedVehicleData().first()?.lastOdometerKm()
        c.reminders.upsert(r.copy(done = true))
        ReminderPlanner.next(r, today(), odo)?.let { c.reminders.upsert(it.copy(id = newId(), done = false)) }
        }
    }

    /** True once a Mulkiya renewal reminder exists, so the setup banner hides. */
    val hasMulkiya: StateFlow<Boolean> = c.selectedVehicleData().map { d ->
        d == null || d.reminders.any { it.kind == ReminderKind.MULKIYA && !it.done }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
}

/** User actions on the Reminders list; implemented by [RemindersViewModel]. */
interface RemindersActions {
    fun complete(r: Reminder)
}

@Composable
fun RemindersScreen(onBack: () -> Unit, onEdit: (String?) -> Unit, onMulkiya: () -> Unit) {
    val vm = appViewModel { RemindersViewModel(it.container) }
    val items by vm.items.collectAsStateWithLifecycle()
    val hasMulkiya by vm.hasMulkiya.collectAsStateWithLifecycle()
    RemindersContent(
        items, hasMulkiya, vm, onBack, onEdit, onMulkiya,
        notificationsOff = !rememberNotificationsOn(),
        onTurnOnNotifications = rememberTurnOnNotifications(),
    )
}

/** Stateless reminders list: overdue first, then upcoming; previewable. */
@Composable
fun RemindersContent(
    items: List<ReminderDue>,
    hasMulkiya: Boolean,
    actions: RemindersActions,
    onBack: () -> Unit,
    onEdit: (String?) -> Unit,
    onMulkiya: () -> Unit,
    notificationsOff: Boolean = false,
    onTurnOnNotifications: () -> Unit = {},
) {
    val fmt = rememberUiFormatter()
    val (overdue, upcoming) = items.partition { it.due.overdue }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.reminders_title), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEdit(null) },
                icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.reminder_add)) },
                text = { Text(stringResource(R.string.reminder_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.heightIn(min = 56.dp),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (notificationsOff && items.isNotEmpty()) item { NotificationsOffBanner(onTurnOnNotifications) }
            if (!hasMulkiya) item { MulkiyaSetupBanner(onMulkiya) }
            if (items.isEmpty()) {
                item { EmptyState(stringResource(R.string.reminders_empty_title), stringResource(R.string.reminders_empty_body)) }
            }
            listOf(R.string.reminder_overdue to overdue, R.string.dashboard_upcoming to upcoming)
                .filter { it.second.isNotEmpty() }
                .forEach { (header, group) ->
                    item(key = "h$header") {
                        SayyaraCard {
                            Overline(stringResource(header), color = if (group === overdue) SayyaraTheme.colors.alert else MaterialTheme.colorScheme.onSurfaceVariant)
                            group.forEach { item ->
                                ReminderDueRow(
                                    item, fmt,
                                    Modifier.clip(NestedShape).clickable { onEdit(item.reminder.id) },
                                    trailing = {
                                        IconButton(onClick = { actions.complete(item.reminder) }) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.reminder_done), tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
        }
    }
}

/** Shown while Android blocks the app's notifications, so reminders would stay silent. */
@Composable
private fun NotificationsOffBanner(onTurnOn: () -> Unit) {
    SayyaraCard(container = SayyaraTheme.colors.alertContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TintedIcon(Icons.Filled.NotificationsOff, SayyaraTheme.colors.alert, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.notifications_off_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.notifications_off_body), style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = onTurnOn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.notifications_turn_on))
        }
    }
}

data class ReminderForm(
    val kind: ReminderKind = ReminderKind.SERVICE,
    val title: String = "",
    val dueDate: LocalDate? = null,
    val dueOdoText: String = "",
    val repeatMonthsText: String = "",
    val repeatKmText: String = "",
    val leadDaysText: String = "14",
    val saved: Boolean = false,
    val deleted: Boolean = false,
) {
    val valid get() = title.isNotBlank() && (dueDate != null || parseDecimal(dueOdoText) != null)
}

class ReminderEditViewModel(private val c: AppContainer, private val id: String?) : ViewModel(), ReminderEditActions {
    private val _s = MutableStateFlow(ReminderForm())
    val state: StateFlow<ReminderForm> = _s.asStateFlow()
    private var existing: Reminder? = null

    init {
        if (id != null) viewModelScope.launch {
            val r = c.selectedVehicleData().first()?.reminders?.firstOrNull { it.id == id } ?: return@launch
            existing = r
            _s.value = ReminderForm(r.kind, r.title, r.dueDate, r.dueOdometerKm?.toInputText(0).orEmpty(),
                r.repeatMonths?.toString().orEmpty(), r.repeatKm?.toInputText(0).orEmpty(), r.leadDays.toString())
        }
    }

    override fun update(t: (ReminderForm) -> ReminderForm) = _s.update(t)

    override fun save() {
        viewModelScope.launch { doSave() }
    }

    private suspend fun doSave() {
        val f = _s.value
        val vehicleId = c.selectedVehicleData().first()?.vehicle?.id ?: return
        val base = existing ?: Reminder(id = newId(), vehicleId = vehicleId, kind = f.kind, title = f.title)
        c.reminders.upsert(base.copy(kind = f.kind, title = f.title.trim(), dueDate = f.dueDate,
            dueOdometerKm = parseDecimal(f.dueOdoText), repeatMonths = parseInt(f.repeatMonthsText),
            repeatKm = parseDecimal(f.repeatKmText), leadDays = parseInt(f.leadDaysText) ?: 14))
        _s.update { it.copy(saved = true) }
    }

    override fun delete() {
        viewModelScope.launch {
            existing?.let { c.reminders.delete(it.id) }
            _s.update { it.copy(deleted = true) }
        }
    }
}

/** Edits to the reminder form; implemented by [ReminderEditViewModel]. */
interface ReminderEditActions {
    fun update(t: (ReminderForm) -> ReminderForm)
    fun save()
    fun delete()
}

@Composable
fun ReminderEditScreen(reminderId: String?, onDone: () -> Unit) {
    val vm = appViewModel(key = "reminder-$reminderId") { ReminderEditViewModel(it.container, reminderId) }
    val f by vm.state.collectAsStateWithLifecycle()
    val askThenLeave = rememberNotificationRequest(onDone)
    LaunchedEffect(f.saved) { if (f.saved) askThenLeave() }
    LaunchedEffect(f.deleted) { if (f.deleted) onDone() }
    ReminderEditContent(f, isNew = reminderId == null, actions = vm, onBack = onDone)
}

@Composable
fun ReminderEditContent(f: ReminderForm, isNew: Boolean, actions: ReminderEditActions, onBack: () -> Unit) {
    val fmt = rememberUiFormatter()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(stringResource(if (isNew) R.string.reminder_add else R.string.reminder_edit), onBack) {
                if (!isNew) TextButton(onClick = actions::delete) { Text(stringResource(R.string.action_delete)) }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SayyaraCard {
                ChoiceChips(ReminderKind.entries, f.kind, { k -> actions.update { it.copy(kind = k) } }, { stringResource(it.labelRes()) })
                TextInput(f.title, { v -> actions.update { it.copy(title = v) } }, stringResource(R.string.reminder_title_field))
            }
            SayyaraCard {
                Overline(stringResource(R.string.reminder_due_section))
                DateField(stringResource(R.string.reminder_due_date), f.dueDate, { d -> actions.update { it.copy(dueDate = d) } }, fmt, allowClear = true)
                NumberField(f.dueOdoText, { v -> actions.update { it.copy(dueOdoText = v) } }, stringResource(R.string.reminder_due_odo), suffix = stringResource(R.string.unit_km))
                NumberField(f.leadDaysText, { v -> actions.update { it.copy(leadDaysText = v) } }, stringResource(R.string.reminder_lead_days), decimal = false)
            }
            SayyaraCard {
                Overline(stringResource(R.string.reminder_repeat_section))
                NumberField(f.repeatMonthsText, { v -> actions.update { it.copy(repeatMonthsText = v) } }, stringResource(R.string.reminder_repeat_months), decimal = false)
                NumberField(f.repeatKmText, { v -> actions.update { it.copy(repeatKmText = v) } }, stringResource(R.string.reminder_repeat_km), suffix = stringResource(R.string.unit_km))
            }
            Button(onClick = actions::save, enabled = f.valid, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

class MulkiyaWizardViewModel(private val c: AppContainer) : ViewModel(), MulkiyaWizardActions {
    val expiry = MutableStateFlow<LocalDate?>(null)
    val preview = MutableStateFlow<List<Reminder>>(emptyList())
    val done = MutableStateFlow(false)

    override fun setExpiry(d: LocalDate?) {
        viewModelScope.launch {
            expiry.value = d
            val v = c.selectedVehicleData().first()?.vehicle ?: return@launch
            preview.value = if (d == null) emptyList() else ReminderPlanner.mulkiyaChain(v.id, d, v.year, today(), ::newId)
        }
    }

    override fun confirm() {
        viewModelScope.launch {
            preview.value.forEach { c.reminders.upsert(it) }
            done.value = true
        }
    }
}

/** Mulkiya wizard actions; implemented by [MulkiyaWizardViewModel]. */
interface MulkiyaWizardActions {
    fun setExpiry(d: LocalDate?)
    fun confirm()
}

@Composable
fun MulkiyaWizardScreen(onDone: () -> Unit) {
    val vm = appViewModel { MulkiyaWizardViewModel(it.container) }
    val expiry by vm.expiry.collectAsStateWithLifecycle()
    val preview by vm.preview.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val askThenLeave = rememberNotificationRequest(onDone)
    LaunchedEffect(done) { if (done) askThenLeave() }
    MulkiyaWizardContent(expiry, preview, vm, onDone)
}

/** Stateless Mulkiya wizard: expiry date, then the reminder chain it creates; previewable. */
@Composable
fun MulkiyaWizardContent(expiry: LocalDate?, preview: List<Reminder>, actions: MulkiyaWizardActions, onBack: () -> Unit) {
    val fmt = rememberUiFormatter()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackTopBar(stringResource(R.string.mulkiya_setup), onBack) },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SayyaraCard(container = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TintedIcon(Icons.Filled.Badge, MaterialTheme.colorScheme.primary, size = 40.dp)
                    Text(stringResource(R.string.mulkiya_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            SayyaraCard {
                DateField(stringResource(R.string.mulkiya_expiry), expiry, actions::setExpiry, fmt)
                if (preview.isNotEmpty()) {
                    Overline(stringResource(R.string.mulkiya_preview_title))
                    preview.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(SayyaraTheme.colors.nested, NestedShape)
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TintedIcon(if (r.kind == ReminderKind.MULKIYA) Icons.Filled.Badge else Icons.Filled.Notifications, MaterialTheme.colorScheme.primary)
                            Text(
                                r.title.ifBlank { stringResource(r.kind.labelRes()) },
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                r.dueDate?.let(fmt::date).orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Button(onClick = actions::confirm, enabled = preview.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.mulkiya_create, fmt.integer(preview.size)))
            }
        }
    }
}

// ---------------------------------------------------------------- previews

private object RemindersPreviewData {
    val overdueOil = Reminder("r1", "v1", ReminderKind.OIL, "Oil change", dueOdometerKm = 45_090.0)
    val insurance = Reminder("r2", "v1", ReminderKind.INSURANCE, "Insurance renewal", dueDate = LocalDate(2026, 12, 1), leadDays = 21)
    val tyres = Reminder("r3", "v1", ReminderKind.TYRES, "Tyre rotation", dueOdometerKm = 50_000.0)
    val items = listOf(
        ReminderDue(overdueOil, ReminderPlanner.Due("r1", null, null, -120.0, true)),
        ReminderDue(insurance, ReminderPlanner.Due("r2", LocalDate(2026, 12, 1), 22, null, false)),
        ReminderDue(tyres, ReminderPlanner.Due("r3", null, null, 4_800.0, false)),
    )
    val chain = listOf(
        Reminder("m1", "v1", ReminderKind.INSPECTION, "Vehicle inspection", dueDate = LocalDate(2027, 2, 14)),
        Reminder("m2", "v1", ReminderKind.INSURANCE, "Insurance renewal", dueDate = LocalDate(2027, 2, 23)),
        Reminder("m3", "v1", ReminderKind.MULKIYA, "Mulkiya renewal", dueDate = LocalDate(2027, 3, 16)),
    )
    val form = ReminderForm(ReminderKind.SERVICE, "Annual service", LocalDate(2027, 1, 10), "60000", "12", "10000", "14")
}

private object NoReminderActions : RemindersActions, ReminderEditActions, MulkiyaWizardActions {
    override fun complete(r: Reminder) = Unit
    override fun update(t: (ReminderForm) -> ReminderForm) = Unit
    override fun save() = Unit
    override fun delete() = Unit
    override fun setExpiry(d: LocalDate?) = Unit
    override fun confirm() = Unit
}

@Composable
private fun ReminderPreviews(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        RemindersContent(
            RemindersPreviewData.items, hasMulkiya = false, actions = NoReminderActions,
            onBack = {}, onEdit = {}, onMulkiya = {}, notificationsOff = true,
        )
    }
}

@Preview(name = "Light - EN", showBackground = true, heightDp = 900)
@Composable
private fun RemindersLightPreview() = ReminderPreviews(false)

@Preview(name = "Dark - EN", showBackground = true, heightDp = 900)
@Composable
private fun RemindersDarkPreview() = ReminderPreviews(true)

@Preview(name = "Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 900)
@Composable
private fun RemindersArabicPreview() = ReminderPreviews(false)

@Composable
private fun ReminderEditPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        ReminderEditContent(RemindersPreviewData.form, isNew = false, actions = NoReminderActions, onBack = {})
    }
}

@Preview(name = "Edit - Light - EN", showBackground = true, heightDp = 1100)
@Composable
private fun ReminderEditLightPreview() = ReminderEditPreview(false)

@Preview(name = "Edit - Dark - EN", showBackground = true, heightDp = 1100)
@Composable
private fun ReminderEditDarkPreview() = ReminderEditPreview(true)

@Preview(name = "Edit - Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 1100)
@Composable
private fun ReminderEditArabicPreview() = ReminderEditPreview(false)

@Composable
private fun MulkiyaPreview(dark: Boolean) {
    SayyaraTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
        MulkiyaWizardContent(LocalDate(2027, 3, 16), RemindersPreviewData.chain, NoReminderActions, onBack = {})
    }
}

@Preview(name = "Mulkiya - Light - EN", showBackground = true, heightDp = 900)
@Composable
private fun MulkiyaLightPreview() = MulkiyaPreview(false)

@Preview(name = "Mulkiya - Dark - EN", showBackground = true, heightDp = 900)
@Composable
private fun MulkiyaDarkPreview() = MulkiyaPreview(true)

@Preview(name = "Mulkiya - Light - AR (RTL)", locale = "ar", showBackground = true, heightDp = 900)
@Composable
private fun MulkiyaArabicPreview() = MulkiyaPreview(false)
