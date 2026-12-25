package ae.sayyara.app.ui.screens.fill

import ae.sayyara.app.data.AppContainer
import ae.sayyara.app.data.SavedDraft
import ae.sayyara.app.ui.common.VehicleData
import ae.sayyara.app.ui.common.newId
import ae.sayyara.app.ui.common.selectedVehicleData
import ae.sayyara.app.ui.format.parseDecimal
import ae.sayyara.app.ui.format.toInputText
import ae.sayyara.app.ui.navigation.FillDraft
import ae.sayyara.core.consumption.FillFeedback
import ae.sayyara.core.consumption.FillValidation
import ae.sayyara.core.consumption.OdometerEstimate
import ae.sayyara.core.consumption.ValidationWarning
import ae.sayyara.core.model.EnergyEvent
import ae.sayyara.core.model.EnergyStore
import ae.sayyara.core.model.EnergyStoreKind
import ae.sayyara.core.model.EnergyUnit
import ae.sayyara.core.model.FuelGrade
import ae.sayyara.core.model.Id
import ae.sayyara.core.model.PriceSource
import ae.sayyara.core.model.YearMonth
import ae.sayyara.core.ocr.ReceiptFields
import ae.sayyara.core.ocr.ReceiptParser
import ae.sayyara.core.uae.FuelPriceBook
import ae.sayyara.core.uae.QuoteStatus
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

enum class AmountMode { LITRES, AED }

/** Station brand chips; stored as EnergyEvent.stationName. */
val StationBrands = listOf("ADNOC", "ENOC", "Emarat")

data class FillUiState(
    val loading: Boolean = true,
    val noVehicle: Boolean = false,
    val vehicleName: String = "",
    val isEdit: Boolean = false,
    /** Finishing an entry saved as a draft earlier. */
    val isDraft: Boolean = false,
    val isElectric: Boolean = false,
    val fromCar: Boolean = false,
    val timestamp: Instant = Clock.System.now(),
    val date: LocalDate? = null,
    val odometerText: String = "",
    val odometerEstimated: Boolean = false,
    val lastOdometerKm: Double? = null,
    val amountMode: AmountMode = AmountMode.AED,
    val litresText: String = "",
    val totalText: String = "",
    val unitPriceText: String = "",
    val priceSource: PriceSource = PriceSource.OFFICIAL_MONTH,
    /** Announced price for the month of the fill; null while that month is not announced. */
    val officialPrice: Double? = null,
    val priceMonth: YearMonth? = null,
    /** Latest known price standing in for an unannounced month, and the month it belongs to. */
    val provisionalPrice: Double? = null,
    val provisionalMonth: YearMonth? = null,
    val grades: List<FuelGrade> = emptyList(),
    val grade: FuelGrade = FuelGrade.SPECIAL_95,
    val isFull: Boolean = true,
    val missedPrevious: Boolean = false,
    val showLevels: Boolean = false,
    val levelBefore: Float = 0.25f,
    val levelAfter: Float = 1f,
    val stationBrand: String? = null,
    val warnings: List<ValidationWarning> = emptyList(),
    val suggestPartial: Boolean = false,
    val scanFailed: Boolean = false,
    val saving: Boolean = false,
    val feedback: FillFeedback? = null,
    val draftSaved: Boolean = false,
    val done: Boolean = false,
) {
    val odometer: Double? get() = parseDecimal(odometerText)
    val unitPrice: Double? get() = parseDecimal(unitPriceText)?.takeIf { it > 0 }

    /** The price is the untouched stand-in for a month that is not announced yet. */
    val usesProvisionalPrice: Boolean
        get() = priceSource == PriceSource.USER && provisionalPrice != null && unitPrice == provisionalPrice

    /** Litres (or kWh): typed, or derived from the AED total. */
    val amount: Double?
        get() = when (amountMode) {
            AmountMode.LITRES -> parseDecimal(litresText)
            AmountMode.AED -> {
                val total = parseDecimal(totalText)
                val p = unitPrice
                if (total != null && p != null) total / p else null
            }
        }?.takeIf { it > 0 }

    /** AED total: typed, or derived from litres x price. */
    val total: Double?
        get() = when (amountMode) {
            AmountMode.AED -> parseDecimal(totalText)
            AmountMode.LITRES -> {
                val l = parseDecimal(litresText)
                val p = unitPrice
                if (l != null && p != null) l * p else null
            }
        }?.takeIf { it > 0 }

    val canSave: Boolean get() = !saving && !noVehicle && odometer != null && amount != null
    val canSaveDraft: Boolean get() = !loading && !saving && !noVehicle && !isEdit
}

private val UaeZone = TimeZone.of("Asia/Dubai")

class FillViewModel(
    private val container: AppContainer,
    private val editEventId: Id?,
    private val draft: FillDraft?,
    private val savedDraftId: Id? = null,
) : ViewModel(), FillActions {

    private val _state = MutableStateFlow(FillUiState())
    val state: StateFlow<FillUiState> = _state.asStateFlow()

    private var data: VehicleData? = null
    private var store: EnergyStore? = null
    private var original: EnergyEvent? = null
    private var resumed: SavedDraft.Fill? = null

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val d = container.selectedVehicleData().first()
        if (d == null) {
            _state.update { it.copy(loading = false, noVehicle = true) }
            return
        }
        data = d
        original = editEventId?.let { id -> d.events.firstOrNull { it.id == id } }
        val orig = original
        val saved = savedDraftId?.let { id -> container.drafts.observeDrafts(d.vehicle.id).first().firstOrNull { it.id == id } } as? SavedDraft.Fill
        resumed = saved
        store = orig?.let { o -> d.stores.firstOrNull { it.id == o.storeId } } ?: d.primaryStore
        val electric = store?.kind == EnergyStoreKind.BATTERY
        val grades = if (electric) listOf(FuelGrade.ELECTRIC) else ae.sayyara.app.ui.common.LiquidGrades
        val grade = orig?.grade ?: saved?.grade?.takeIf { it in grades } ?: store?.defaultGrade ?: d.vehicle.defaultGrade

        val now = Clock.System.now()
        val timestamp = orig?.timestamp ?: saved?.timestamp ?: now
        val month = monthOf(timestamp)
        val price = if (electric) MonthPrice() else priceFor(month, grade)

        if (orig != null) {
            _state.value = FillUiState(
                loading = false,
                vehicleName = d.vehicle.name,
                isEdit = true,
                isElectric = electric,
                timestamp = orig.timestamp,
                date = dateOf(orig.timestamp),
                odometerText = orig.odometerKm.toInputText(1),
                lastOdometerKm = lastOdometerBefore(orig.timestamp),
                amountMode = AmountMode.LITRES,
                litresText = orig.amount.toInputText(2),
                unitPriceText = (orig.unitPriceAed ?: price.official)?.toInputText(2) ?: "",
                priceSource = orig.priceSource,
                officialPrice = price.official,
                provisionalPrice = price.provisional,
                provisionalMonth = price.provisionalMonth,
                priceMonth = month,
                grades = grades,
                grade = orig.grade,
                isFull = orig.isFull,
                missedPrevious = orig.missedPrevious,
                showLevels = (orig.levelBefore ?: orig.socBefore) != null,
                levelBefore = (orig.levelBefore ?: orig.socBefore ?: 0.25).toFloat(),
                levelAfter = (orig.levelAfter ?: orig.socAfter ?: 1.0).toFloat(),
                stationBrand = orig.stationName,
            )
        } else if (saved != null) {
            val odoText = saved.odometerText ?: estimateOdometer(timestamp)
            _state.value = FillUiState(
                loading = false,
                vehicleName = d.vehicle.name,
                isDraft = true,
                isElectric = electric,
                fromCar = saved.fromCar,
                timestamp = timestamp,
                date = dateOf(timestamp),
                odometerText = odoText,
                odometerEstimated = saved.odometerText == null && odoText.isNotEmpty(),
                lastOdometerKm = lastOdometerBefore(timestamp),
                amountMode = if (saved.byLitres) AmountMode.LITRES else AmountMode.AED,
                litresText = saved.litresText,
                totalText = saved.totalText,
                unitPriceText = saved.unitPriceText ?: price.prefill?.toInputText(2).orEmpty(),
                priceSource = when {
                    saved.unitPriceText != null -> saved.priceSource
                    price.official != null -> PriceSource.OFFICIAL_MONTH
                    else -> PriceSource.USER
                },
                officialPrice = price.official,
                provisionalPrice = price.provisional,
                provisionalMonth = price.provisionalMonth,
                priceMonth = month,
                grades = grades,
                grade = grade,
                isFull = saved.isFull,
                missedPrevious = saved.missedPrevious,
                showLevels = saved.showLevels,
                levelBefore = saved.levelBefore,
                levelAfter = saved.levelAfter,
                stationBrand = saved.stationBrand,
            )
        } else {
            val draftOdometer = draft?.odometerKm?.toInputText(0)
            val odoText = draftOdometer ?: estimateOdometer(now)
            val levelBefore = draft?.levelBefore
            val levelAfter = draft?.levelAfter
            _state.value = FillUiState(
                loading = false,
                vehicleName = d.vehicle.name,
                isElectric = electric,
                fromCar = draft?.fromCar == true,
                timestamp = now,
                date = dateOf(now),
                odometerText = odoText,
                odometerEstimated = draftOdometer == null && odoText.isNotEmpty(),
                lastOdometerKm = lastOdometerBefore(now),
                litresText = draft?.litres?.toInputText(2) ?: "",
                unitPriceText = price.prefill?.toInputText(2) ?: "",
                priceSource = if (price.official != null) PriceSource.OFFICIAL_MONTH else PriceSource.USER,
                officialPrice = price.official,
                provisionalPrice = price.provisional,
                provisionalMonth = price.provisionalMonth,
                priceMonth = month,
                grades = grades,
                grade = grade,
                isFull = levelAfter?.let { it >= 0.97 } ?: true,
                showLevels = levelBefore != null || levelAfter != null,
                levelBefore = (levelBefore ?: 0.25).toFloat(),
                levelAfter = (levelAfter ?: 1.0).toFloat(),
            )
        }
        revalidate()
    }

    /** What is known about one month's price: the announced one, or the latest price standing in for it. */
    private data class MonthPrice(
        val official: Double? = null,
        val provisional: Double? = null,
        val provisionalMonth: YearMonth? = null,
    ) {
        val prefill: Double? get() = official ?: provisional
    }

    private suspend fun priceFor(month: YearMonth, grade: FuelGrade): MonthPrice = runCatching {
        val book = FuelPriceBook(container.fuelPrices.observeAll().first())
        val quote = book.quote(month, grade) ?: return@runCatching MonthPrice()
        if (quote.status == QuoteStatus.FINAL) {
            MonthPrice(official = quote.aedPerLitre)
        } else {
            MonthPrice(provisional = quote.aedPerLitre, provisionalMonth = book.history(grade).last { it.month <= month }.month)
        }
    }.getOrDefault(MonthPrice())

    private fun dateOf(instant: Instant): LocalDate = instant.toLocalDateTime(UaeZone).date

    private fun monthOf(instant: Instant): YearMonth = YearMonth.of(dateOf(instant))

    private fun lastOdometerBefore(at: Instant): Double? {
        val d = data ?: return null
        val fills = d.events.filter { it.id != original?.id && it.timestamp < at }.map { it.odometerKm }
        val costs = d.expenses.filter { it.timestamp < at }.mapNotNull { it.odometerKm }
        return (fills + costs).maxOrNull()
    }

    private fun estimateOdometer(at: Instant): String =
        OdometerEstimate.at(at, data?.events.orEmpty(), lastOdometerBefore(at))
            ?.roundToLong()?.toDouble()?.toInputText(0).orEmpty()

    override fun onDate(date: LocalDate?) {
        val now = Clock.System.now()
        val day = (date ?: return).coerceAtMost(dateOf(now))
        val originalAt = original?.timestamp ?: resumed?.timestamp
        val at = when (day) {
            originalAt?.let(::dateOf) -> originalAt
            dateOf(now) -> now
            else -> day.atTime(12, 0).toInstant(UaeZone)
        } ?: return
        edit { s ->
            val moved = s.copy(timestamp = at, date = day, priceMonth = YearMonth.of(day), lastOdometerKm = lastOdometerBefore(at))
            if (!s.isEdit && (s.odometerEstimated || s.odometerText.isBlank())) {
                val estimate = estimateOdometer(at)
                moved.copy(odometerText = estimate, odometerEstimated = estimate.isNotEmpty())
            } else {
                moved
            }
        }
        refreshPrice()
    }

    /** Loads the price for the chosen month and grade; replaces the unit price unless the user or a receipt set it. */
    private fun refreshPrice() {
        val asked = _state.value
        if (asked.isElectric) return
        val month = asked.priceMonth ?: monthOf(asked.timestamp)
        viewModelScope.launch {
            val price = priceFor(month, asked.grade)
            edit { cur ->
                if (cur.priceMonth != asked.priceMonth || cur.grade != asked.grade) return@edit cur
                val replace = cur.priceSource == PriceSource.OFFICIAL_MONTH || cur.unitPriceText.isBlank() || cur.usesProvisionalPrice
                val next = cur.copy(
                    officialPrice = price.official,
                    provisionalPrice = price.provisional,
                    provisionalMonth = price.provisionalMonth,
                )
                if (!replace) return@edit next
                next.copy(
                    unitPriceText = price.prefill?.toInputText(2).orEmpty(),
                    priceSource = if (price.official != null) PriceSource.OFFICIAL_MONTH else PriceSource.USER,
                )
            }
        }
    }

    override fun onOdometer(text: String) = edit { it.copy(odometerText = text, odometerEstimated = false) }

    override fun onAmountMode(mode: AmountMode) = edit { s ->
        if (s.amountMode == mode) return@edit s
        // Carry the computed value across so switching never loses input.
        when (mode) {
            AmountMode.AED -> s.copy(amountMode = mode, totalText = s.total?.toInputText(2) ?: s.totalText)
            AmountMode.LITRES -> s.copy(amountMode = mode, litresText = s.amount?.toInputText(2) ?: s.litresText)
        }
    }

    override fun onLitres(text: String) = edit { it.copy(litresText = text) }

    override fun onTotal(text: String) = edit { it.copy(totalText = text) }

    override fun onUnitPrice(text: String) = edit {
        val p = parseDecimal(text)
        it.copy(
            unitPriceText = text,
            priceSource = if (p != null && p == it.officialPrice) PriceSource.OFFICIAL_MONTH else PriceSource.USER,
        )
    }

    override fun useOfficialPrice() = edit { s ->
        s.officialPrice?.let { s.copy(unitPriceText = it.toInputText(2), priceSource = PriceSource.OFFICIAL_MONTH) } ?: s
    }

    override fun onGrade(grade: FuelGrade) {
        edit { it.copy(grade = grade) }
        refreshPrice()
    }

    override fun onFull(full: Boolean) = edit { it.copy(isFull = full) }

    override fun onMissedPrevious(missed: Boolean) = edit { it.copy(missedPrevious = missed) }

    override fun onShowLevels(show: Boolean) = edit { it.copy(showLevels = show) }

    override fun onLevelBefore(v: Float) = edit { it.copy(levelBefore = v.coerceIn(0f, it.levelAfter)) }

    override fun onLevelAfter(v: Float) = edit {
        it.copy(levelAfter = v.coerceIn(it.levelBefore, 1f), isFull = if (v >= 0.97f) true else it.isFull)
    }

    override fun onStation(brand: String) = edit { it.copy(stationBrand = if (it.stationBrand == brand) null else brand) }

    override fun acceptPartial() = edit { it.copy(isFull = false, suggestPartial = false) }

    override fun onReceipt(scanned: ReceiptFields?) {
        if (scanned == null) {
            edit { it.copy(scanFailed = true) }
            return
        }
        // The official price in state is for the selected grade; only use it when the receipt agrees.
        val cur = _state.value
        val fields = if (scanned.grade == null || scanned.grade == cur.grade) ReceiptParser.reconcile(scanned, cur.officialPrice) else scanned
        // Locals: properties of a core-module class cannot be smart-cast here.
        val litres = fields.litres?.takeIf { it > 0 }
        val unitPrice = fields.unitPriceAed?.takeIf { it > 0 }
        val total = fields.totalAed?.takeIf { it > 0 }
        val scannedGrade = fields.grade
        val brand = fields.stationBrand
        edit { s ->
            val grade = scannedGrade?.takeIf { it in s.grades } ?: s.grade
            var next = s.copy(scanFailed = false, grade = grade, stationBrand = brand ?: s.stationBrand)
            val price = unitPrice ?: if (litres != null && total != null) total / litres else null
            if (price != null) {
                next = next.copy(unitPriceText = price.toInputText(3), priceSource = PriceSource.RECEIPT_OCR)
            }
            when {
                litres != null -> next.copy(amountMode = AmountMode.LITRES, litresText = litres.toInputText(2))
                total != null -> next.copy(amountMode = AmountMode.AED, totalText = total.toInputText(2))
                else -> next
            }
        }
    }

    fun dismissScanError() = edit { it.copy(scanFailed = false) }

    private inline fun edit(crossinline transform: (FillUiState) -> FillUiState) {
        _state.update { transform(it) }
        revalidate()
    }

    private fun candidate(s: FillUiState): EnergyEvent? {
        val d = data ?: return null
        val odo = s.odometer ?: return null
        val amount = s.amount ?: return null
        val st = store
        val now = Clock.System.now()
        val electric = s.isElectric
        val base = original ?: EnergyEvent(
            id = resumed?.id ?: newId(),
            vehicleId = d.vehicle.id,
            storeId = st?.id ?: "${d.vehicle.id}-tank",
            timestamp = s.timestamp,
            odometerKm = odo,
            amount = amount,
            grade = s.grade,
            updatedAt = now,
        )
        val before = if (s.showLevels) s.levelBefore.toDouble() else null
        val after = if (s.showLevels) s.levelAfter.toDouble() else null
        return base.copy(
            timestamp = s.timestamp,
            odometerKm = odo,
            amount = amount,
            unitPriceAed = s.unitPrice,
            totalAed = s.total,
            isFull = s.isFull,
            missedPrevious = s.missedPrevious,
            levelBefore = if (electric) null else before,
            levelAfter = if (electric) null else after,
            socBefore = if (electric) before else null,
            socAfter = if (electric) after else null,
            grade = s.grade,
            stationName = s.stationBrand,
            priceSource = s.priceSource,
            updatedAt = now,
        )
    }

    private fun revalidate() {
        val s = _state.value
        val c = candidate(s)
        val d = data
        if (c == null || d == null) {
            _state.update { it.copy(warnings = emptyList(), suggestPartial = false) }
            return
        }
        val history = d.eventsFor(store).filter { it.id != c.id }
        val warnings = runCatching { FillValidation.check(c, history, store) }.getOrDefault(emptyList())
        val partial = s.isFull && runCatching { FillValidation.suggestPartial(c, history, store) }.getOrDefault(false)
        _state.update { it.copy(warnings = warnings, suggestPartial = partial) }
    }

    override fun save() {
        val s = _state.value
        if (!s.canSave) return
        val d = data ?: return
        val event = candidate(s) ?: return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            if (d.stores.isEmpty()) {
                // Vehicle without a store (should not happen after onboarding): create the default tank.
                container.vehicles.upsertVehicle(
                    d.vehicle,
                    listOf(
                        EnergyStore(
                            id = event.storeId,
                            vehicleId = d.vehicle.id,
                            kind = EnergyStoreKind.TANK,
                            unit = EnergyUnit.LITRE,
                            capacity = null,
                            defaultGrade = event.grade,
                        ),
                    ),
                )
            }
            container.events.upsert(event)
            resumed?.let { container.drafts.delete(it.id) }
            // An untouched estimate is a guess, so an economy result based on it would mislead.
            val feedback = if (s.isEdit || s.odometerEstimated) {
                FillFeedback.Saved
            } else {
                runCatching { FillFeedback.of(event.id, d.eventsFor(store) + event, store) }.getOrDefault(FillFeedback.Saved)
            }
            _state.update { it.copy(saving = false, feedback = feedback, done = true) }
        }
    }

    override fun saveDraft() {
        val s = _state.value
        if (!s.canSaveDraft) return
        val vehicleId = data?.vehicle?.id ?: return
        val ownPrice = s.unitPriceText.takeIf {
            it.isNotBlank() && s.priceSource != PriceSource.OFFICIAL_MONTH && !s.usesProvisionalPrice
        }
        val entry = SavedDraft.Fill(
            id = resumed?.id ?: newId(),
            vehicleId = vehicleId,
            savedAt = Clock.System.now(),
            timestamp = s.timestamp,
            odometerText = s.odometerText.takeIf { it.isNotBlank() && !s.odometerEstimated },
            byLitres = s.amountMode == AmountMode.LITRES,
            litresText = s.litresText,
            totalText = s.totalText,
            unitPriceText = ownPrice,
            priceSource = s.priceSource,
            grade = s.grade,
            isFull = s.isFull,
            missedPrevious = s.missedPrevious,
            showLevels = s.showLevels,
            levelBefore = s.levelBefore,
            levelAfter = s.levelAfter,
            stationBrand = s.stationBrand,
            fromCar = s.fromCar,
        )
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            container.drafts.upsert(entry)
            _state.update { it.copy(saving = false, draftSaved = true, done = true) }
        }
    }

    override fun delete() {
        val eventId = original?.id
        val draftId = resumed?.id
        if (eventId == null && draftId == null) return
        viewModelScope.launch {
            eventId?.let { container.events.delete(it) }
            draftId?.let { container.drafts.delete(it) }
            _state.update { it.copy(done = true) }
        }
    }
}
